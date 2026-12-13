package com.ericlopes.voicinglab.theory;

/**
 * Piano voicing layout strategy.
 */
public enum VoicingStyle {
    ABERTO("Aberto"),
    FECHADO("Fechado"),
    DROP2("Drop-2"),
    ROOTLESS("Rootless"),
    INVERSAO("Inversão");

    private final String label;

    VoicingStyle(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
