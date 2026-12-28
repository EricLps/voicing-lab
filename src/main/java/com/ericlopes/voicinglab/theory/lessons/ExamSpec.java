package com.ericlopes.voicinglab.theory.lessons;

import java.util.List;

/** Exam of a lesson: unaided answers needed and the pool of question types. */
public record ExamSpec(int goal, List<Topic> topics) {

    public ExamSpec {
        topics = List.copyOf(topics);
    }

    /** Question type with its detail index; 0 means any detail. */
    public record Topic(ExerciseKind kind, int detail) {
    }
}
