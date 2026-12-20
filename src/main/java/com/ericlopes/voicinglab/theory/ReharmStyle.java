package com.ericlopes.voicinglab.theory;

/**
 * Stylistic target used by the reharmonization engine.
 */
public enum ReharmStyle {
    ORIG("Original"),
    NEOSOUL("Neo-Soul"),
    WORSHIP("Worship"),
    JAZZ("Jazz / Subs");

    private final String label;

    ReharmStyle(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
