package com.ericlopes.voicinglab.audio;

import java.util.Locale;

/**
 * Available synthesized instrument timbres for the studio audio engine.
 */
public enum Timbre {
    PIANO("Piano"),
    RHODES("Rhodes"),
    FELT("Felt"),
    PAD("Pad");

    private final String label;

    Timbre(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * Parses a timbre name case-insensitively, falling back to {@link #PIANO}.
     */
    public static Timbre fromName(String name) {
        if (name == null || name.isBlank()) {
            return PIANO;
        }
        String normalized = name.trim().toUpperCase(Locale.ROOT);
        for (Timbre value : values()) {
            if (value.name().equals(normalized)) {
                return value;
            }
        }
        return PIANO;
    }
}
