package com.ericlopes.voicinglab.ui;

import java.awt.Color;
import java.util.Locale;

/**
 * The six studio themes. Each one is defined by a handful of base tones; every other surface
 * is an opaque blend of those tones ({@code alpha == 255}) for artifact-free Swing rendering.
 * Only {@link #keyPillBg()} is translucent, for direct Java2D overlay painting.
 */
public enum ThemePreset {

    ESTUDIO("Estúdio", true,
            0xE8ECEA, 0xF7F9F8, 0x12181A, 0x4F5B59, 0xC2CBC8, 0x1D56C4, 0xB33A08, 0x12181A, 0xF7F9F8, 0x8E1F2B),
    AZULEJO("Azulejo", true,
            0xE2EBF5, 0xF6F9FD, 0x0F2238, 0x475C75, 0xB7C8DB, 0x1550BE, 0xAB3808, 0x123F7A, 0xF6F9FD, 0x123F7A),
    VINHO("Vinho", true,
            0xF1E4E7, 0xFCF6F7, 0x2B1519, 0x6B4D53, 0xD8BFC4, 0x2450B8, 0xA93A0C, 0x7B1E35, 0xFCF6F7, 0x7B1E35),
    NOITE("Noite", false,
            0x111617, 0x1B2224, 0xEEF2F0, 0xA3AFAC, 0x344043, 0x86B4FF, 0xFF9C66, 0xEEF2F0, 0x111617, 0x8E1F2B),
    NOGUEIRA("Nogueira", false,
            0x211815, 0x2E231E, 0xF6EDE7, 0xC2B1A6, 0x4D3C33, 0x8FC2FF, 0xFFA873, 0xE8B56B, 0x211815, 0x7E2A22),
    FELTRO("Feltro", false,
            0x10241E, 0x19332B, 0xEDF5F0, 0xA8C0B5, 0x315246, 0x93C5FF, 0xFFB27A, 0xCFE8AB, 0x10241E, 0xCFE8AB);

    /** Theme used on first run and whenever a saved name is missing or unknown. */
    public static final ThemePreset DEFAULT = ESTUDIO;

    private static final Color KEY_WHITE = new Color(0xF9FAF8);
    private static final Color KEY_BLACK = new Color(0x151B1D);
    private static final Color KEY_EDGE = new Color(0x0D1112);
    private static final Color KEY_PILL = new Color(20, 24, 26, 204);

    private final String label;
    private final boolean light;
    private final Color bg;
    private final Color card;
    private final Color fg;
    private final Color muted;
    private final Color border;
    private final Color leftHand;
    private final Color rightHand;
    private final Color primary;
    private final Color primaryFg;
    private final Color felt;
    private final Color borderStrong;
    private final Color accent;
    private final Color primaryHover;
    private final Color segmentTrack;
    private final Color segmentActive;

    ThemePreset(
            String label, boolean light, int bg, int card, int fg, int muted, int border,
            int leftHand, int rightHand, int primary, int primaryFg, int felt
    ) {
        this.label = label;
        this.light = light;
        this.bg = new Color(bg);
        this.card = new Color(card);
        this.fg = new Color(fg);
        this.muted = new Color(muted);
        this.border = new Color(border);
        this.leftHand = new Color(leftHand);
        this.rightHand = new Color(rightHand);
        this.primary = new Color(primary);
        this.primaryFg = new Color(primaryFg);
        this.felt = new Color(felt);
        this.borderStrong = mix(this.border, this.muted, 0.55f);
        this.accent = mix(this.card, this.fg, 0.09f);
        this.primaryHover = mix(this.primary, this.primaryFg, 0.12f);
        this.segmentTrack = mix(this.bg, this.fg, 0.06f);
        this.segmentActive = mix(this.bg, this.fg, 0.18f);
    }

    /**
     * Resolves a saved theme name. Names from the previous palette set map to the nearest
     * current theme; anything else falls back to {@link #DEFAULT}.
     */
    public static ThemePreset fromName(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (ThemePreset preset : values()) {
            if (preset.name().equals(normalized)) {
                return preset;
            }
        }
        return switch (normalized) {
            case "OBSIDIAN", "MIDNIGHT", "NORD" -> NOITE;
            case "ROSEWOOD" -> NOGUEIRA;
            case "PAPER" -> ESTUDIO;
            default -> DEFAULT;
        };
    }

    private static Color mix(Color base, Color over, float t) {
        // Local on purpose: StudioTheme reads this enum while it is being initialised.
        return new Color(
                Math.round(base.getRed() * (1 - t) + over.getRed() * t),
                Math.round(base.getGreen() * (1 - t) + over.getGreen() * t),
                Math.round(base.getBlue() * (1 - t) + over.getBlue() * t)
        );
    }

    public String label() {
        return label;
    }

    public String subtitle() {
        return light ? "Claro" : "Escuro";
    }

    public boolean isLight() {
        return light;
    }

    public Color bg() {
        return bg;
    }

    public Color sidebar() {
        return bg;
    }

    public Color content() {
        return bg;
    }

    public Color card() {
        return card;
    }

    /** Neutral hover and selection surface. */
    public Color accent() {
        return accent;
    }

    public Color border() {
        return border;
    }

    public Color borderStrong() {
        return borderStrong;
    }

    public Color fg() {
        return fg;
    }

    public Color muted() {
        return muted;
    }

    public Color primary() {
        return primary;
    }

    public Color primaryHover() {
        return primaryHover;
    }

    public Color primaryFg() {
        return primaryFg;
    }

    /** Left-hand tone for text, stems and swatches on theme surfaces. */
    public Color leftHand() {
        return leftHand;
    }

    /** Right-hand tone for text, stems and swatches on theme surfaces. */
    public Color rightHand() {
        return rightHand;
    }

    /** Felt strip above the keyboard. */
    public Color felt() {
        return felt;
    }

    public Color segmentTrack() {
        return segmentTrack;
    }

    public Color segmentActive() {
        return segmentActive;
    }

    // Colour carries meaning only for the hands, so feedback tones reuse the accent and muted ink.

    public Color success() {
        return primary;
    }

    public Color warning() {
        return muted;
    }

    public Color error() {
        return muted;
    }

    public Color chart3() {
        return primary;
    }

    public Color keyWhite() {
        return KEY_WHITE;
    }

    public Color keyWhiteBorder() {
        return KEY_EDGE;
    }

    public Color keyBlack() {
        return KEY_BLACK;
    }

    public Color keyBlackBorder() {
        return KEY_EDGE;
    }

    public Color keyPillBg() {
        return KEY_PILL;
    }
}
