package com.ericlopes.voicinglab;

import com.ericlopes.voicinglab.audio.StudioSynthEngine;
import com.ericlopes.voicinglab.audio.Timbre;
import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.persistence.StateRepository;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ChordTone;
import com.ericlopes.voicinglab.theory.Hand;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.lessons.ExerciseKind;
import com.ericlopes.voicinglab.theory.lessons.ExercisePicker;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.MainFrame;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.StudioTheme;
import com.ericlopes.voicinglab.ui.ThemePreset;
import com.ericlopes.voicinglab.ui.views.ArpeggioPanel;
import com.ericlopes.voicinglab.ui.views.EarPanel;
import com.ericlopes.voicinglab.ui.views.FreePlayPanel;
import com.ericlopes.voicinglab.ui.views.ExercisesPanel;
import com.ericlopes.voicinglab.ui.views.GridPanel;
import com.ericlopes.voicinglab.ui.views.HomePanel;
import com.ericlopes.voicinglab.ui.views.JamPanel;
import com.ericlopes.voicinglab.ui.views.LessonsPanel;
import com.ericlopes.voicinglab.ui.views.ReharmPanel;
import com.ericlopes.voicinglab.ui.views.RhythmPanel;
import com.ericlopes.voicinglab.ui.views.TheoryPanel;
import com.ericlopes.voicinglab.ui.views.TrailsPanel;
import com.ericlopes.voicinglab.ui.views.VoiceLeadingPanel;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Rectangle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Application entry point supporting {@code --version} and {@code --self-test} headless checks.
 */
public final class VoicingLabApp {

    public static final String VERSION = "1.0.0";

    private VoicingLabApp() {
    }

    public static void main(String[] args) {
        if (args != null && args.length > 0) {
            String flag = args[0];
            if ("--version".equals(flag)) {
                System.out.println("Voicing Lab " + VERSION);
                System.exit(0);
                return;
            }
            if ("--self-test".equals(flag)) {
                int code = runSelfTest();
                System.exit(code);
                return;
            }
        }

        SwingUtilities.invokeLater(() -> {
            AppController controller = new AppController();
            controller.restoreAppearance();

            Thread shutdownHook = new Thread(controller::close, "voicing-lab-shutdown");
            Runtime.getRuntime().addShutdownHook(shutdownHook);

            AtomicReference<MainFrame> frameRef = new AtomicReference<>();
            controller.setThemeApplier((ThemePreset preset) -> {
                MainFrame oldFrame = frameRef.get();
                Rectangle bounds = oldFrame == null ? null : oldFrame.getBounds();
                int extendedState = oldFrame == null ? JFrame.NORMAL : oldFrame.getExtendedState();
                ModeId currentMode = controller.getCurrentMode();
                boolean dockCollapsed = oldFrame != null && oldFrame.getPianoDock().isCollapsed();
                boolean appearanceOpen = oldFrame != null && oldFrame.isAppearanceOpen();

                StudioTheme.apply(preset);
                if (oldFrame != null) {
                    oldFrame.detachForRebuild();
                }
                MainFrame rebuilt = buildAndShowFrame(controller, shutdownHook, frameRef, currentMode, bounds, extendedState, dockCollapsed);
                if (appearanceOpen) {
                    // The change came from this panel: keep it open so options can be compared.
                    SwingUtilities.invokeLater(rebuilt::openAppearance);
                }
            });

            buildAndShowFrame(controller, shutdownHook, frameRef, ModeId.HOME, null, JFrame.NORMAL, false);
        });
    }

