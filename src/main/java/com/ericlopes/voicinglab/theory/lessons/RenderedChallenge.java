package com.ericlopes.voicinglab.theory.lessons;

import java.util.List;

/** Challenge resolved for one key. When {@code bassRequired}, the first tone must be the lowest one played. */
public record RenderedChallenge(String prompt, List<LessonTone> tones, boolean bassRequired) {

    public RenderedChallenge {
        tones = List.copyOf(tones);
    }
}
