package com.ericlopes.voicinglab.persistence;

import java.util.Objects;

/**
 * Serialized progress of one trail chord: recalls from memory, passes in a progression and exercises.
 */
public class SavedMastery {

    public static final int MAX_MEMORY = 3;
    public static final int MAX_PROGRESSION = 2;
    public static final int MAX_EXERCISES = 1;

    private int memory;
    private int progression;
    private int exercises;

    public SavedMastery() {
        this(0, 0, 0);
    }

    public SavedMastery(int memory, int progression, int exercises) {
        this.memory = memory;
        this.progression = progression;
        this.exercises = exercises;
    }

    public int getMemory() {
        return memory;
    }

    public int getProgression() {
        return progression;
    }

    public int getExercises() {
        return exercises;
    }

    public SavedMastery copy() {
        return new SavedMastery(memory, progression, exercises);
    }

    public void sanitize() {
        memory = AppState.clamp(memory, 0, MAX_MEMORY);
        progression = AppState.clamp(progression, 0, MAX_PROGRESSION);
        exercises = AppState.clamp(exercises, 0, MAX_EXERCISES);
    }

    boolean isEmpty() {
        return memory == 0 && progression == 0 && exercises == 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SavedMastery that)) {
            return false;
        }
        return memory == that.memory && progression == that.progression && exercises == that.exercises;
    }

    @Override
    public int hashCode() {
        return Objects.hash(memory, progression, exercises);
    }

    @Override
    public String toString() {
        return "SavedMastery{memory=" + memory + ", progression=" + progression + ", exercises=" + exercises + '}';
    }
}
