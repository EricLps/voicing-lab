package com.ericlopes.voicinglab.audio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudioSynthEngineTest {

    private static final int BLOCK = StudioSynthEngine.BLOCK_FRAMES;

    @ParameterizedTest
    @EnumSource(Timbre.class)
    void timbreProducesFiniteBoundedStereoAndDecays(Timbre timbre) {
        try (StudioSynthEngine engine = new StudioSynthEngine()) {
            engine.setReverbPercent(0);
            engine.enqueueNoteImmediate(60, 0.25, 0.8f, timbre);

            float[] left = new float[BLOCK];
            float[] right = new float[BLOCK];

            double earlyPeak = 0.0;
            double earlyEnergy = 0.0;
            int earlySamples = 0;

            // Render first ~0.30s (attack + sustain).
            int earlyBlocks = 52;
            for (int b = 0; b < earlyBlocks; b++) {
                engine.renderBlock(left, right, BLOCK);
                assertFiniteBounded(left, right, BLOCK);
                for (int i = 0; i < BLOCK; i++) {
                    double l = Math.abs(left[i]);
                    double r = Math.abs(right[i]);
                    earlyPeak = Math.max(earlyPeak, Math.max(l, r));
                    earlyEnergy += l * l + r * r;
                    earlySamples += 2;
                }
            }

            // Advance ~2.2s so release tail fades well below sustain level.
            int skipBlocks = 380;
            for (int b = 0; b < skipBlocks; b++) {
                engine.renderBlock(left, right, BLOCK);
                assertFiniteBounded(left, right, BLOCK);
            }

            double lateEnergy = 0.0;
            int lateSamples = 0;
            int lateBlocks = 24;
            for (int b = 0; b < lateBlocks; b++) {
                engine.renderBlock(left, right, BLOCK);
                assertFiniteBounded(left, right, BLOCK);
                for (int i = 0; i < BLOCK; i++) {
                    lateEnergy += left[i] * left[i] + right[i] * right[i];
                    lateSamples += 2;
                }
            }

            double earlyRms = Math.sqrt(earlyEnergy / earlySamples);
            double lateRms = Math.sqrt(lateEnergy / lateSamples);

            assertTrue(earlyPeak > 0.02, timbre + " peak should be audible: " + earlyPeak);
            assertTrue(earlyRms > 0.005, timbre + " early RMS should be audible: " + earlyRms);
            assertTrue(lateRms < earlyRms * 0.2,
                    timbre + " should decay over time (earlyRms=" + earlyRms + ", lateRms=" + lateRms + ")");
        }
    }

    @Test
    void reverbScalesTailEnergy() {
        double dryTailRms = measureTailRms(0);
        double wetTailRms = measureTailRms(60);

        assertTrue(wetTailRms > dryTailRms + 0.0005,
                "Wet reverb tail RMS (" + wetTailRms + ") should exceed dry tail RMS (" + dryTailRms + ")");
    }

    @Test
    void reverbPercentClampsToZeroToSeventy() {
        try (StudioSynthEngine engine = new StudioSynthEngine()) {
            assertEquals(20, engine.getReverbPercent());
            engine.setReverbPercent(-15);
            assertEquals(0, engine.getReverbPercent());
            engine.setReverbPercent(140);
            assertEquals(70, engine.getReverbPercent());
            engine.setReverbPercent(42);
            assertEquals(42, engine.getReverbPercent());
        }
    }

    @Test
    void metronomeClickAndSuccessChimeRenderCleanly() {
        try (StudioSynthEngine engine = new StudioSynthEngine()) {
            engine.setReverbPercent(15);
            float[] left = new float[BLOCK];
            float[] right = new float[BLOCK];

            engine.playClick(true);
            double downbeatPeak = renderMaxPeak(engine, left, right, 16);
            assertTrue(downbeatPeak > 0.05, "Downbeat click should be audible");

            // Wait for downbeat to finish.
            renderMaxPeak(engine, left, right, 40);

            engine.playClick(false);
            double upbeatPeak = renderMaxPeak(engine, left, right, 16);
            assertTrue(upbeatPeak > 0.03, "Upbeat click should be audible");
            assertTrue(downbeatPeak > upbeatPeak, "Downbeat click should be stronger than upbeat");

            engine.playSuccessChime();
            double chimePeak = renderMaxPeak(engine, left, right, 80);
            assertTrue(chimePeak > 0.04, "Success chime should be audible");
        }
    }

    @Test
    void twoHundredNoteVoiceStealingBurstRemainsStable() {
        try (StudioSynthEngine engine = new StudioSynthEngine()) {
            engine.setReverbPercent(35);
            float[] left = new float[BLOCK];
            float[] right = new float[BLOCK];

            for (int i = 0; i < 200; i++) {
                int midi = 36 + (i % 48);
                Timbre t = Timbre.values()[i % Timbre.values().length];
                engine.enqueueNoteImmediate(midi, 1.5, 0.85f, t);
                if (i % 3 == 0) {
                    engine.renderBlock(left, right, BLOCK);
                    assertFiniteBounded(left, right, BLOCK);
                }
            }

            double maxPeak = renderMaxPeak(engine, left, right, 40);
            assertTrue(maxPeak > 0.05 && maxPeak <= 1.0, "Voice burst peak should stay in (0.05, 1.0]: " + maxPeak);
        }
    }

    @Test
    void arpeggiatedChordRendersCleanly() {
        try (StudioSynthEngine engine = new StudioSynthEngine()) {
            engine.setTimbre(Timbre.RHODES);
            engine.playChord(new int[]{48, 55, 59, 62, 64}, 0.6, true);
            float[] left = new float[BLOCK];
            float[] right = new float[BLOCK];
            double peak = renderMaxPeak(engine, left, right, 60);
            assertTrue(peak > 0.05, "Arpeggiated chord should produce audible output");
        }
    }

    @Test
    void repeatedCloseIsIdempotentAndSafe() {
        StudioSynthEngine engine = new StudioSynthEngine();
        assertDoesNotThrow(() -> {
            engine.close();
            engine.close();
            engine.playNote(60, 0.5);
            engine.playChord(new int[]{60, 64, 67}, 0.5, true);
            engine.playClick(true);
            engine.playSuccessChime();
            engine.close();
        });
    }

    private static double measureTailRms(int reverbPercent) {
        try (StudioSynthEngine engine = new StudioSynthEngine()) {
            engine.setReverbPercent(reverbPercent);
            engine.enqueueNoteImmediate(64, 0.06, 0.9f, Timbre.PIANO);

            float[] left = new float[BLOCK];
            float[] right = new float[BLOCK];

            // Let short note trigger and release completely (~0.35s).
            for (int b = 0; b < 60; b++) {
                engine.renderBlock(left, right, BLOCK);
                assertFiniteBounded(left, right, BLOCK);
            }

            double energy = 0.0;
            int samples = 0;
            for (int b = 0; b < 80; b++) {
                engine.renderBlock(left, right, BLOCK);
                assertFiniteBounded(left, right, BLOCK);
                for (int i = 0; i < BLOCK; i++) {
                    energy += left[i] * left[i] + right[i] * right[i];
                    samples += 2;
                }
            }
            return Math.sqrt(energy / samples);
        }
    }

    private static double renderMaxPeak(StudioSynthEngine engine, float[] left, float[] right, int blocks) {
        double peak = 0.0;
        for (int b = 0; b < blocks; b++) {
            engine.renderBlock(left, right, BLOCK);
            assertFiniteBounded(left, right, BLOCK);
            for (int i = 0; i < BLOCK; i++) {
                peak = Math.max(peak, Math.max(Math.abs(left[i]), Math.abs(right[i])));
            }
        }
        return peak;
    }

    private static void assertFiniteBounded(float[] left, float[] right, int frames) {
        for (int i = 0; i < frames; i++) {
            float l = left[i];
            float r = right[i];
            assertTrue(Float.isFinite(l), "Left sample not finite at index " + i + ": " + l);
            assertTrue(Float.isFinite(r), "Right sample not finite at index " + i + ": " + r);
            assertTrue(l >= -1.0f && l <= 1.0f, "Left sample out of bounds: " + l);
            assertTrue(r >= -1.0f && r <= 1.0f, "Right sample out of bounds: " + r);
        }
    }
}
