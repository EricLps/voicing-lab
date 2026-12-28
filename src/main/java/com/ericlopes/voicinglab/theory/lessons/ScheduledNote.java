package com.ericlopes.voicinglab.theory.lessons;

/** Note of an example with its timing and the chord it belongs to, for playback and for highlighting. */
public record ScheduledNote(int midi, int startMs, int durationMs, int chordIndex) {
}
