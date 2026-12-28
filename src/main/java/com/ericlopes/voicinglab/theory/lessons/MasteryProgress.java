package com.ericlopes.voicinglab.theory.lessons;

/** Progress of one trail chord. Values are clamped to the amounts required to master it. */
public record MasteryProgress(int memory, int progression, int exercises) {

    public static final int MEMORY_GOAL = 3;
    public static final int PROGRESSION_GOAL = 2;
    public static final int EXERCISES_GOAL = 1;
    public static final int TOTAL = MEMORY_GOAL + PROGRESSION_GOAL + EXERCISES_GOAL;
    public static final MasteryProgress NONE = new MasteryProgress(0, 0, 0);

    public MasteryProgress {
        memory = Math.clamp(memory, 0, MEMORY_GOAL);
        progression = Math.clamp(progression, 0, PROGRESSION_GOAL);
        exercises = Math.clamp(exercises, 0, EXERCISES_GOAL);
    }

    public int points() {
        return memory + progression + exercises;
    }

    public boolean mastered() {
        return points() == TOTAL;
    }
}
