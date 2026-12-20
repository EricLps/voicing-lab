package com.ericlopes.voicinglab.theory;

import java.util.Objects;

/**
 * Single realized pitch inside a voiced chord.
 */
public record ChordTone(
        int midi,
        int pc,
        int offset,
        String label,
        ToneRole role,
        String name,
        String fullName,
        Hand hand
) {
    public ChordTone {
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(fullName, "fullName");
        Objects.requireNonNull(hand, "hand");
    }
}
