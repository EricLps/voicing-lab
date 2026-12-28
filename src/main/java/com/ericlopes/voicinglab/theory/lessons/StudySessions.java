package com.ericlopes.voicinglab.theory.lessons;

/**
 * The running lesson, exercise and trail sessions. They outlive the window, which is rebuilt on every appearance
 * change, so nobody loses an exam by trying another theme.
 */
public record StudySessions(LessonSession lessons, ExerciseSession exercises, TrailSession trails) {

    public StudySessions(TheoryProgress progress, ChordMastery mastery) {
        this(new LessonSession(LessonCatalog.get(), progress),
                new ExerciseSession(LessonCatalog.get(), progress, mastery),
                new TrailSession(mastery));
    }
}
