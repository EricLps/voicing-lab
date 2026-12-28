package com.ericlopes.voicinglab.theory.lessons;

import java.util.List;

/** A theory lesson: cards to read and play, then an exam that unlocks the next lesson. */
public record Lesson(String id, int index, String level, String title, String subtitle,
                     ExamSpec exam, List<LessonCard> cards) {

    public Lesson {
        cards = List.copyOf(cards);
    }

    /** One-based position shown to the user. */
    public int number() {
        return index + 1;
    }

    /** Stable key of a card's challenge, used to persist solved challenges. */
    public String challengeKey(int cardIndex) {
        return id + "-" + cardIndex;
    }
}
