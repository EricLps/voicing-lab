package com.ericlopes.voicinglab.midi;

import javax.sound.midi.MidiDevice;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Receiver;
import javax.sound.midi.Sequencer;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Synthesizer;
import javax.sound.midi.Transmitter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * Manages hardware/virtual MIDI input devices and dispatches validated note events in two steps.
 *
 * <p>The <em>direct</em> listener runs on the MIDI thread, in the same call that received the
 * message, so sound never waits for the user interface. It must not block or allocate heavily.
 * The <em>interface</em> listener runs afterwards through the supplied {@link Executor}, so the
 * screen is told in parallel and can never hold the sound back.</p>
 */
public final class MidiInputManager implements AutoCloseable {

    private final MidiNoteListener direct;
    private final MidiNoteListener interfaceListener;
    private final Executor interfaceExecutor;
    private final List<MidiDevice> openDevices = new ArrayList<>();
    private final List<Transmitter> openTransmitters = new ArrayList<>();
    private final List<NoteReceiver> openReceivers = new ArrayList<>();
    private final List<String> connectedDeviceNames = new ArrayList<>();

    /**
     * @param direct            called on the MIDI thread, before anything else; may be {@code null}
     * @param interfaceListener called through {@code interfaceExecutor}; may be {@code null}
     * @param interfaceExecutor where the interface listener runs; never used for {@code direct}
     */
    public MidiInputManager(MidiNoteListener direct, MidiNoteListener interfaceListener, Executor interfaceExecutor) {
        this.direct = direct;
        this.interfaceListener = interfaceListener;
        this.interfaceExecutor = Objects.requireNonNull(interfaceExecutor, "interfaceExecutor must not be null");
    }

    /**
     * Disconnects any existing MIDI inputs, scans available input devices, opens every
     * supported device, and returns an immutable list of connected device names.
     */
    public synchronized List<String> connect() {
        disconnect();

        MidiDevice.Info[] infos = MidiSystem.getMidiDeviceInfo();
        for (MidiDevice.Info info : infos) {
            if (info == null) {
                continue;
            }
            MidiDevice device = null;
            Transmitter transmitter = null;
            NoteReceiver receiver = null;
            try {
                device = MidiSystem.getMidiDevice(info);
                if (device instanceof Synthesizer || device instanceof Sequencer) {
                    continue;
                }
                if (device.getMaxTransmitters() == 0) {
                    continue;
                }
                device.open();
                transmitter = device.getTransmitter();
                receiver = new NoteReceiver(direct, interfaceListener, interfaceExecutor);
                transmitter.setReceiver(receiver);

                openDevices.add(device);
                openTransmitters.add(transmitter);
                openReceivers.add(receiver);
                String name = info.getName();
                connectedDeviceNames.add(name == null || name.isBlank() ? "MIDI Input" : name.trim());
            } catch (MidiUnavailableException | RuntimeException ex) {
                closeQuietly(receiver);
                closeQuietly(transmitter);
                closeQuietly(device);
            }
        }
        return List.copyOf(connectedDeviceNames);
    }

    /**
     * Returns an immutable snapshot of currently connected MIDI input device names.
     */
    public synchronized List<String> getConnectedDeviceNames() {
        return List.copyOf(connectedDeviceNames);
    }

    public synchronized boolean isConnected() {
        return !connectedDeviceNames.isEmpty();
    }

    /**
     * Closes every tracked receiver, transmitter, and MIDI device safely.
     */
    public synchronized void disconnect() {
        for (NoteReceiver receiver : openReceivers) {
            closeQuietly(receiver);
        }
        openReceivers.clear();

        for (Transmitter transmitter : openTransmitters) {
            closeQuietly(transmitter);
        }
        openTransmitters.clear();

        for (MidiDevice device : openDevices) {
            closeQuietly(device);
        }
        openDevices.clear();

        connectedDeviceNames.clear();
    }

    @Override
    public synchronized void close() {
        disconnect();
    }

    /** Receiver used by {@link #connect()}, exposed so tests can feed it messages without hardware. */
    static Receiver newReceiver(MidiNoteListener direct, MidiNoteListener interfaceListener, Executor interfaceExecutor) {
        return new NoteReceiver(direct, interfaceListener, interfaceExecutor);
    }

    private static void closeQuietly(NoteReceiver receiver) {
        if (receiver != null) {
            try {
                receiver.close();
            } catch (RuntimeException ignored) {
                // Ignore device shutdown failures.
            }
        }
    }

    private static void closeQuietly(Transmitter transmitter) {
        if (transmitter != null) {
            try {
                transmitter.close();
            } catch (RuntimeException ignored) {
                // Ignore device shutdown failures.
            }
        }
    }

    private static void closeQuietly(MidiDevice device) {
        if (device != null && device.isOpen()) {
            try {
                device.close();
            } catch (RuntimeException ignored) {
                // Ignore device shutdown failures.
            }
        }
    }

    private static final class NoteReceiver implements Receiver {

        private static final int MAX_EVENTS_PER_SEC = 500;
        private static final long RATE_WINDOW_NANOS = 1_000_000_000L;

        private final MidiNoteListener direct;
        private final MidiNoteListener interfaceListener;
        private final Executor interfaceExecutor;
        private volatile boolean closed;
        private long windowStartNanos = System.nanoTime();
        private int eventsInWindow = 0;

        private NoteReceiver(MidiNoteListener direct, MidiNoteListener interfaceListener, Executor interfaceExecutor) {
            this.direct = direct;
            this.interfaceListener = interfaceListener;
            this.interfaceExecutor = interfaceExecutor;
        }

        @Override
        public void send(MidiMessage message, long timeStamp) {
            if (closed || !(message instanceof ShortMessage sm)) {
                return;
            }
            int command = sm.getCommand();
            int note = sm.getData1();
            int velocity = sm.getData2();
            if (note < 0 || note > 127 || velocity < 0 || velocity > 127) {
                return;
            }
            if (command == ShortMessage.NOTE_ON && velocity > 0) {
                if (!allowEvent()) {
                    return;
                }
                if (direct != null) {
                    direct.onNoteOn(note, velocity);
                }
                notifyInterface(() -> interfaceListener.onNoteOn(note, velocity));
            } else if (command == ShortMessage.NOTE_OFF
                    || (command == ShortMessage.NOTE_ON && velocity == 0)) {
                if (!allowEvent()) {
                    return;
                }
                if (direct != null) {
                    direct.onNoteOff(note);
                }
                notifyInterface(() -> interfaceListener.onNoteOff(note));
            }
        }

        private void notifyInterface(Runnable task) {
            if (interfaceListener == null) {
                return;
            }
            try {
                interfaceExecutor.execute(task);
            } catch (RejectedExecutionException ignored) {
                // The screen is closing; the sound already went out.
            }
        }

        private synchronized boolean allowEvent() {
            long now = System.nanoTime();
            if (now - windowStartNanos >= RATE_WINDOW_NANOS) {
                windowStartNanos = now;
                eventsInWindow = 0;
            }
            if (eventsInWindow >= MAX_EVENTS_PER_SEC) {
                return false;
            }
            eventsInWindow++;
            return true;
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}
