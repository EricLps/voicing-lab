package com.ericlopes.voicinglab.theory.lessons;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Endless supply of questions. Avoids the last {@value #RECENT_QUESTIONS} questions and the last
 * {@value #RECENT_TONICS} tonics, and falls back to the least recent one when the filters are too narrow.
 */
public final class ExercisePicker {

    /** Value of the tonic filter that draws a tonic for every question. */
    public static final int ANY_TONIC = -1;
    static final int RECENT_QUESTIONS = 12;
    static final int RECENT_TONICS = 4;

    private static final int CANDIDATES = 60;
    private static final int IMMEDIATE_REPEAT_COST = 100;
    private static final int RECENT_REPEAT_COST = 10;

    private final RandomGenerator random;
    private final ExerciseGenerator generator;
    private final Deque<Exercise> recent = new ArrayDeque<>();

    public ExercisePicker(RandomGenerator random) {
        this.random = Objects.requireNonNull(random, "random");
        this.generator = new ExerciseGenerator(random);
    }

    /** Draws the next question. {@code tonicPc} is 0 to 11 or {@link #ANY_TONIC}. */
    public Exercise next(ExerciseKind kind, int detail, int tonicPc) {
        List<String> prompts = recent.stream().map(Exercise::prompt).toList();
        Set<Integer> tonics = recentTonics();
        Set<String> seen = new HashSet<>();
        Exercise best = null;
        int bestCost = Integer.MAX_VALUE;
        for (int i = 0; i < CANDIDATES; i++) {
            int tonic = tonicPc == ANY_TONIC ? random.nextInt(12) : tonicPc;
            Exercise candidate = generator.generate(kind, detail, tonic);
            seen.add(candidate.prompt());
            int cost = tonicPc == ANY_TONIC && tonics.contains(tonic) ? 1 : 0;
            int last = prompts.lastIndexOf(candidate.prompt());
            if (last >= 0) {
                cost += last == prompts.size() - 1 ? IMMEDIATE_REPEAT_COST : RECENT_REPEAT_COST + last;
            }
            if (cost < bestCost) {
                bestCost = cost;
                best = candidate;
            }
        }
        Exercise chosen = Objects.requireNonNull(best).withOnlyQuestion(seen.size() == 1);
        recent.addLast(chosen);
        if (recent.size() > RECENT_QUESTIONS) {
            recent.removeFirst();
        }
        return chosen;
    }

    private Set<Integer> recentTonics() {
        Set<Integer> tonics = new HashSet<>();
        Iterator<Exercise> newestFirst = recent.descendingIterator();
        for (int i = 0; i < RECENT_TONICS && newestFirst.hasNext(); i++) {
            tonics.add(newestFirst.next().tonicPc());
        }
        return tonics;
    }
}