    private static MainFrame buildAndShowFrame(
            AppController controller,
            Thread shutdownHook,
            AtomicReference<MainFrame> frameRef,
            ModeId initialMode,
            Rectangle bounds,
            int extendedState,
            boolean dockCollapsed
    ) {
        MainFrame frame = new MainFrame(controller);
        frameRef.set(frame);
        frame.setOnCleanDispose(() -> {
            try {
                Runtime.getRuntime().removeShutdownHook(shutdownHook);
            } catch (IllegalStateException ignored) {
                // JVM shutdown is already in progress.
            }
        });
        registerAllViews(frame, controller);
        frame.selectMode(initialMode == null ? ModeId.HOME : initialMode);
        if (dockCollapsed) {
            frame.getPianoDock().setCollapsed(true);
        }
        if (bounds != null) {
            frame.setBounds(bounds);
        }
        if (extendedState != JFrame.NORMAL) {
            frame.setExtendedState(extendedState);
        }
        frame.setVisible(true);
        return frame;
    }

    /**
     * Installs every finished view. The mode ids name the screen the user sees, so the note trails
     * live in {@code WORKOUT} (Trilhas), the chord detector in {@code INPUT} (Livre) and the
     * five-minute progression loop in {@code JAM}.
     */
    static void registerAllViews(MainFrame frame, AppController controller) {
        PianoDockPanel dock = frame.getPianoDock();
        ArpeggioPanel arpeggioPanel = new ArpeggioPanel(controller, dock);
        RhythmPanel rhythmPanel = new RhythmPanel(controller, dock);
        java.util.function.Consumer<ModeId> navigate = target -> {
            if (target == ModeId.ARPEGGIO) {
                arpeggioPanel.loadCustomSource();
            } else if (target == ModeId.METRONOME) {
                rhythmPanel.loadSentProgression();
            }
            frame.selectMode(target);
        };

        registerStudyViews(frame, controller);
        frame.registerView(ModeId.LESSONS, new LessonsPanel(controller, dock, frame::selectMode));
        frame.registerView(ModeId.GRID, new GridPanel(controller, dock, navigate));
        frame.registerView(ModeId.METRONOME, rhythmPanel);
        frame.registerView(ModeId.EAR, new EarPanel(controller, dock));
        frame.registerView(ModeId.ARPEGGIO, arpeggioPanel);
        frame.registerView(ModeId.VOICE_LEADING, new VoiceLeadingPanel(controller, dock));
        frame.registerView(ModeId.REHARM, new ReharmPanel(controller, dock, navigate));
        frame.registerView(ModeId.INPUT, new FreePlayPanel(controller, dock));
        frame.registerView(ModeId.JAM, new JamPanel(controller, dock));
    }

    /** Home, theory, exercises and trails send the user to one another. */
    private static void registerStudyViews(MainFrame frame, AppController controller) {
        PianoDockPanel dock = frame.getPianoDock();
        AtomicReference<TheoryPanel> theory = new AtomicReference<>();
        ExercisesPanel exercises = new ExercisesPanel(controller, dock, lesson -> {
            if (lesson == ExercisesPanel.LESSON_INDEX) {
                theory.get().showIndex();
            } else {
                theory.get().openLesson(lesson);
            }
            controller.switchMode(ModeId.THEORY);
        });
        theory.set(new TheoryPanel(controller, dock, lesson -> {
            if (exercises.startExam(lesson)) {
                controller.switchMode(ModeId.EXERCISES);
            }
        }));
        TrailsPanel trails = new TrailsPanel(controller, dock, chord -> {
            exercises.practise(ExerciseKind.TRAIL_CHORDS, chord.rootPc());
            controller.switchMode(ModeId.EXERCISES);
        });
        HomePanel home = new HomePanel(controller, dock, item -> {
            switch (item.target()) {
                case THEORY_LESSON -> theory.get().openLesson(item.lesson());
                case MIXED_EXERCISES -> exercises.practise(ExerciseKind.MIXED, ExercisePicker.ANY_TONIC);
                case TRAIL -> trails.select(item.chord());
                case VOICING_LESSON, EAR -> { }
            }
            controller.switchMode(item.target().mode());
        });
        frame.registerView(ModeId.HOME, home);
        frame.registerView(ModeId.THEORY, theory.get());
        frame.registerView(ModeId.EXERCISES, exercises);
        frame.registerView(ModeId.WORKOUT, trails);
    }

