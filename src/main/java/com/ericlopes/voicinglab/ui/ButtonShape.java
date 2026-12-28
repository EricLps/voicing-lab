package com.ericlopes.voicinglab.ui;

import java.util.Locale;

/**
 * Corner style shared by every control and card. Values are Java2D arc diameters (twice the radius).
 */
public enum ButtonShape {
    SUAVE("Suave", "SOFT", 18, 26),
    PILULA("Pílula", "PILL", 48, 44),
    RETA("Reta", "STRAIGHT", 4, 6);

    private final String label;
    private final String id;
    private final int controlArc;
    private final int cardArc;

    ButtonShape(String label, String id, int controlArc, int cardArc) {
        this.label = label;
        this.id = id;
        this.controlArc = controlArc;
        this.cardArc = cardArc;
    }

    public String label() {
        return label;
    }

    /** Identifier kept in the saved preferences. */
    public String id() {
        return id;
    }

    public static ButtonShape fromId(String id) {
        for (ButtonShape shape : values()) {
            if (shape.id.equals(id)) {
                return shape;
            }
        }
        return SUAVE;
    }

    public int controlArc() {
        return controlArc;
    }

    public int cardArc() {
        return cardArc;
    }

    public static ButtonShape fromName(String raw) {
        if (raw != null) {
            for (ButtonShape shape : values()) {
                if (shape.name().equals(raw.trim().toUpperCase(Locale.ROOT))) {
                    return shape;
                }
            }
        }
        return SUAVE;
    }
}
