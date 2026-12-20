package com.ericlopes.voicinglab.theory;

/**
 * Structural role of a pitch inside a voicing.
 */
public enum ToneRole {
    ROOT("Tônica"),
    GUIDE("Guia (3ª/7ª)"),
    FIFTH("Quinta"),
    EXTENSION("Cor / Ext.");

    private final String label;

    ToneRole(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
