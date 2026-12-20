package com.ericlopes.voicinglab.theory;

/**
 * Functional harmony category for a chord within a key.
 */
public enum HarmonicFunction {
    TONIC("Tônica"),
    SUBDOMINANT("Subdominante"),
    DOMINANT("Dominante"),
    PASSING("Passagem");

    private final String label;

    HarmonicFunction(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
