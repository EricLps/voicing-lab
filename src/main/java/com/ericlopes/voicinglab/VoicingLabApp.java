package com.ericlopes.voicinglab;

import com.ericlopes.voicinglab.audio.StudioSynthEngine;
import com.ericlopes.voicinglab.audio.Timbre;
import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.persistence.StateRepository;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ChordTone;
import com.ericlopes.voicinglab.theory.Hand;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.MainFrame;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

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

        StudioTheme.apply();
        SwingUtilities.invokeLater(() -> {
            AppController controller = new AppController();
            Runtime.getRuntime().addShutdownHook(new Thread(controller::close, "voicing-lab-shutdown"));
            MainFrame frame = new MainFrame(controller);
            frame.setVisible(true);
        });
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
