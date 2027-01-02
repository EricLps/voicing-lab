package com.ericlopes.voicinglab.midi;

import org.junit.jupiter.api.Test;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.Receiver;
import javax.sound.midi.ShortMessage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MidiInputManagerTest {

    private static final class Recorder implements MidiNoteListener {
        final List<String> events = new ArrayList<>();
        final List<Thread> threads = new ArrayList<>();

        @Override
        public void onNoteOn(int midi, int velocity) {
            events.add("on:" + midi + ":" + velocity);
            threads.add(Thread.currentThread());
        }

        @Override
        public void onNoteOff(int midi) {
            events.add("off:" + midi);
            threads.add(Thread.currentThread());
        }
    }

    /** Holds tasks until the test runs them, like an interface thread that is busy. */
    private static final class ParkedExecutor implements Executor {
        final Queue<Runnable> parked = new ArrayDeque<>();

        @Override
        public void execute(Runnable task) {
            parked.add(task);
        }

        void runAll() {
            Runnable task;
            while ((task = parked.poll()) != null) {
                task.run();
            }
        }
    }

    private static ShortMessage message(int command, int note, int velocity) throws InvalidMidiDataException {
        return new ShortMessage(command, 0, note, velocity);
    }

    @Test
    void directListenerRunsOnTheCallingThreadWhileTheInterfaceIsStillBusy() throws Exception {
        Recorder direct = new Recorder();
        Recorder screen = new Recorder();
        ParkedExecutor executor = new ParkedExecutor();
        Receiver receiver = MidiInputManager.newReceiver(direct, screen, executor);

        receiver.send(message(ShortMessage.NOTE_ON, 60, 100), -1);

        assertEquals(List.of("on:60:100"), direct.events);
        assertSame(Thread.currentThread(), direct.threads.get(0));
        assertTrue(screen.events.isEmpty(), "the screen must not have been reached yet");

        executor.runAll();
        assertEquals(List.of("on:60:100"), screen.events);
    }

    @Test
    void noteOnWithZeroVelocityIsANoteOffOnBothPaths() throws Exception {
        Recorder direct = new Recorder();
        Recorder screen = new Recorder();
        ParkedExecutor executor = new ParkedExecutor();
        Receiver receiver = MidiInputManager.newReceiver(direct, screen, executor);

        receiver.send(message(ShortMessage.NOTE_ON, 64, 0), -1);
        receiver.send(message(ShortMessage.NOTE_OFF, 65, 40), -1);
        executor.runAll();

        assertEquals(List.of("off:64", "off:65"), direct.events);
        assertEquals(List.of("off:64", "off:65"), screen.events);
    }

    @Test
    void aRefusedInterfaceTaskNeverStopsTheSound() throws Exception {
        Recorder direct = new Recorder();
        Recorder screen = new Recorder();
        Executor refusing = task -> {
            throw new RejectedExecutionException("closing");
        };
        Receiver receiver = MidiInputManager.newReceiver(direct, screen, refusing);

        receiver.send(message(ShortMessage.NOTE_ON, 67, 90), -1);

        assertEquals(List.of("on:67:90"), direct.events);
        assertTrue(screen.events.isEmpty());
    }

    @Test
    void eitherListenerMayBeMissing() throws Exception {
        Recorder screen = new Recorder();
        ParkedExecutor executor = new ParkedExecutor();
        MidiInputManager.newReceiver(null, screen, executor).send(message(ShortMessage.NOTE_ON, 50, 80), -1);
        executor.runAll();
        assertEquals(List.of("on:50:80"), screen.events);

        Recorder direct = new Recorder();
        MidiInputManager.newReceiver(direct, null, executor).send(message(ShortMessage.NOTE_ON, 51, 81), -1);
        assertEquals(List.of("on:51:81"), direct.events);
        assertTrue(executor.parked.isEmpty());
    }

    @Test
    void aFloodIsLimitedToFiveHundredEventsInASecond() throws Exception {
        Recorder direct = new Recorder();
        Receiver receiver = MidiInputManager.newReceiver(direct, null, new ParkedExecutor());

        for (int i = 0; i < 600; i++) {
            receiver.send(message(ShortMessage.NOTE_ON, 60 + (i % 12), 90), -1);
        }

        assertEquals(500, direct.events.size());
    }

    @Test
    void aClosedReceiverIgnoresEverything() throws Exception {
        Recorder direct = new Recorder();
        Receiver receiver = MidiInputManager.newReceiver(direct, null, new ParkedExecutor());
        receiver.close();

        receiver.send(message(ShortMessage.NOTE_ON, 60, 100), -1);

        assertTrue(direct.events.isEmpty());
    }
}
