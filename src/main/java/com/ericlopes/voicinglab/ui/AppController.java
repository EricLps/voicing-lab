package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.audio.AudioEngine;
import com.ericlopes.voicinglab.audio.SoundFontLoader;
import com.ericlopes.voicinglab.audio.StudioSynthEngine;
import com.ericlopes.voicinglab.audio.Timbre;
import com.ericlopes.voicinglab.midi.MidiInputManager;
import com.ericlopes.voicinglab.midi.MidiNoteListener;
import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.persistence.StateRepository;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.NotationStyle;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Central application coordinator owning persistent state, audio synthesis,
 * optional SoundFont routing, MIDI input, sequence playback, and mode navigation.
 */
public final class AppController implements AutoCloseable {

    public static final Map<Integer, Integer> QWERTY_KEY_TO_MIDI;
    public static final Map<Integer, String> MIDI_TO_QWERTY_LABEL;

    private static final int SF_ARP_STEP_MS = 28;
    private static final int SF_TICK_MS = 25;
    private static final int SF_DEFAULT_VEL = 94;

    static {
        Map<Integer, Integer> k2m = new LinkedHashMap<>();
        // Lower octave C3..B3 (48..59)
        k2m.put(KeyEvent.VK_Z, 48);
        k2m.put(KeyEvent.VK_S, 49);
        k2m.put(KeyEvent.VK_X, 50);
        k2m.put(KeyEvent.VK_D, 51);
        k2m.put(KeyEvent.VK_C, 52);
        k2m.put(KeyEvent.VK_V, 53);
        k2m.put(KeyEvent.VK_G, 54);
        k2m.put(KeyEvent.VK_B, 55);
        k2m.put(KeyEvent.VK_H, 56);
        k2m.put(KeyEvent.VK_N, 57);
        k2m.put(KeyEvent.VK_J, 58);
        k2m.put(KeyEvent.VK_M, 59);
        // Upper octave C4..B4 (60..71)
        k2m.put(KeyEvent.VK_Q, 60);
        k2m.put(KeyEvent.VK_2, 61);
        k2m.put(KeyEvent.VK_W, 62);
        k2m.put(KeyEvent.VK_3, 63);
        k2m.put(KeyEvent.VK_E, 64);
        k2m.put(KeyEvent.VK_R, 65);
        k2m.put(KeyEvent.VK_5, 66);
        k2m.put(KeyEvent.VK_T, 67);
        k2m.put(KeyEvent.VK_6, 68);
        k2m.put(KeyEvent.VK_Y, 69);
        k2m.put(KeyEvent.VK_7, 70);
        k2m.put(KeyEvent.VK_U, 71);
        QWERTY_KEY_TO_MIDI = Collections.unmodifiableMap(k2m);

        Map<Integer, String> m2l = new LinkedHashMap<>();
        m2l.put(48, "Z"); m2l.put(49, "S"); m2l.put(50, "X"); m2l.put(51, "D");
        m2l.put(52, "C"); m2l.put(53, "V"); m2l.put(54, "G"); m2l.put(55, "B");
        m2l.put(56, "H"); m2l.put(57, "N"); m2l.put(58, "J"); m2l.put(59, "M");
        m2l.put(60, "Q"); m2l.put(61, "2"); m2l.put(62, "W"); m2l.put(63, "3");
        m2l.put(64, "E"); m2l.put(65, "R"); m2l.put(66, "5"); m2l.put(67, "T");
        m2l.put(68, "6"); m2l.put(69, "Y"); m2l.put(70, "7"); m2l.put(71, "U");
        MIDI_TO_QWERTY_LABEL = Collections.unmodifiableMap(m2l);
    }

    private final StateRepository repository;
    private final AppState state;
    private final AudioEngine audioEngine;
    private final SoundFontLoader soundFontLoader;
    private final MidiInputManager midiManager;

