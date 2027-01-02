package com.ericlopes.voicinglab.audio;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The synthesizer must sound the same whatever the output device asks for: same pitch, same
 * loudness and the same length of notes, only rendered at another number of frames per second.
 */
class StudioSynthEngineRateTest {

    private static final int BLOCK = 256;

    @Test
    void defaultEngineKeepsTheLoudnessItAlwaysHad() {
        // Measured on the engine before the sample rate became a setting (44.1 kHz, 256 frames).
        assertEquals(0.10691, chordRms(new StudioSynthEngine(), 0), 0.0004);
        assertEquals(0.08119, noteRms(new StudioSynthEngine(), 20), 0.0004);
    }

    @Test
    void pitchIsRightAtEveryRate() {
        for (int rate : new int[]{44_100, 48_000, 96_000}) {
            assertEquals(440.0, pitchHz(rate, 69), 1.5, "A4 at " + rate);
            assertEquals(130.81, pitchHz(rate, 48), 0.6, "C3 at " + rate);
        }
    }

    @Test
    void loudnessAndLengthDoNotDependOnTheRate() {
        double base = chordRms(new StudioSynthEngine(44_100, BLOCK, 8), 20);
        for (int rate : new int[]{48_000, 96_000}) {
            double other = chordRms(new StudioSynthEngine(rate, BLOCK, 8), 20);
            assertEquals(base, other, base * 0.03, "chord at " + rate);
        }
    }

    @Test
    void aSoftKeyIsQuieterThanAHardOne() {
        double soft = velocityRms(0.25f);
        double hard = velocityRms(0.95f);
        assertTrue(soft < hard * 0.7, "soft " + soft + " vs hard " + hard);
        assertTrue(soft > 0.0);
    }

    @Test
    void midiVelocityMapsToALoudnessThatRisesWithTheKey() {
        assertEquals(StudioSynthEngine.DEFAULT_NOTE_VELOCITY, StudioSynthEngine.gainForMidiVelocity(94), 0.001);
        float previous = 0.0f;
        for (int velocity = 1; velocity <= 127; velocity++) {
            float gain = StudioSynthEngine.gainForMidiVelocity(velocity);
            assertTrue(gain >= previous, "velocity " + velocity);
            assertTrue(gain > 0.0f && gain <= 1.0f, "velocity " + velocity);
            previous = gain;
        }
        assertEquals(StudioSynthEngine.gainForMidiVelocity(1), StudioSynthEngine.gainForMidiVelocity(-5), 0.0);
        assertEquals(StudioSynthEngine.gainForMidiVelocity(127), StudioSynthEngine.gainForMidiVelocity(300), 0.0);
    }

    @Test
    void latencyEstimateFollowsTheBufferBeforeAnythingPlays() {
        assertEquals(46.4, new StudioSynthEngine().estimatedLatencyMillis(), 0.1);
        assertEquals(5.33, new StudioSynthEngine(48_000, 128, 2).estimatedLatencyMillis(), 0.05);
    }

    @Test
    void refusesSettingsTheSynthCannotRun() {
        assertThrows(IllegalArgumentException.class, () -> new StudioSynthEngine(8_000, BLOCK, 8));
        assertThrows(IllegalArgumentException.class, () -> new StudioSynthEngine(48_000, 16, 8));
        assertThrows(IllegalArgumentException.class, () -> new StudioSynthEngine(48_000, BLOCK, 1));
    }

    private static double chordRms(StudioSynthEngine engine, int reverbPercent) {
        engine.setReverbPercent(reverbPercent);
        engine.playChord(new int[]{60, 64, 67}, 0.6, true);
        return rms(engine, 1.0);
    }

    private static double noteRms(StudioSynthEngine engine, int reverbPercent) {
        engine.setReverbPercent(reverbPercent);
        engine.enqueueNoteImmediate(60, 0.5, 0.7f, Timbre.PIANO);
        return rms(engine, 1.0);
    }

    private static double velocityRms(float velocity) {
        StudioSynthEngine engine = new StudioSynthEngine();
        engine.setReverbPercent(0);
        engine.playNote(60, 0.5, velocity);
        return rms(engine, 1.0);
    }

    private static double rms(StudioSynthEngine engine, double seconds) {
        float[] left = new float[BLOCK];
        float[] right = new float[BLOCK];
        int blocks = (int) (engine.getSampleRate() * seconds / BLOCK);
        double sum = 0.0;
        long count = 0;
        for (int b = 0; b < blocks; b++) {
            engine.renderBlock(left, right, BLOCK);
            for (int i = 0; i < BLOCK; i++) {
                sum += left[i] * left[i] + right[i] * right[i];
                count += 2;
            }
        }
        return Math.sqrt(sum / count);
    }

    /** Frequency of a long felt note, from the time between its first and last upward zero crossing. */
    private static double pitchHz(int rate, int midi) {
        StudioSynthEngine engine = new StudioSynthEngine(rate, BLOCK, 8);
        engine.setReverbPercent(0);
        engine.enqueueNoteImmediate(midi, 2.0, 0.8f, Timbre.FELT);
        float[] left = new float[BLOCK];
        float[] right = new float[BLOCK];
        float[] all = new float[rate + BLOCK];
        int pos = 0;
        while (pos < rate) {
            engine.renderBlock(left, right, BLOCK);
            System.arraycopy(left, 0, all, pos, BLOCK);
            pos += BLOCK;
        }
        int crossings = 0;
        double first = -1.0;
        double last = -1.0;
        for (int i = rate / 5 + 1; i < pos; i++) {
            if (all[i - 1] <= 0.0f && all[i] > 0.0f) {
                double t = (i - 1) + (-all[i - 1]) / (double) (all[i] - all[i - 1]);
                if (first < 0.0) {
                    first = t;
                }
                last = t;
                crossings++;
            }
        }
        return (crossings - 1) * rate / (last - first);
    }
}
