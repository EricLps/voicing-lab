package com.ericlopes.voicinglab.ui;

import java.util.Locale;

/**
 * Corner style shared by every control and card. Values are Java2D arc diameters (twice the radius).
 */
public enum ButtonShape {
    SUAVE("Suave", 18, 26),
    PILULA("Pílula", 48, 44),
    RETA("Reta", 4, 6);

    private final String label;
    private final int controlArc;
    private final int cardArc;

    ButtonShape(String label, int controlArc, int cardArc) {
        this.label = label;
        this.controlArc = controlArc;
        this.cardArc = cardArc;
    }

    public String label() {
        return label;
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