    private final List<Runnable> stateListeners = new CopyOnWriteArrayList<>();
    private final List<Runnable> midiListeners = new CopyOnWriteArrayList<>();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    // Tracked SoundFont scheduled events (single timer, zero timer leaks)
    private final Map<Integer, Long> sfNoteOffDeadlinesMs = new HashMap<>();
    private final List<PendingSfNoteOn> sfPendingNoteOns = new ArrayList<>();
    private Timer sfTickTimer;

    // Tracked chord sequence playback timer
    private Timer sequenceTimer;

    // Runtime UI state
    private ModeId currentMode = ModeId.LESSONS;
    private boolean zenMode;
    private Consumer<ModeId> modeNavigator;
    private Consumer<String> toastHandler;
    private Supplier<ModeView> activeViewSupplier;

    private record PendingSfNoteOn(int midi, int velocity, long fireAtMs, long durationMs) {
    }

    public AppController() {
        this(new StateRepository(), new StudioSynthEngine());
    }

    public AppController(StateRepository repository, AudioEngine audioEngine) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.audioEngine = Objects.requireNonNull(audioEngine, "audioEngine");
        this.state = this.repository.load();
        this.state.sanitize();

        this.soundFontLoader = new SoundFontLoader();
        this.audioEngine.setTimbre(Timbre.fromName(state.getTimbre()));
        this.audioEngine.setReverbPercent(state.getReverbPercent());
        this.audioEngine.start();

        restoreSavedSoundFont();

