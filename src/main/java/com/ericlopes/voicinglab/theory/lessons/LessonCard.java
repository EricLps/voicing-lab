package com.ericlopes.voicinglab.theory.lessons;

import java.util.List;

/** Raw lesson card. Texts may hold placeholders; see {@link LessonRenderer}. The challenge may be null. */
public record LessonCard(String title, String text, List<LessonExample> examples, String tip, Challenge challenge) {

    public LessonCard {
        examples = List.copyOf(examples);
    }

    /** True when any part of the card is written for C only, so the key selector does not apply. */
    public boolean isFixedToC() {
        return examples.stream().anyMatch(e -> e.degrees().startsWith("!"))
                || (challenge != null && challenge.degrees().startsWith("!"));
    }
}
