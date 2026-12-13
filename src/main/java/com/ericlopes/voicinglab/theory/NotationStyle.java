package com.ericlopes.voicinglab.theory;

/**
 * Chord symbol notation convention. Brazilian notation is the default.
 */
public enum NotationStyle {
    BR("BR"),
    US("US"),
    JAZZ("Jazz");

    private final String label;

    NotationStyle(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
