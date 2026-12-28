package com.ericlopes.voicinglab.theory.lessons;

import java.util.List;

/** Card ready to show in one key. {@code challenge} is null when the card has none. */
public record RenderedCard(String title, String text, String tip, int keyPc, boolean keyFixed,
                           List<RenderedExample> examples, RenderedChallenge challenge) {

    public RenderedCard {
        examples = List.copyOf(examples);
    }

    public boolean hasChallenge() {
        return challenge != null;
    }
}