        this.midiManager = new MidiInputManager(new MidiNoteListener() {
            @Override
            public void onNoteOn(int midi, int velocity) {
                if (closed.get()) {
                    return;
                }
                Runnable dispatch = () -> {
                    ModeView view = getActiveView();
                    if (view != null) {
                        view.onMidiNoteOn(midi, velocity);
                    }
                };
                runOnEdt(dispatch);
            }

            @Override
            public void onNoteOff(int midi) {
                if (closed.get()) {
                    return;
                }
                Runnable dispatch = () -> {
                    ModeView view = getActiveView();
                    if (view != null) {
                        view.onMidiNoteOff(midi);
                    }
                };
                runOnEdt(dispatch);
            }
        });
    }

    private void restoreSavedSoundFont() {
        String rawPath = state.getSoundFontPath();
        if (rawPath == null || rawPath.isBlank()) {
            return;
        }
        try {
            soundFontLoader.load(rawPath);
        } catch (IllegalArgumentException | IOException ex) {
            state.setSoundFontPath("");
        }
    }

    // --- Listeners & Shell Wiring ---

    public void addStateListener(Runnable listener) {
        if (listener != null) {
            stateListeners.add(listener);
        }
    }

    public void removeStateListener(Runnable listener) {
        stateListeners.remove(listener);
    }

    public void addMidiStatusListener(Runnable listener) {
        if (listener != null) {
            midiListeners.add(listener);
        }
    }

    public void setModeNavigator(Consumer<ModeId> navigator) {
        this.modeNavigator = navigator;
    }

    public void setToastHandler(Consumer<String> handler) {
        this.toastHandler = handler;
    }

    public void setActiveViewSupplier(Supplier<ModeView> supplier) {
        this.activeViewSupplier = supplier;
    }

    public ModeId getCurrentMode() {
        return currentMode;
    }

    public void setCurrentModeInternal(ModeId mode) {
        if (mode != null) {
            this.currentMode = mode;
        }
    }

    public void switchMode(ModeId mode) {
        if (mode == null || closed.get()) {
            return;
        }
        stopSequence();
        Consumer<ModeId> nav = this.modeNavigator;
        if (nav != null) {
            nav.accept(mode);
        } else {
            this.currentMode = mode;
            notifyStateChanged();
        }
    }

    public void showToast(String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        Consumer<String> handler = this.toastHandler;
        if (handler != null) {
            runOnEdt(() -> handler.accept(message));
        }
    }

    private ModeView getActiveView() {
        Supplier<ModeView> supplier = this.activeViewSupplier;
        return supplier == null ? null : supplier.get();
    }

    // --- State Accessors ---

    public int getKeyPc() {
        return state.getKeyPc();
    }

    public void setKeyPc(int keyPc, boolean announce) {
        int wrapped = NoteName.wrapPc(keyPc);
        if (state.getKeyPc() == wrapped) {
            return;
        }
        state.setKeyPc(wrapped);
        saveState();
        notifyStateChanged();
        if (announce) {
            showToast("Tom: " + NoteName.format(wrapped, getAccidentalMode()));
        }
    }

    public void transposeKey(int semitones) {
        setKeyPc(state.getKeyPc() + semitones, true);
    }

    public AccidentalMode getAccidentalMode() {
        return "SHARP".equalsIgnoreCase(state.getAccidentalMode())
                ? AccidentalMode.SHARP
                : AccidentalMode.FLAT;
    }

    public void setAccidentalMode(AccidentalMode mode) {
        if (mode == null) {
            return;
        }
        String value = mode == AccidentalMode.SHARP ? "SHARP" : "FLAT";
        if (value.equals(state.getAccidentalMode())) {
            return;
        }
        state.setAccidentalMode(value);
        saveState();
        notifyStateChanged();
    }

    public NotationStyle getNotationStyle() {
        String raw = state.getNotationStyle();
        if (raw == null) {
            return NotationStyle.BR;
        }
        return switch (raw.toUpperCase(Locale.ROOT)) {
            case "US" -> NotationStyle.US;
            case "INTL", "JAZZ" -> NotationStyle.JAZZ;
            default -> NotationStyle.BR;
        };
    }

    public void setNotationStyle(NotationStyle style) {
        if (style == null) {
            return;
        }
        String serialized = switch (style) {
            case BR -> "BR";
            case US -> "US";
            case JAZZ -> "INTL";
        };
        if (serialized.equals(state.getNotationStyle())) {
            return;
        }
        state.setNotationStyle(serialized);
        saveState();
        notifyStateChanged();
    }

    public String getPreferredStyle() {
        return state.getPreferredStyle();
    }

    public void setPreferredStyle(String style) {
        String safe = (style == null || style.isBlank()) ? "Nenhum" : style.trim();
        if (safe.equals(state.getPreferredStyle())) {
            return;
        }
        state.setPreferredStyle(safe);
        saveState();
        notifyStateChanged();
    }

    public Timbre getTimbre() {
        return audioEngine.getTimbre();
    }

    public void setTimbre(Timbre timbre) {
        if (timbre == null) {
            return;
        }
        audioEngine.setTimbre(timbre);
        state.setTimbre(timbre.name());
        saveState();
        notifyStateChanged();
    }

    public int getReverbPercent() {
        return audioEngine.getReverbPercent();
    }

    public void setReverbPercent(int percent) {
        int clamped = Math.max(AppState.MIN_REVERB_PERCENT, Math.min(AppState.MAX_REVERB_PERCENT, percent));
        audioEngine.setReverbPercent(clamped);
        state.setReverbPercent(clamped);
        saveState();
        notifyStateChanged();
    }

    public boolean isArpeggio() {
        return state.isArpeggio();
    }

    public void setArpeggio(boolean arpeggio) {
        if (state.isArpeggio() == arpeggio) {
            return;
        }
        state.setArpeggio(arpeggio);
        saveState();
        notifyStateChanged();
    }

    public boolean isShowPianoNotes() {
        return state.isShowPianoNotes();
    }

    public void setShowPianoNotes(boolean show) {
        if (state.isShowPianoNotes() == show) {
            return;
        }
        state.setShowPianoNotes(show);
        saveState();
        notifyStateChanged();
    }

    public boolean isShowPianoQwerty() {
        return state.isShowPianoQwerty();
    }

    public void setShowPianoQwerty(boolean show) {
        if (state.isShowPianoQwerty() == show) {
            return;
        }
        state.setShowPianoQwerty(show);
        saveState();
        notifyStateChanged();
    }

    public boolean isZenMode() {
        return zenMode;
    }

    public void setZenMode(boolean zen) {
        if (this.zenMode == zen) {
            return;
        }
        this.zenMode = zen;
        notifyStateChanged();
    }

    public List<String> getCompletedLessons() {
        return List.copyOf(state.getCompletedLessons());
    }

    public void setCompletedLessons(List<String> lessons) {
        state.setCompletedLessons(lessons == null ? List.of() : lessons);
        state.sanitize();
        saveState();
        notifyStateChanged();
    }

    public void toggleLessonCompleted(String lessonId) {
        if (lessonId == null || lessonId.isBlank()) {
            return;
        }
        List<String> list = new ArrayList<>(state.getCompletedLessons());
        if (list.contains(lessonId)) {
            list.remove(lessonId);
        } else {
            list.add(lessonId);
        }
        setCompletedLessons(list);
    }

    public List<SavedChordEntry> getPanelBuilder() {
        List<SavedChordEntry> copy = new ArrayList<>();
        for (SavedChordEntry entry : state.getPanelBuilder()) {
            if (entry != null) {
                copy.add(entry.copy());
            }
        }
        return copy;
    }

    public void setPanelBuilder(List<SavedChordEntry> entries) {
        state.setPanelBuilder(entries == null ? List.of() : entries);
        state.sanitize();
        saveState();
        notifyStateChanged();
    }

    public List<SavedChordEntry> getCustomMetroChords() {
        List<SavedChordEntry> copy = new ArrayList<>();
        for (SavedChordEntry entry : state.getCustomMetroChords()) {
            if (entry != null) {
                copy.add(entry.copy());
            }
        }
        return copy;
    }

    public void setCustomMetroChords(List<SavedChordEntry> entries) {
        state.setCustomMetroChords(entries == null ? List.of() : entries);
        state.sanitize();
        saveState();
        notifyStateChanged();
    }

    public Map<String, List<String>> getDiscoveredChords() {
        Map<String, List<String>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : state.getDiscoveredChords().entrySet()) {
            copy.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        return copy;
    }

    public void setDiscoveredChords(Map<String, List<String>> discovered) {
        state.setDiscoveredChords(discovered == null ? Map.of() : discovered);
        state.sanitize();
        saveState();
        notifyStateChanged();
    }

    public int getCompletedWorkouts() {
        return state.getCompletedWorkouts();
    }

    public void setCompletedWorkouts(int count) {
        int clamped = Math.max(0, Math.min(AppState.MAX_WORKOUTS, count));
        if (state.getCompletedWorkouts() == clamped) {
            return;
        }
        state.setCompletedWorkouts(clamped);
        saveState();
        notifyStateChanged();
    }

    public int getReharmBpm() {
        return state.getReharmBpm();
    }

    public void setReharmBpm(int bpm) {
        int clamped = Math.max(AppState.MIN_BPM, Math.min(AppState.MAX_BPM, bpm));
        if (state.getReharmBpm() == clamped) {
            return;
        }
        state.setReharmBpm(clamped);
        saveState();
        notifyStateChanged();
    }

    public int getReharmBeats() {
        return state.getReharmBeats();
    }

    public void setReharmBeats(int beats) {
        int clamped = Math.max(AppState.MIN_BEATS, Math.min(AppState.MAX_BEATS, beats));
        if (state.getReharmBeats() == clamped) {
            return;
        }
        state.setReharmBeats(clamped);
        saveState();
        notifyStateChanged();
    }

    public String getSoundFontPath() {
        return state.getSoundFontPath();
    }

    public String getSoundFontDisplayName() {
        Path loaded = soundFontLoader.getLoadedPath();
        if (loaded == null) {
            return "Sintetizador Interno";
        }
        Path name = loaded.getFileName();
        return name == null ? "SoundFont" : name.toString();
    }

    public boolean isSoundFontLoaded() {
        return soundFontLoader.isLoaded();
    }

    public void loadSoundFont(Path path) throws IOException {
        soundFontLoader.load(path);
        Path loaded = soundFontLoader.getLoadedPath();
        state.setSoundFontPath(loaded == null ? "" : loaded.toString());
        saveState();
        notifyStateChanged();
    }

    public void clearSoundFont() {
        stopSoundFontNotes();
        soundFontLoader.unload();
        state.setSoundFontPath("");
        saveState();
        notifyStateChanged();
    }

    public AudioEngine getAudioEngine() {
        return audioEngine;
    }

    // --- Audio Playback ---

    public void playNote(int midi, double durationSec) {
        if (closed.get() || midi < 0 || midi > 127) {
            return;
        }
        double safeDur = Math.max(0.05, Math.min(10.0, durationSec));
        if (soundFontLoader.isLoaded()) {
            scheduleSoundFontNote(midi, SF_DEFAULT_VEL, safeDur, 0L);
            return;
        }
        audioEngine.playNote(midi, safeDur);
    }

    public void playChord(VoicedChord chord) {
        if (chord == null || closed.get()) {
            return;
        }
        playChordMidis(chord.midiNotes(), 1.85, state.isArpeggio());
    }

    public void playChordMidis(int[] midis, double durationSec, boolean arp) {
        if (closed.get() || midis == null || midis.length == 0) {
            return;
        }
        double safeDur = Math.max(0.08, Math.min(10.0, durationSec));
        if (soundFontLoader.isLoaded()) {
            int vel = midis.length <= 1 ? SF_DEFAULT_VEL : Math.max(58, 98 - midis.length * 6);
            long stepMs = arp ? SF_ARP_STEP_MS : 0L;
            int idx = 0;
            for (int midi : midis) {
                if (midi >= 0 && midi <= 127) {
                    scheduleSoundFontNote(midi, vel, safeDur, idx * stepMs);
                    idx++;
                }
            }
            return;
        }
        audioEngine.playChord(midis, safeDur, arp);
    }

    public void playChordSequence(List<VoicedChord> chords, int bpm) {
        stopSequence();
        if (closed.get() || chords == null || chords.isEmpty()) {
            return;
        }
        int safeBpm = Math.max(AppState.MIN_BPM, Math.min(AppState.MAX_BPM, bpm));
        int stepMs = Math.max(250, Math.round(60_000.0f / safeBpm) * 2);
        List<VoicedChord> snapshot = List.copyOf(chords);

        runOnEdt(() -> {
            final int[] index = {0};
            VoicedChord first = snapshot.get(0);
            playChordMidis(first.midiNotes(), stepMs / 1000.0 * 1.15, state.isArpeggio());
            index[0] = 1;
            if (snapshot.size() == 1) {
                return;
            }
            Timer timer = new Timer(stepMs, e -> {
                if (closed.get() || index[0] >= snapshot.size()) {
                    stopSequence();
                    return;
                }
                VoicedChord next = snapshot.get(index[0]++);
                playChordMidis(next.midiNotes(), stepMs / 1000.0 * 1.15, state.isArpeggio());
            });
            timer.setRepeats(true);
            sequenceTimer = timer;
            timer.start();
        });
    }

    public void playClick(boolean downbeat) {
        if (closed.get()) {
            return;
        }
        audioEngine.playClick(downbeat);
    }

    public void playSuccessChime() {
        if (closed.get()) {
            return;
        }
        audioEngine.playSuccessChime();
    }

    public void stopSequence() {
        Timer timer = sequenceTimer;
        sequenceTimer = null;
        if (timer != null) {
            timer.stop();
        }
    }

    // --- SoundFont scheduling (single Swing Timer) ---

    private void scheduleSoundFontNote(int midi, int velocity, double durationSec, long delayMs) {
        long durMs = Math.max(50L, Math.round(durationSec * 1000.0));
        runOnEdt(() -> {
            if (closed.get() || !soundFontLoader.isLoaded()) {
                return;
            }
            long now = System.currentTimeMillis();
            if (delayMs <= 0L) {
                soundFontLoader.playNote(midi, velocity);
                sfNoteOffDeadlinesMs.put(midi, now + durMs);
            } else {
                sfPendingNoteOns.add(new PendingSfNoteOn(midi, velocity, now + delayMs, durMs));
            }
            ensureSfTickTimer();
        });
    }

    private void ensureSfTickTimer() {
        if (sfTickTimer == null) {
            sfTickTimer = new Timer(SF_TICK_MS, e -> tickSoundFontScheduler());
            sfTickTimer.setRepeats(true);
        }
        if (!sfTickTimer.isRunning()) {
            sfTickTimer.start();
        }
    }

    private void tickSoundFontScheduler() {
        if (closed.get() || !soundFontLoader.isLoaded()) {
            stopSoundFontNotes();
            return;
        }
        long now = System.currentTimeMillis();

        if (!sfPendingNoteOns.isEmpty()) {
            Iterator<PendingSfNoteOn> it = sfPendingNoteOns.iterator();
            while (it.hasNext()) {
                PendingSfNoteOn pending = it.next();
                if (now >= pending.fireAtMs()) {
                    soundFontLoader.playNote(pending.midi(), pending.velocity());
                    sfNoteOffDeadlinesMs.put(pending.midi(), now + pending.durationMs());
                    it.remove();
                }
            }
        }

        if (!sfNoteOffDeadlinesMs.isEmpty()) {
            Iterator<Map.Entry<Integer, Long>> it = sfNoteOffDeadlinesMs.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Integer, Long> entry = it.next();
                if (now >= entry.getValue()) {
                    soundFontLoader.noteOff(entry.getKey());
                    it.remove();
                }
            }
        }

        if (sfPendingNoteOns.isEmpty() && sfNoteOffDeadlinesMs.isEmpty() && sfTickTimer != null) {
            sfTickTimer.stop();
        }
    }

    private void stopSoundFontNotes() {
        if (sfTickTimer != null) {
            sfTickTimer.stop();
        }
        sfPendingNoteOns.clear();
        if (soundFontLoader.isLoaded()) {
            for (Integer midi : sfNoteOffDeadlinesMs.keySet()) {
                soundFontLoader.noteOff(midi);
            }
        }
        sfNoteOffDeadlinesMs.clear();
    }

    // --- MIDI ---

    public List<String> connectMidi() {
        if (closed.get()) {
            return List.of();
        }
        List<String> devices = midiManager.connect();
        notifyMidiStatusChanged();
        return devices;
    }

    public void disconnectMidi() {
        midiManager.disconnect();
        notifyMidiStatusChanged();
    }

    public boolean isMidiConnected() {
        return midiManager.isConnected();
    }

    public List<String> getMidiDeviceNames() {
        return midiManager.getConnectedDeviceNames();
    }

    // --- Lifecycle ---

    public void stopAllTimers() {
        stopSequence();
        stopSoundFontNotes();
        ModeView active = getActiveView();
        if (active != null) {
            active.onModeHidden();
        }
    }

    public void saveState() {
        try {
            state.sanitize();
            repository.save(state);
        } catch (IOException | SecurityException ex) {
            showToast("Não foi possível salvar preferências locais.");
        }
    }

    private void notifyStateChanged() {
        Runnable task = () -> {
            for (Runnable listener : stateListeners) {
                listener.run();
            }
        };
        runOnEdt(task);
    }

    private void notifyMidiStatusChanged() {
        Runnable task = () -> {
            for (Runnable listener : midiListeners) {
                listener.run();
            }
        };
        runOnEdt(task);
    }

    private static void runOnEdt(Runnable task) {
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        if (SwingUtilities.isEventDispatchThread()) {
            stopAllTimers();
        } else {
            stopSequence();
            if (sfTickTimer != null) {
                sfTickTimer.stop();
            }
            sfPendingNoteOns.clear();
            sfNoteOffDeadlinesMs.clear();
        }
        saveState();
        midiManager.close();
        soundFontLoader.close();
        audioEngine.close();
    }
}
