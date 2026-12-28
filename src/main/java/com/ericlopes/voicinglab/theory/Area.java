package com.ericlopes.voicinglab.theory;

import java.util.ArrayList;
import java.util.List;

/**
 * The six places of the app. Each one groups the {@link ModeId} screens that belong together,
 * in the order in which they appear in the page bar.
 */
public enum Area {
    HOJE("Hoje"),
    TEORIA("Teoria"),
    VOICINGS("Voicings"),
    PRATICAR("Praticar"),
    COMPOR("Compor"),
    LIVRE("Livre");

    private final String label;

    Area(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Sibling screens of this area; never empty. */
    public List<ModeId> modes() {
        List<ModeId> out = new ArrayList<>();
        for (ModeId mode : ModeId.values()) {
            if (mode.area() == this) {
                out.add(mode);
            }
        }
        return List.copyOf(out);
    }

    /** Screen opened when the area has not been visited yet. */
    public ModeId firstMode() {
        return modes().get(0);
    }
}
