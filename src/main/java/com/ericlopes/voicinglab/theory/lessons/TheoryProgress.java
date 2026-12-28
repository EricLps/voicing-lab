package com.ericlopes.voicinglab.theory.lessons;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/** What the user finished in the theory module. Not thread-safe: use it from one thread. */
public final class TheoryProgress {

    private final Set<String> completedLessons;
    private final Set<String> solvedChallenges;
    private final Runnable onChange;
    private boolean freeMode;

    public TheoryProgress() {
        this(Set.of(), Set.of(), false, () -> { });
    }

    /** Restores saved progress. {@code onChange} runs after every change worth saving. */
    public TheoryProgress(Collection<String> completedLessons, Collection<String> solvedChallenges,
                          boolean freeMode, Runnable onChange) {
        this.completedLessons = new LinkedHashSet<>(completedLessons);
        this.solvedChallenges = new LinkedHashSet<>(solvedChallenges);
        this.freeMode = freeMode;
        this.onChange = Objects.requireNonNull(onChange, "onChange");
    }

    /** Ids of the lessons whose exam was passed. */
    public Set<String> completedLessons() {
        return Collections.unmodifiableSet(completedLessons);
    }

    /** Keys from {@link Lesson#challengeKey(int)}. */
    public Set<String> solvedChallenges() {
        return Collections.unmodifiableSet(solvedChallenges);
    }

    /** True when every lesson is open regardless of the exams. */
    public boolean isFreeMode() {
        return freeMode;
    }

    public void setFreeMode(boolean freeMode) {
        if (this.freeMode != freeMode) {
            this.freeMode = freeMode;
            onChange.run();
        }
    }

    public boolean isCompleted(Lesson lesson) {
        return completedLessons.contains(lesson.id());
    }

    public boolean isUnlocked(LessonCatalog catalog, int index) {
        return index == 0 || freeMode || isCompleted(catalog.lesson(index))
                || isCompleted(catalog.lesson(index - 1));
    }

    public void completeLesson(Lesson lesson) {
        if (completedLessons.add(lesson.id())) {
            onChange.run();
        }
    }

    public boolean isChallengeSolved(Lesson lesson, int cardIndex) {
        return solvedChallenges.contains(lesson.challengeKey(cardIndex));
    }

    public void solveChallenge(Lesson lesson, int cardIndex) {
        if (solvedChallenges.add(lesson.challengeKey(cardIndex))) {
            onChange.run();
        }
    }
}
