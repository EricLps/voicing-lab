package com.ericlopes.voicinglab.theory.lessons;

import java.util.List;

/** Named group of consecutive lessons. */
public record LessonLevel(String name, List<Lesson> lessons) {

    public LessonLevel {
        lessons = List.copyOf(lessons);
    }
}
