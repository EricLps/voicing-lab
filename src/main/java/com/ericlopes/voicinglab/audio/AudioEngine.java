package com.ericlopes.voicinglab.audio;

/**
 * Core audio playback contract for Voicing Lab.
 */
public interface AudioEngine extends AutoCloseable {

    void start();

    void playNote(int midi, double durationSec);

    /**
     * Plays a note at a given loudness, from 0 (barely) to 1 (as hard as the engine allows).
     * Engines that cannot vary it play the note as usual.
     */
    default void playNote(int midi, double durationSec, float velocity) {
        playNote(midi, durationSec);
    }

    void playChord(int[] midis, double durationSec, boolean arpeggio);

    void playClick(boolean downbeat);

    void playSuccessChime();

    void setTimbre(Timbre timbre);

    Timbre getTimbre();

    void setReverbPercent(int percent);

    int getReverbPercent();

    boolean isHardwareAvailable();

    @Override
    void close();
}
