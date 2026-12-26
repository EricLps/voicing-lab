package com.ericlopes.voicinglab;

import com.ericlopes.voicinglab.audio.AudioEngine;
import com.ericlopes.voicinglab.audio.SoundFontLoader;
import com.ericlopes.voicinglab.audio.StudioSynthEngine;
import com.ericlopes.voicinglab.audio.Timbre;
import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.persistence.StateRepository;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordDetector;
import com.ericlopes.voicinglab.theory.NotationStyle;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioTheme;
import com.ericlopes.voicinglab.ui.ThemePreset;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.JButton;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.util.concurrent.atomic.AtomicInteger;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityAndLifecycleTest {

    private static final int BLOCK = StudioSynthEngine.BLOCK_FRAMES;

    @TempDir
    Path tempDir;

    @Test
    void soundFontRejectsUncPathAndOversizedPath() {
        try (SoundFontLoader loader = new SoundFontLoader()) {
            assertThrows(IllegalArgumentException.class, () -> loader.load("\\\\server\\share\\a.sf2"));
            assertThrows(IllegalArgumentException.class, () -> loader.load("//server/share/a.sf2"));
            assertThrows(IllegalArgumentException.class, () -> loader.load("   \\\\server\\share\\a.sf2"));
            assertThrows(IllegalArgumentException.class, () -> loader.load("   //server/share/a.sf2"));
            String oversized = "C:/fonts/" + "a".repeat(2000) + ".sf2";
            assertThrows(IllegalArgumentException.class, () -> loader.load(oversized));
            assertThrows(IllegalArgumentException.class, () -> SoundFontLoader.validatePath("\\\\server\\share\\a.sf2"));
            assertThrows(IllegalArgumentException.class, () -> SoundFontLoader.validatePath("//server/share/a.sf2"));
            assertThrows(IllegalArgumentException.class, () -> SoundFontLoader.validatePath(oversized));
            assertEquals(256L * 1024L * 1024L, SoundFontLoader.MAX_FILE_BYTES);
        }
    }

    @Test
    void appStateSanitizesUncPath() {
        AppState state = new AppState();
        state.setSoundFontPath("\\\\server\\share\\piano.sf2");
        state.sanitize();
        assertEquals("", state.getSoundFontPath());

        state.setSoundFontPath("//server/share/piano.sf2");
        state.sanitize();
        assertEquals("", state.getSoundFontPath());

        state.setSoundFontPath("  \\\\server\\share\\piano.sf2  ");
        state.sanitize();
        assertEquals("", state.getSoundFontPath());

        state.setSoundFontPath("  //server/share/piano.sf2  ");
        state.sanitize();
        assertEquals("", state.getSoundFontPath());

        state.setSoundFontPath("C:/fonts/piano.sf2");
        state.sanitize();
        assertEquals("C:/fonts/piano.sf2", state.getSoundFontPath());
    }

    @Test
    void synthRenderBlockAllocatesZeroBytes() {
        java.lang.management.ThreadMXBean rawBean = ManagementFactory.getThreadMXBean();
        Assumptions.assumeTrue(rawBean instanceof com.sun.management.ThreadMXBean,
                "JVM does not expose com.sun.management.ThreadMXBean");
        com.sun.management.ThreadMXBean bean = (com.sun.management.ThreadMXBean) rawBean;
        Assumptions.assumeTrue(bean.isThreadAllocatedMemorySupported(),
                "Thread allocated memory tracking is not supported on this JVM");
        if (!bean.isThreadAllocatedMemoryEnabled()) {
            bean.setThreadAllocatedMemoryEnabled(true);
        }

        try (StudioSynthEngine engine = new StudioSynthEngine()) {
            engine.setReverbPercent(30);
            float[] left = new float[BLOCK];
            float[] right = new float[BLOCK];

            // Warm up all timbres and reverb paths so JIT compilation finishes before measurement.
            for (Timbre t : Timbre.values()) {
                engine.enqueueNoteImmediate(60, 0.8, 0.7f, t);
            }
            for (int b = 0; b < 64; b++) {
                engine.renderBlock(left, right, BLOCK);
            }

            engine.enqueueNoteImmediate(64, 2.0, 0.75f, Timbre.PIANO);
            engine.enqueueNoteImmediate(67, 2.0, 0.70f, Timbre.RHODES);
            engine.enqueueNoteImmediate(71, 2.0, 0.65f, Timbre.FELT);
            engine.enqueueNoteImmediate(74, 2.0, 0.60f, Timbre.PAD);

            long tid = Thread.currentThread().threadId();
            long before = bean.getThreadAllocatedBytes(tid);
            for (int b = 0; b < 256; b++) {
                engine.renderBlock(left, right, BLOCK);
            }
            long after = bean.getThreadAllocatedBytes(tid);

            assertEquals(0L, after - before, "renderBlock must allocate zero heap bytes");
        }
    }

    @Test
    void synthSkipsReverbWhenIdleAndStaysFinite() {
        try (StudioSynthEngine engine = new StudioSynthEngine()) {
            engine.setReverbPercent(65);
            float[] left = new float[BLOCK];
            float[] right = new float[BLOCK];

            // Pre-fill buffers with sentinel values to ensure idle bypass still zeros them cleanly.
            for (int i = 0; i < BLOCK; i++) {
                left[i] = 0.5f;
                right[i] = -0.5f;
            }
            engine.renderBlock(left, right, BLOCK);
            for (int i = 0; i < BLOCK; i++) {
                assertEquals(0.0f, left[i]);
                assertEquals(0.0f, right[i]);
            }

            // Trigger a short note, let it finish and run well past the 2-second idle threshold.
            engine.enqueueNoteImmediate(60, 0.05, 0.85f, Timbre.PIANO);
            int totalBlocks = ((StudioSynthEngine.SAMPLE_RATE * 8) / BLOCK) + 16;
            double initialPeak = 0.0;
            for (int b = 0; b < totalBlocks; b++) {
                engine.renderBlock(left, right, BLOCK);
                for (int i = 0; i < BLOCK; i++) {
                    assertTrue(Float.isFinite(left[i]) && Math.abs(left[i]) <= 1.0f);
                    assertTrue(Float.isFinite(right[i]) && Math.abs(right[i]) <= 1.0f);
                    if (b < 20) {
                        initialPeak = Math.max(initialPeak, Math.max(Math.abs(left[i]), Math.abs(right[i])));
                    }
                }
            }
            assertTrue(initialPeak > 0.05, "Note should produce audible output before going idle");

            // After full idle decay, buffers remain strictly zero and finite.
            for (int i = 0; i < BLOCK; i++) {
                assertEquals(0.0f, left[i]);
                assertEquals(0.0f, right[i]);
            }
        }
    }

    @Test
    void stateRepositoryReadsNearLimitLinearly() throws IOException {
        Path file = tempDir.resolve("near-limit.json");
        int targetPadding = 900 * 1024;
        StringBuilder sb = new StringBuilder(targetPadding + 128);
        sb.append("{\"keyPc\":5,\"reverbPercent\":44,\"preferredStyle\":\"");
        sb.append("B".repeat(targetPadding));
        sb.append("\"}");
        byte[] payload = sb.toString().getBytes(StandardCharsets.UTF_8);
        assertTrue(payload.length < StateRepository.MAX_STATE_BYTES);
        assertTrue(payload.length > 850 * 1024);
        Files.write(file, payload);

        StateRepository repo = new StateRepository(file);
        long startNanos = System.nanoTime();
        AppState loaded = repo.load();
        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;

        assertEquals(5, loaded.getKeyPc());
        assertEquals(44, loaded.getReverbPercent());
        assertEquals(48, loaded.getPreferredStyle().length());
        assertTrue(elapsedMs < 2_000L, "Near-limit state load should complete linearly and quickly, took " + elapsedMs + " ms");
    }

    @Test
    void chordDetectorSymbolOnlyMatchesFullDetection() {
        List<List<Integer>> samples = List.of(
                List.of(60, 64, 67, 71),
                List.of(48, 55, 59, 62, 64),
                List.of(50, 57, 60, 64, 65),
                List.of(55, 59, 65, 69, 76),
                List.of(52, 55, 59, 60, 64)
        );
        for (List<Integer> notes : samples) {
            for (NotationStyle style : NotationStyle.values()) {
                for (AccidentalMode acc : AccidentalMode.values()) {
                    Optional<ChordDetector.DetectedChord> full = ChordDetector.detect(notes, acc, style);
                    Optional<String> symbolOnly = ChordDetector.detectSymbolOnly(notes, acc, style);
                    assertEquals(full.map(ChordDetector.DetectedChord::symbol), symbolOnly);
                }
            }
        }
        assertFalse(ChordDetector.detectSymbolOnly(List.of(60), AccidentalMode.FLAT, NotationStyle.BR).isPresent());
        assertFalse(ChordDetector.detectSymbolOnly(null, AccidentalMode.FLAT, NotationStyle.BR).isPresent());
    }

    @Test
    void synthRepeatedStartCloseIsIdempotent() {
        StudioSynthEngine engine = new StudioSynthEngine();
        assertDoesNotThrow(() -> {
            engine.start();
            engine.start();
            engine.playNote(60, 0.1);
            engine.close();
            engine.close();
            engine.start();
            assertFalse(engine.isHardwareAvailable());
        });
    }

    @Test
    void surfaceTintAndToggleBackgroundAreAlwaysOpaque() {
        float[] ratios = {-0.5f, 0.0f, 0.2f, 1.0f, 2.0f};
        for (float ratio : ratios) {
            Color c = StudioTheme.surfaceTint(StudioTheme.CARD, StudioTheme.PRIMARY, ratio);
            assertEquals(255, c.getAlpha(), "surfaceTint must be opaque for ratio=" + ratio);
            Color fallback = StudioTheme.surfaceTint(null, null, ratio);
            assertEquals(255, fallback.getAlpha(), "surfaceTint fallback must be opaque for ratio=" + ratio);
        }

        JButton textBtn = StudioComponents.studioButton("Ativo", null);
        StudioComponents.setToggleOn(textBtn, true);
        assertEquals(255, textBtn.getBackground().getAlpha());

        JButton iconBtn = StudioComponents.iconButton(null, "Tooltip");
        StudioComponents.setToggleOn(iconBtn, true);
        assertEquals(255, iconBtn.getBackground().getAlpha());
    }

    @Test
    void allThemePresetsAreOpaqueAndMeetContrastRequirements() {
        for (ThemePreset preset : ThemePreset.values()) {
            List<Color> solidColors = List.of(
                    preset.bg(), preset.sidebar(), preset.content(), preset.card(), preset.accent(),
                    preset.border(), preset.borderStrong(), preset.fg(), preset.muted(),
                    preset.primary(), preset.primaryHover(), preset.primaryFg(),
                    preset.success(), preset.warning(), preset.error(), preset.chart3(),
                    preset.keyWhite(), preset.keyWhiteBorder(), preset.keyBlack(), preset.keyBlackBorder()
            );
            for (Color c : solidColors) {
                assertEquals(255, c.getAlpha(), "Theme " + preset.name() + " contains non-opaque surface/accent color");
            }
            double cardContrast = contrastRatio(preset.fg(), preset.card());
            double bgContrast = contrastRatio(preset.fg(), preset.bg());
            assertTrue(cardContrast >= 7.0, "Theme " + preset.name() + " fg/card contrast too low: " + cardContrast);
            assertTrue(bgContrast >= 7.0, "Theme " + preset.name() + " fg/bg contrast too low: " + bgContrast);
        }
    }

    @Test
    void themeApplyAndChordHtmlFollowActivePreset() {
        try {
            StudioTheme.apply(ThemePreset.PAPER);
            assertTrue(StudioTheme.isLight());
            assertEquals(ThemePreset.PAPER, StudioTheme.currentTheme());
            String lightHtml = StudioComponents.formatChordHtml("C7M(9)", 24);
            assertTrue(lightHtml.contains(StudioTheme.hex(ThemePreset.PAPER.fg())),
                    "Expected light theme fg hex in chord HTML: " + lightHtml);

            StudioTheme.apply(ThemePreset.OBSIDIAN);
            assertFalse(StudioTheme.isLight());
            assertEquals(ThemePreset.OBSIDIAN, StudioTheme.currentTheme());
            String darkHtml = StudioComponents.formatChordHtml("C7M(9)", 24);
            assertTrue(darkHtml.contains(StudioTheme.hex(ThemePreset.OBSIDIAN.fg())),
                    "Expected dark theme fg hex in chord HTML: " + darkHtml);
        } finally {
            StudioTheme.apply(ThemePreset.OBSIDIAN);
        }
    }

    @Test
    void themePresetPersistsAndSanitizesSafely() throws Exception {
        AppState state = new AppState();
        state.setThemePreset("  paper ");
        state.sanitize();
        assertEquals("PAPER", state.getThemePreset());

        state.setThemePreset("<script>alert(1)</script>");
        state.sanitize();
        assertEquals("OBSIDIAN", state.getThemePreset());

        Path stateFile = tempDir.resolve("theme-state.json");
        StateRepository repo = new StateRepository(stateFile);
        state.setThemePreset("NORD");
        repo.save(state);
        assertEquals("NORD", repo.load().getThemePreset());

        Path controllerFile = tempDir.resolve("controller-theme.json");
        StateRepository controllerRepo = new StateRepository(controllerFile);
        AudioEngine dummyAudio = new AudioEngine() {
            private Timbre timbre = Timbre.PIANO;
            private int reverb = 20;

            @Override
            public void start() {
            }

            @Override
            public void setTimbre(Timbre timbre) {
                this.timbre = timbre;
            }

            @Override
            public Timbre getTimbre() {
                return timbre;
            }

            @Override
            public void setReverbPercent(int percent) {
                this.reverb = percent;
            }

            @Override
            public int getReverbPercent() {
                return reverb;
            }

            @Override
            public void playNote(int midi, double durationSeconds) {
            }

            @Override
            public void playChord(int[] midiNotes, double durationSeconds, boolean arpeggio) {
            }

            @Override
            public void playSuccessChime() {
            }

            @Override
            public void playClick(boolean accent) {
            }

            @Override
            public boolean isHardwareAvailable() {
                return false;
            }

            @Override
            public void close() {
            }
        };

        AtomicInteger applyCalls = new AtomicInteger();
        try (AppController controller = new AppController(controllerRepo, dummyAudio)) {
            controller.setThemeApplier(preset -> applyCalls.incrementAndGet());
            controller.setThemePreset(ThemePreset.MIDNIGHT);
            controller.setThemePreset(ThemePreset.MIDNIGHT);
            SwingUtilities.invokeAndWait(() -> {
                // Drain EDT so queued themeApplier invocation finishes before assertion.
            });
            assertEquals(ThemePreset.MIDNIGHT, controller.getThemePreset());
            assertEquals(1, applyCalls.get());
        }
        assertEquals("MIDNIGHT", controllerRepo.load().getThemePreset());
    }

    private static double contrastRatio(Color a, Color b) {
        double l1 = relativeLuminance(a);
        double l2 = relativeLuminance(b);
        double lighter = Math.max(l1, l2);
        double darker = Math.min(l1, l2);
        return (lighter + 0.05) / (darker + 0.05);
    }

    private static double relativeLuminance(Color c) {
        double r = linearizeChannel(c.getRed() / 255.0);
        double g = linearizeChannel(c.getGreen() / 255.0);
        double b = linearizeChannel(c.getBlue() / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linearizeChannel(double v) {
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }
}