    private static int runSelfTest() {
        Path tempDir = null;
        try {
            // 1. Offline synth render check (8 blocks, finite non-NaN)
            try (StudioSynthEngine synth = new StudioSynthEngine()) {
                synth.enqueueNoteImmediate(60, 0.5, 0.7f, Timbre.PIANO);
                float[] left = new float[StudioSynthEngine.BLOCK_FRAMES];
                float[] right = new float[StudioSynthEngine.BLOCK_FRAMES];
                double energy = 0.0;
                for (int b = 0; b < 8; b++) {
                    synth.renderBlock(left, right, StudioSynthEngine.BLOCK_FRAMES);
                    for (int i = 0; i < StudioSynthEngine.BLOCK_FRAMES; i++) {
                        if (!Float.isFinite(left[i]) || !Float.isFinite(right[i])) {
                            throw new IllegalStateException("Non-finite audio sample detected at block " + b + ", frame " + i);
                        }
                        energy += Math.abs(left[i]) + Math.abs(right[i]);
                    }
                }
                if (energy <= 0.0) {
                    throw new IllegalStateException("Audio synth produced silence for triggered note");
                }
            }

            // 2. Verify all 216 teacher two-hand shapes (12 roots x 18 qualities)
            int shapeCount = 0;
            for (int root = 0; root < 12; root++) {
                for (ChordQuality quality : ChordQuality.values()) {
                    List<ChordTone> tones = VoicingEngine.buildTeacherTwoHandTones(root, quality, AccidentalMode.FLAT);
                    if (tones.size() != 5) {
                        throw new IllegalStateException("Expected 5 tones for " + root + " " + quality.key() + ", got " + tones.size());
                    }
                    int maxLh = Integer.MIN_VALUE;
                    int minRh = Integer.MAX_VALUE;
                    for (ChordTone tone : tones) {
                        int midi = tone.midi();
                        if (midi < NoteName.PIANO_MIN || midi > NoteName.PIANO_MAX) {
                            throw new IllegalStateException("Tone out of keyboard range: " + midi);
                        }
                        if (tone.hand() == Hand.LH) {
                            maxLh = Math.max(maxLh, midi);
                        } else {
                            minRh = Math.min(minRh, midi);
                        }
                    }
                    if (maxLh >= minRh) {
                        throw new IllegalStateException("LH/RH overlap for " + root + " " + quality.key());
                    }
                    shapeCount++;
                }
            }
            if (shapeCount != 216) {
                throw new IllegalStateException("Expected 216 teacher shapes, verified " + shapeCount);
            }

            // 3. StateRepository round-trip check in temp directory
            tempDir = Files.createTempDirectory("voicing-lab-selftest-");
            Path stateFile = tempDir.resolve("state.json");
            StateRepository repo = new StateRepository(stateFile);
            AppState sample = new AppState();
            sample.setKeyPc(7);
            sample.setAccidentalMode("SHARP");
            sample.setNotationStyle("BR");
            sample.setTimbre("RHODES");
            sample.setReverbPercent(35);
            repo.save(sample);

            AppState reloaded = repo.load();
            if (reloaded.getKeyPc() != 7
                    || !"SHARP".equals(reloaded.getAccidentalMode())
                    || !"BR".equals(reloaded.getNotationStyle())
                    || !"RHODES".equals(reloaded.getTimbre())
                    || reloaded.getReverbPercent() != 35) {
                throw new IllegalStateException("StateRepository round-trip mismatch");
            }

            System.out.println("SELF_TEST_OK");
            return 0;
        } catch (Exception ex) {
            System.err.println("SELF_TEST_FAILED: " + ex.getMessage());
            return 1;
        } finally {
            if (tempDir != null) {
                try {
                    Files.deleteIfExists(tempDir.resolve("state.json"));
                    Files.deleteIfExists(tempDir);
                } catch (IOException ignored) {
                    // Best-effort cleanup of temp directory.
                }
            }
        }
    }
}
