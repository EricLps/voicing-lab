package com.ericlopes.voicinglab.audio;

/**
 * Core audio playback contract for Voicing Lab.
 */
public interface AudioEngine extends AutoCloseable {

    void start();

    void playNote(int midi, double durationSec);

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
