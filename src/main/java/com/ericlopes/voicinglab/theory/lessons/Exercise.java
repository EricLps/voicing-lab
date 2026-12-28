package com.ericlopes.voicinglab.theory.lessons;

import java.util.List;

/**
 * A question and the steps that answer it.
 *
 * @param prompt       what to play
 * @param subtitle     supporting sentence
 * @param tonicPc      tonic drawn for the question
 * @param steps        steps to play in order
 * @param singleNote   each step is one key; pressing another key replaces the previous one
 * @param sequence     the steps are worth showing as a row
 * @param onlyQuestion the current filters allow no other question
 */
public record Exercise(String prompt, String subtitle, int tonicPc, List<ExerciseStep> steps,
                       boolean singleNote, boolean sequence, boolean onlyQuestion) {

    public Exercise {
        steps = List.copyOf(steps);
    }

    Exercise withOnlyQuestion(boolean value) {
        return new Exercise(prompt, subtitle, tonicPc, steps, singleNote, sequence, value);
    }
}
