package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.audio.AudioEngine;
import com.ericlopes.voicinglab.audio.SoundFontLoader;
import com.ericlopes.voicinglab.audio.StudioSynthEngine;
import com.ericlopes.voicinglab.audio.Timbre;
import com.ericlopes.voicinglab.midi.MidiInputManager;
import com.ericlopes.voicinglab.midi.MidiNoteListener;
import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.persistence.SavedMastery;
import com.ericlopes.voicinglab.persistence.StateRepository;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.NotationStyle;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.lessons.ChordKey;
import com.ericlopes.voicinglab.theory.lessons.ChordMastery;
import com.ericlopes.voicinglab.theory.lessons.MasteryProgress;
import com.ericlopes.voicinglab.theory.lessons.StudySessions;
import com.ericlopes.voicinglab.theory.lessons.TheoryProgress;
import com.ericlopes.voicinglab.theory.lessons.TrailQuality;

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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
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
    private static final int MAX_PENDING_SF_NOTES = 256;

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
    private final Object stateLock = new Object();
    private final AppState state;
    private final TheoryProgress theoryProgress;
    private final ChordMastery chordMastery;
    private final StudySessions studySessions;
    private final AudioEngine audioEngine;
    private final SoundFontLoader soundFontLoader;
    private final MidiInputManager midiManager;
    private final ExecutorService sfLoaderExecutor;

    private final List<Runnable> stateListeners = new CopyOnWriteArrayList<>();
    private final List<Runnable> midiListeners = new CopyOnWriteArrayList<>();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    // Tracked SoundFont scheduled events (single timer, zero timer leaks)
    private final Object sfQueueLock = new Object();
    private final Map<Integer, Long> sfNoteOffDeadlinesMs = new HashMap<>();
    private final List<PendingSfNoteOn> sfPendingNoteOns = new ArrayList<>();
    private volatile Timer sfTickTimer;

    // Tracked chord sequence playback timer
    private volatile Timer sequenceTimer;

    // Runtime UI state
    private volatile ModeId currentMode = ModeId.HOME;
    private volatile boolean zenMode;
    private volatile Consumer<ModeId> modeNavigator;
    private volatile Consumer<String> toastHandler;
    private volatile Supplier<ModeView> activeViewSupplier;
    private volatile Consumer<ThemePreset> themeApplier;
    private volatile MidiNoteListener noteInputHandler;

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
        this.theoryProgress = new TheoryProgress(state.getCompletedTheoryLessons(), state.getSolvedChallenges(),
                state.isTheoryFreeMode(), this::persistTheoryProgress);
        creditDiscoveredChords(state);
        Map<String, MasteryProgress> savedMastery = new LinkedHashMap<>();
        state.getChordMastery().forEach((id, m) -> savedMastery.put(id,
                new MasteryProgress(m.getMemory(), m.getProgression(), m.getExercises())));
        this.chordMastery = new ChordMastery(savedMastery, this::persistChordMastery);
        this.studySessions = new StudySessions(theoryProgress, chordMastery);

        this.soundFontLoader = new SoundFontLoader();
        this.sfLoaderExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "voicing-lab-sf-loader");
            t.setDaemon(true);
            return t;
        });
        Timbre initialTimbre;
        int initialReverb;
        synchronized (stateLock) {
            initialTimbre = Timbre.fromName(state.getTimbre());
            initialReverb = state.getReverbPercent();
        }
        this.audioEngine.setTimbre(initialTimbre);
        this.audioEngine.setReverbPercent(initialReverb);
        this.audioEngine.start();

        scheduleRestoreSavedSoundFont();

        // A device note sounds on the MIDI thread itself; the screen is told afterwards on the EDT.
        this.midiManager = new MidiInputManager(
                new MidiNoteListener() {
                    @Override
                    public void onNoteOn(int midi, int velocity) {
                        soundNoteNow(midi, velocity);
                    }

                    @Override
                    public void onNoteOff(int midi) {
                        // The built-in voices end by themselves.
                    }
                },
                new MidiNoteListener() {
                    @Override
                    public void onNoteOn(int midi, int velocity) {
                        notifyNoteOn(midi, velocity);
                    }

                    @Override
                    public void onNoteOff(int midi) {
                        notifyNoteOff(midi);
                    }
                },
                AppController::runOnEdt);
    }

    /**
     * Installs the shell handler that lights and forwards every external note, so MIDI input
     * behaves the same in every mode. The note has already sounded when the handler is called,
     * and it sounds even when there is no handler.
     */
    public void setNoteInputHandler(MidiNoteListener handler) {
        this.noteInputHandler = handler;
    }

    /**
     * Note from a MIDI device, in one call: it sounds first, on the calling thread, and the screen
     * is told afterwards on the EDT. Real devices reach {@link MidiInputManager}, which does the
     * same in two steps; this entry point serves tests and other callers that already hold a note.
     */
    public void dispatchNoteOn(int midi, int velocity) {
        if (closed.get()) {
            return;
        }
        soundNoteNow(midi, velocity);
        runOnEdt(() -> notifyNoteOn(midi, velocity));
    }

    public void dispatchNoteOff(int midi) {
        if (closed.get()) {
            return;
        }
        runOnEdt(() -> notifyNoteOff(midi));
    }

    /** Sounds a live note, as hard as the key was hit, without touching the interface; safe on any thread. */
    private void soundNoteNow(int midi, int velocity) {
        if (closed.get()) {
            return;
        }
        playNote(midi, 1.1, velocity);
    }

    private void notifyNoteOn(int midi, int velocity) {
        MidiNoteListener handler = this.noteInputHandler;
        if (!closed.get() && handler != null) {
            handler.onNoteOn(midi, velocity);
        }
    }

    private void notifyNoteOff(int midi) {
        MidiNoteListener handler = this.noteInputHandler;
        if (!closed.get() && handler != null) {
            handler.onNoteOff(midi);
        }
    }

    private void scheduleRestoreSavedSoundFont() {
        String rawPath;
        synchronized (stateLock) {
            rawPath = state.getSoundFontPath();
        }
        if (rawPath == null || rawPath.isBlank()) {
            return;
        }
        try {
            sfLoaderExecutor.execute(() -> {
                if (closed.get()) {
                    return;
                }
                try {
                    soundFontLoader.load(rawPath);
                    if (!closed.get()) {
                        notifyStateChanged();
                    }
                } catch (IllegalArgumentException | IOException ex) {
                    synchronized (stateLock) {
                        state.setSoundFontPath("");
                    }
                    if (!closed.get()) {
                        saveState();
                        notifyStateChanged();
                    }
                }
            });
        } catch (RejectedExecutionException ignored) {
            // Executor already shutting down.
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

    public void removeMidiStatusListener(Runnable listener) {
        midiListeners.remove(listener);
    }

    public void clearShellBindings() {
        this.modeNavigator = null;
        this.toastHandler = null;
        this.activeViewSupplier = null;
        this.noteInputHandler = null;
        stateListeners.clear();
        midiListeners.clear();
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

    public void setThemeApplier(Consumer<ThemePreset> applier) {
        this.themeApplier = applier;
    }

    public ThemePreset getThemePreset() {
        String raw;
        synchronized (stateLock) {
            raw = state.getThemePreset();
        }
        return ThemePreset.fromName(raw);
    }

    public void setThemePreset(ThemePreset preset) {
        if (preset == null || closed.get()) {
            return;
        }
        String serialized = preset.name();
        synchronized (stateLock) {
            if (serialized.equals(state.getThemePreset())) {
                return;
            }
            state.setThemePreset(serialized);
        }
        saveState();
        Consumer<ThemePreset> applier = this.themeApplier;
        if (applier != null) {
            runOnEdt(() -> applier.accept(preset));
        } else {
            notifyStateChanged();
        }
    }

    /**
     * Rebuilds the visible shell after a change of {@link StudioTheme} font or button shape,
     * the same way a theme change does.
     */
    public void refreshAppearance() {
        Consumer<ThemePreset> applier = this.themeApplier;
        if (applier != null && !closed.get()) {
            ThemePreset preset = getThemePreset();
            runOnEdt(() -> applier.accept(preset));
        }
    }

    /** Puts the saved theme, font and button shape in {@link StudioTheme}, before the first window is built. */
    public void restoreAppearance() {
        StudioTheme.setFontChoice(FontChoice.fromName(getFontId()));
        StudioTheme.setButtonShape(ButtonShape.fromId(getButtonShape()));
        StudioTheme.apply(getThemePreset());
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
        synchronized (stateLock) {
            return state.getKeyPc();
        }
    }

    public void setKeyPc(int keyPc, boolean announce) {
        int wrapped = NoteName.wrapPc(keyPc);
        boolean changed;
        AccidentalMode acc;
        synchronized (stateLock) {
            if (state.getKeyPc() == wrapped) {
                return;
            }
            state.setKeyPc(wrapped);
            changed = true;
            acc = getAccidentalModeLocked();
        }
        if (changed) {
            saveState();
            notifyStateChanged();
            if (announce) {
                showToast("Tom: " + NoteName.format(wrapped, acc));
            }
        }
    }

    public void transposeKey(int semitones) {
        int next;
        synchronized (stateLock) {
            next = state.getKeyPc() + semitones;
        }
        setKeyPc(next, true);
    }

    public AccidentalMode getAccidentalMode() {
        synchronized (stateLock) {
            return getAccidentalModeLocked();
        }
    }

    private AccidentalMode getAccidentalModeLocked() {
        return "SHARP".equalsIgnoreCase(state.getAccidentalMode())
                ? AccidentalMode.SHARP
                : AccidentalMode.FLAT;
    }

    public void setAccidentalMode(AccidentalMode mode) {
        if (mode == null) {
            return;
        }
        String value = mode == AccidentalMode.SHARP ? "SHARP" : "FLAT";
        synchronized (stateLock) {
            if (value.equals(state.getAccidentalMode())) {
                return;
            }
            state.setAccidentalMode(value);
        }
        saveState();
        notifyStateChanged();
    }

    public NotationStyle getNotationStyle() {
        String raw;
        synchronized (stateLock) {
            raw = state.getNotationStyle();
        }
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
        synchronized (stateLock) {
            if (serialized.equals(state.getNotationStyle())) {
                return;
            }
            state.setNotationStyle(serialized);
        }
        saveState();
        notifyStateChanged();
    }

    public String getPreferredStyle() {
        synchronized (stateLock) {
            return state.getPreferredStyle();
        }
    }

    public void setPreferredStyle(String style) {
        String safe = (style == null || style.isBlank()) ? "Nenhum" : style.trim();
        synchronized (stateLock) {
            if (safe.equals(state.getPreferredStyle())) {
                return;
            }
            state.setPreferredStyle(safe);
        }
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
        synchronized (stateLock) {
            state.setTimbre(timbre.name());
        }
        saveState();
        notifyStateChanged();
    }

    public int getReverbPercent() {
        return audioEngine.getReverbPercent();
    }

    public void setReverbPercentLive(int percent) {
        int clamped = Math.max(AppState.MIN_REVERB_PERCENT, Math.min(AppState.MAX_REVERB_PERCENT, percent));
        audioEngine.setReverbPercent(clamped);
        synchronized (stateLock) {
            state.setReverbPercent(clamped);
        }
    }

    public void setReverbPercent(int percent) {
        int clamped = Math.max(AppState.MIN_REVERB_PERCENT, Math.min(AppState.MAX_REVERB_PERCENT, percent));
        audioEngine.setReverbPercent(clamped);
        synchronized (stateLock) {
            state.setReverbPercent(clamped);
        }
        saveState();
        notifyStateChanged();
    }

    public boolean isArpeggio() {
        synchronized (stateLock) {
            return state.isArpeggio();
        }
    }

    public void setArpeggio(boolean arpeggio) {
        synchronized (stateLock) {
            if (state.isArpeggio() == arpeggio) {
                return;
            }
            state.setArpeggio(arpeggio);
        }
        saveState();
        notifyStateChanged();
    }

    public boolean isShowPianoNotes() {
        synchronized (stateLock) {
            return state.isShowPianoNotes();
        }
    }

    public void setShowPianoNotes(boolean show) {
        synchronized (stateLock) {
            if (state.isShowPianoNotes() == show) {
                return;
            }
            state.setShowPianoNotes(show);
        }
        saveState();
        notifyStateChanged();
    }

    public boolean isShowPianoQwerty() {
        synchronized (stateLock) {
            return state.isShowPianoQwerty();
        }
    }

    public void setShowPianoQwerty(boolean show) {
        synchronized (stateLock) {
            if (state.isShowPianoQwerty() == show) {
                return;
            }
            state.setShowPianoQwerty(show);
        }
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
        synchronized (stateLock) {
            return List.copyOf(state.getCompletedLessons());
        }
    }

    public void setCompletedLessons(List<String> lessons) {
        synchronized (stateLock) {
            state.setCompletedLessons(lessons == null ? List.of() : lessons);
            state.sanitize();
        }
        saveState();
        notifyStateChanged();
    }

    public void toggleLessonCompleted(String lessonId) {
        if (lessonId == null || lessonId.isBlank()) {
            return;
        }
        synchronized (stateLock) {
            List<String> list = new ArrayList<>(state.getCompletedLessons());
            if (list.contains(lessonId)) {
                list.remove(lessonId);
            } else {
                list.add(lessonId);
            }
            state.setCompletedLessons(list);
            state.sanitize();
        }
        saveState();
        notifyStateChanged();
    }

    /** Live theory progress. Use it on the event dispatch thread; every change is saved and notified. */
    public TheoryProgress getTheoryProgress() {
        return theoryProgress;
    }

    /** Live mastery of the trail chords. Use it on the event dispatch thread; every change is saved and notified. */
    public ChordMastery getChordMastery() {
        return chordMastery;
    }

    /** Running lesson, exercise and trail sessions, shared by every window built on this controller. */
    public StudySessions getStudySessions() {
        return studySessions;
    }

    /**
     * Earlier versions only kept which trail chords had been played once. Each of those is worth one recall from
     * memory, never more, and the credit is given a single time. The old list stays in the file.
     */
    private static void creditDiscoveredChords(AppState state) {
        if (state.isDiscoveriesMigrated()) {
            return;
        }
        Map<String, SavedMastery> mastery = new LinkedHashMap<>(state.getChordMastery());
        state.getDiscoveredChords().forEach((root, qualities) -> {
            for (String quality : qualities) {
                ChordQuality.fromKey(quality).flatMap(TrailQuality::fromChordQuality)
                        .flatMap(q -> ChordKey.parse(root + "-" + q.key()))
                        .ifPresent(key -> mastery.merge(key.id(), new SavedMastery(1, 0, 0), (known, credit) ->
                                new SavedMastery(Math.max(1, known.getMemory()), known.getProgression(), known.getExercises())));
            }
        });
        state.setChordMastery(mastery);
        state.setDiscoveriesMigrated(true);
    }

    private void persistTheoryProgress() {
        synchronized (stateLock) {
            state.setCompletedTheoryLessons(new ArrayList<>(theoryProgress.completedLessons()));
            state.setSolvedChallenges(new ArrayList<>(theoryProgress.solvedChallenges()));
            state.setTheoryFreeMode(theoryProgress.isFreeMode());
        }
        saveState();
        notifyStateChanged();
    }

    private void persistChordMastery() {
        Map<String, SavedMastery> saved = new LinkedHashMap<>();
        chordMastery.snapshot().forEach((id, m) ->
                saved.put(id, new SavedMastery(m.memory(), m.progression(), m.exercises())));
        synchronized (stateLock) {
            state.setChordMastery(saved);
        }
        saveState();
        notifyStateChanged();
    }

    /** Last screen used in a navigation area, or {@code fallback} when none was saved. */
    public String getLastScreen(String area, String fallback) {
        synchronized (stateLock) {
            return state.getLastScreens().getOrDefault(area, fallback);
        }
    }

    /** Remembers the screen of an area. Ids take letters, digits, dash and underscore, up to 32 characters. */
    public void setLastScreen(String area, String screen) {
        synchronized (stateLock) {
            if (Objects.equals(screen, state.getLastScreens().get(area))) {
                return;
            }
            Map<String, String> screens = new LinkedHashMap<>(state.getLastScreens());
            screens.put(area, screen);
            state.setLastScreens(screens);
            state.sanitize();
        }
        saveState();
    }

    /** Id of the voicing lesson last studied; empty before the first one. */
    public String getVoicingLesson() {
        synchronized (stateLock) {
            return state.getVoicingLesson();
        }
    }

    /** Index of the chord last studied inside {@link #getVoicingLesson()}. */
    public int getVoicingChord() {
        synchronized (stateLock) {
            return state.getVoicingChord();
        }
    }

    /** Remembers where the user is in Aulas. Views are not notified. */
    public void setVoicingPosition(String lessonId, int chordIndex) {
        synchronized (stateLock) {
            if (Objects.equals(lessonId, state.getVoicingLesson()) && chordIndex == state.getVoicingChord()) {
                return;
            }
            state.setVoicingLesson(lessonId);
            state.setVoicingChord(chordIndex);
            state.sanitize();
        }
        saveState();
    }

    /** Identifier of the interface font; empty means the default one. */
    public String getFontId() {
        synchronized (stateLock) {
            return state.getFontId();
        }
    }

    public void setFontId(String fontId) {
        synchronized (stateLock) {
            state.setFontId(fontId);
            state.sanitize();
        }
        saveState();
        notifyStateChanged();
    }

    /** {@code SOFT}, {@code PILL} or {@code STRAIGHT}. */
    public String getButtonShape() {
        synchronized (stateLock) {
            return state.getButtonShape();
        }
    }

    public void setButtonShape(String shape) {
        synchronized (stateLock) {
            state.setButtonShape(shape);
            state.sanitize();
        }
        saveState();
        notifyStateChanged();
    }

    public List<SavedChordEntry> getPanelBuilder() {
        synchronized (stateLock) {
            List<SavedChordEntry> copy = new ArrayList<>();
            for (SavedChordEntry entry : state.getPanelBuilder()) {
                if (entry != null) {
                    copy.add(entry.copy());
                }
            }
            return copy;
        }
    }

    public void setPanelBuilder(List<SavedChordEntry> entries) {
        synchronized (stateLock) {
            state.setPanelBuilder(entries == null ? List.of() : entries);
            state.sanitize();
        }
        saveState();
        notifyStateChanged();
    }

    public List<SavedChordEntry> getCustomMetroChords() {
        synchronized (stateLock) {
            List<SavedChordEntry> copy = new ArrayList<>();
            for (SavedChordEntry entry : state.getCustomMetroChords()) {
                if (entry != null) {
                    copy.add(entry.copy());
                }
            }
            return copy;
        }
    }

    public void setCustomMetroChords(List<SavedChordEntry> entries) {
        synchronized (stateLock) {
            state.setCustomMetroChords(entries == null ? List.of() : entries);
            state.sanitize();
        }
        saveState();
        notifyStateChanged();
    }

    public int getCompletedWorkouts() {
        synchronized (stateLock) {
            return state.getCompletedWorkouts();
        }
    }

    public void setCompletedWorkouts(int count) {
        int clamped = Math.max(0, Math.min(AppState.MAX_WORKOUTS, count));
        synchronized (stateLock) {
            if (state.getCompletedWorkouts() == clamped) {
                return;
            }
            state.setCompletedWorkouts(clamped);
        }
        saveState();
        notifyStateChanged();
    }

    public int getReharmBpm() {
        synchronized (stateLock) {
            return state.getReharmBpm();
        }
    }

    public void setReharmBpm(int bpm) {
        int clamped = Math.max(AppState.MIN_BPM, Math.min(AppState.MAX_BPM, bpm));
        synchronized (stateLock) {
            if (state.getReharmBpm() == clamped) {
                return;
            }
            state.setReharmBpm(clamped);
        }
        saveState();
        notifyStateChanged();
    }

    public int getReharmBeats() {
        synchronized (stateLock) {
            return state.getReharmBeats();
        }
    }

    public void setReharmBeats(int beats) {
        int clamped = Math.max(AppState.MIN_BEATS, Math.min(AppState.MAX_BEATS, beats));
        synchronized (stateLock) {
            if (state.getReharmBeats() == clamped) {
                return;
            }
            state.setReharmBeats(clamped);
        }
        saveState();
        notifyStateChanged();
    }

    public String getSoundFontPath() {
        synchronized (stateLock) {
            return state.getSoundFontPath();
        }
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
        try {
            soundFontLoader.load(path);
            Path loaded = soundFontLoader.getLoadedPath();
            synchronized (stateLock) {
                state.setSoundFontPath(loaded == null ? "" : loaded.toString());
            }
            saveState();
            notifyStateChanged();
        } catch (IllegalArgumentException | IOException ex) {
            synchronized (stateLock) {
                state.setSoundFontPath("");
            }
            saveState();
            notifyStateChanged();
            throw ex;
        }
    }

    /**
     * Loads a SoundFont off the EDT and invokes {@code onResult} on the EDT with {@code null}
     * on success or a safe error message on failure.
     */
    public void loadSoundFontAsync(Path path, Consumer<String> onResult) {
        if (closed.get() || path == null) {
            return;
        }
        try {
            sfLoaderExecutor.execute(() -> {
                if (closed.get()) {
                    return;
                }
                String error = null;
                try {
                    loadSoundFont(path);
                } catch (IllegalArgumentException | IOException ex) {
                    error = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                }
                if (!closed.get() && onResult != null) {
                    final String resultError = error;
                    SwingUtilities.invokeLater(() -> onResult.accept(resultError));
                }
            });
        } catch (RejectedExecutionException ignored) {
            // Executor already shutting down.
        }
    }

    public void clearSoundFont() {
        stopSoundFontNotes();
        soundFontLoader.unload();
        synchronized (stateLock) {
            state.setSoundFontPath("");
        }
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

    /**
     * Plays a note as hard as a key was hit, with {@code midiVelocity} from 1 to 127. The built-in
     * voices change in loudness and brightness; a loaded SoundFont picks its own sample layer.
     */
    public void playNote(int midi, double durationSec, int midiVelocity) {
        if (closed.get() || midi < 0 || midi > 127) {
            return;
        }
        int velocity = Math.max(1, Math.min(127, midiVelocity));
        double safeDur = Math.max(0.05, Math.min(10.0, durationSec));
        if (soundFontLoader.isLoaded()) {
            scheduleSoundFontNote(midi, velocity, safeDur, 0L);
            return;
        }
        audioEngine.playNote(midi, safeDur, StudioSynthEngine.gainForMidiVelocity(velocity));
    }

    public void playChord(VoicedChord chord) {
        if (chord == null || closed.get()) {
            return;
        }
        playChordMidis(chord.midiNotes(), 1.85, isArpeggio());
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
            if (closed.get()) {
                return;
            }
            stopSequence();
            final int[] index = {0};
            VoicedChord first = snapshot.get(0);
            playChordMidis(first.midiNotes(), stepMs / 1000.0 * 1.15, isArpeggio());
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
                playChordMidis(next.midiNotes(), stepMs / 1000.0 * 1.15, isArpeggio());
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
                synchronized (sfQueueLock) {
                    sfNoteOffDeadlinesMs.put(midi, now + durMs);
                }
            } else {
                synchronized (sfQueueLock) {
                    while (sfPendingNoteOns.size() >= MAX_PENDING_SF_NOTES) {
                        sfPendingNoteOns.remove(0);
                    }
                    sfPendingNoteOns.add(new PendingSfNoteOn(midi, velocity, now + delayMs, durMs));
                }
            }
            ensureSfTickTimer();
        });
    }

    private void ensureSfTickTimer() {
        Timer tick = sfTickTimer;
        if (tick == null) {
            tick = new Timer(SF_TICK_MS, e -> tickSoundFontScheduler());
            tick.setRepeats(true);
            sfTickTimer = tick;
        }
        if (!tick.isRunning()) {
            tick.start();
        }
    }

    private void tickSoundFontScheduler() {
        if (closed.get() || !soundFontLoader.isLoaded()) {
            stopSoundFontNotes();
            return;
        }
        long now = System.currentTimeMillis();
        List<PendingSfNoteOn> dueOns = null;
        List<Integer> dueOffs = null;
        boolean empty;

        synchronized (sfQueueLock) {
            if (!sfPendingNoteOns.isEmpty()) {
                Iterator<PendingSfNoteOn> it = sfPendingNoteOns.iterator();
                while (it.hasNext()) {
                    PendingSfNoteOn pending = it.next();
                    if (now >= pending.fireAtMs()) {
                        if (dueOns == null) {
                            dueOns = new ArrayList<>();
                        }
                        dueOns.add(pending);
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
                        if (dueOffs == null) {
                            dueOffs = new ArrayList<>();
                        }
                        dueOffs.add(entry.getKey());
                        it.remove();
                    }
                }
            }

            empty = sfPendingNoteOns.isEmpty() && sfNoteOffDeadlinesMs.isEmpty();
        }

        if (dueOns != null) {
            for (PendingSfNoteOn pending : dueOns) {
                soundFontLoader.playNote(pending.midi(), pending.velocity());
            }
        }
        if (dueOffs != null) {
            for (Integer midi : dueOffs) {
                soundFontLoader.noteOff(midi);
            }
        }
        if (empty) {
            Timer tick = sfTickTimer;
            if (tick != null) {
                tick.stop();
            }
        }
    }

    private void stopSoundFontNotes() {
        Timer tick = sfTickTimer;
        if (tick != null) {
            tick.stop();
        }
        List<Integer> toNoteOff;
        synchronized (sfQueueLock) {
            sfPendingNoteOns.clear();
            toNoteOff = sfNoteOffDeadlinesMs.isEmpty() ? List.of() : new ArrayList<>(sfNoteOffDeadlinesMs.keySet());
            sfNoteOffDeadlinesMs.clear();
        }
        if (!toNoteOff.isEmpty() && soundFontLoader.isLoaded()) {
            for (Integer midi : toNoteOff) {
                soundFontLoader.noteOff(midi);
            }
        }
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
            synchronized (stateLock) {
                state.sanitize();
                repository.save(state);
            }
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
    public synchronized void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        stopSequence();
        Timer tick = sfTickTimer;
        if (tick != null) {
            tick.stop();
        }
        synchronized (sfQueueLock) {
            sfPendingNoteOns.clear();
            sfNoteOffDeadlinesMs.clear();
        }
        ModeView active = getActiveView();
        if (active != null) {
            if (SwingUtilities.isEventDispatchThread()) {
                active.onModeHidden();
            } else {
                SwingUtilities.invokeLater(active::onModeHidden);
            }
        }
        saveState();
        sfLoaderExecutor.shutdownNow();
        try {
            sfLoaderExecutor.awaitTermination(500, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        midiManager.close();
        soundFontLoader.close();
        audioEngine.close();
        themeApplier = null;
    }
}
