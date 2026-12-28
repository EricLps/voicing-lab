package com.ericlopes.voicinglab.theory.lessons;

import java.util.ArrayList;
import java.util.List;

/** Example resolved for one key: final texts and one tone list per chord. */
public record RenderedExample(String label, String caption, List<List<LessonTone>> chords, PlaybackStyle style) {

    /** Time between chords of a sequence. */
    public static final int CHORD_GAP_MS = 950;
    private static final int SCALE_GAP_MS = 300;
    private static final int STRUM_GAP_MS = 20;

    public RenderedExample {
        chords = chords.stream().map(List::copyOf).toList();
    }

    /** Notes with timing, ordered by start. */
    public List<ScheduledNote> schedule() {
        int gap = style == PlaybackStyle.SCALE ? SCALE_GAP_MS : STRUM_GAP_MS;
        int duration = switch (style) {
            case SCALE -> 900;
            case CHORD -> 2200;
            case SEQUENCE -> 1200;
        };
        List<ScheduledNote> notes = new ArrayList<>();
        for (int c = 0; c < chords.size(); c++) {
            List<LessonTone> chord = chords.get(c);
            for (int n = 0; n < chord.size(); n++) {
                notes.add(new ScheduledNote(chord.get(n).midi(), c * CHORD_GAP_MS + n * gap, duration, c));
            }
        }
        return List.copyOf(notes);
    }
}
