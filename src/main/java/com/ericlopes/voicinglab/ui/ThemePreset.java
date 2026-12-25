package com.ericlopes.voicinglab.ui;

import java.awt.Color;
import java.util.Locale;

/**
 * Curated matte studio theme presets. Every surface, border, text, and accent color
 * is strictly opaque ({@code alpha == 255}) for artifact-free Swing rendering;
 * only {@link #keyPillBg()} is translucent for direct Java2D overlay painting.
 */
public enum ThemePreset {

    OBSIDIAN(
            "Grafite Suave", "Escuro · Equilibrado", false,
            new Color(0x181B22), new Color(0x1D212B), new Color(0x1A1E27), new Color(0x232834),
            new Color(0x2C3242), new Color(0x303748), new Color(0x414A5E),
            new Color(0xF3F5F9), new Color(0x9BA5B8),
            new Color(0x6393F8), new Color(0x4E80EC), new Color(0xFFFFFF),
            new Color(0x45C486), new Color(0xEAB44B), new Color(0xEB6B6B), new Color(0x4DBDD6),
            new Color(0xF1F3F7), new Color(0x414A5E), new Color(0x1C2029), new Color(0x0F1218),
            new Color(20, 23, 30, 204)
    ),

    MIDNIGHT(
            "Índigo Suave", "Escuro · Calmo", false,
            new Color(0x161926), new Color(0x1B1F30), new Color(0x191C2B), new Color(0x22273B),
            new Color(0x2C334D), new Color(0x313854), new Color(0x444D70),
            new Color(0xF2F4FB), new Color(0x9AA3C2),
            new Color(0x8B7FF7), new Color(0x776AEF), new Color(0xFFFFFF),
            new Color(0x4BD4A5), new Color(0xF2BE54), new Color(0xF07575), new Color(0x56BDF5),
            new Color(0xEFF2FA), new Color(0x444D70), new Color(0x1A1E30), new Color(0x0E101B),
            new Color(18, 21, 34, 204)
    ),

    ROSEWOOD(
            "Café & Piano", "Escuro · Aconchegante", false,
            new Color(0x1C1917), new Color(0x221E1B), new Color(0x201C19), new Color(0x2A2521),
            new Color(0x36302B), new Color(0x3B342E), new Color(0x524940),
            new Color(0xF6F2EC), new Color(0xABA298),
            new Color(0xE09858), new Color(0xCE8444), new Color(0x1C1917),
            new Color(0x6CC47B), new Color(0xE6B84C), new Color(0xE36B6B), new Color(0x5CB8C8),
            new Color(0xF5F1EB), new Color(0x524940), new Color(0x211D19), new Color(0x110F0D),
            new Color(24, 20, 18, 204)
    ),

    NORD(
            "Brisa Nórdica", "Escuro · Sereno", false,
            new Color(0x1F252E), new Color(0x252C37), new Color(0x232A34), new Color(0x2C3442),
            new Color(0x364051), new Color(0x3A4558), new Color(0x4D5B73),
            new Color(0xEEF2F7), new Color(0x9FAAC0),
            new Color(0x7EBAD0), new Color(0x69A9C1), new Color(0x181E26),
            new Color(0x9BC18C), new Color(0xE5C585), new Color(0xD1717A), new Color(0x89A9C9),
            new Color(0xEEF2F7), new Color(0x4D5B73), new Color(0x1F252E), new Color(0x12161C),
            new Color(25, 31, 40, 204)
    ),

    PAPER(
            "Claro · Suave", "Claro · Limpo", true,
            new Color(0xEFF2F7), new Color(0xFAFBFE), new Color(0xF5F7FB), new Color(0xFFFFFF),
            new Color(0xEBF0F8), new Color(0xE2E7F0), new Color(0xCBD4E1),
            new Color(0x182030), new Color(0x647085),
            new Color(0x3B76F6), new Color(0x2964E4), new Color(0xFFFFFF),
            new Color(0x22A86B), new Color(0xD99116), new Color(0xDC4C4C), new Color(0x169CB3),
            new Color(0xFFFFFF), new Color(0xCBD5E1), new Color(0x222836), new Color(0x11151D),
            new Color(24, 29, 40, 210)
    );

    private final String label;
    private final String subtitle;
    private final boolean light;
    private final Color bg;
    private final Color sidebar;
    private final Color content;
    private final Color card;
    private final Color accent;
    private final Color border;
    private final Color borderStrong;
    private final Color fg;
    private final Color muted;
    private final Color primary;
    private final Color primaryHover;
    private final Color primaryFg;
    private final Color success;
    private final Color warning;
    private final Color error;
    private final Color chart3;
    private final Color keyWhite;
    private final Color keyWhiteBorder;
    private final Color keyBlack;
    private final Color keyBlackBorder;
    private final Color keyPillBg;

    ThemePreset(
            String label,
            String subtitle,
            boolean light,
            Color bg,
            Color sidebar,
            Color content,
            Color card,
            Color accent,
            Color border,
            Color borderStrong,
            Color fg,
            Color muted,
            Color primary,
            Color primaryHover,
            Color primaryFg,
            Color success,
            Color warning,
            Color error,
            Color chart3,
            Color keyWhite,
            Color keyWhiteBorder,
            Color keyBlack,
            Color keyBlackBorder,
            Color keyPillBg
    ) {
        this.label = label;
        this.subtitle = subtitle;
        this.light = light;
        this.bg = bg;
        this.sidebar = sidebar;
        this.content = content;
        this.card = card;
        this.accent = accent;
        this.border = border;
        this.borderStrong = borderStrong;
        this.fg = fg;
        this.muted = muted;
        this.primary = primary;
        this.primaryHover = primaryHover;
        this.primaryFg = primaryFg;
        this.success = success;
        this.warning = warning;
        this.error = error;
        this.chart3 = chart3;
        this.keyWhite = keyWhite;
        this.keyWhiteBorder = keyWhiteBorder;
        this.keyBlack = keyBlack;
        this.keyBlackBorder = keyBlackBorder;
        this.keyPillBg = keyPillBg;
    }

    public static ThemePreset fromName(String raw) {
        if (raw == null || raw.isBlank()) {
            return OBSIDIAN;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (ThemePreset preset : values()) {
            if (preset.name().equals(normalized)) {
                return preset;
            }
        }
        return OBSIDIAN;
    }

    public String label() {
        return label;
    }

    public String subtitle() {
        return subtitle;
    }

    public boolean isLight() {
        return light;
    }

    public Color bg() {
        return bg;
    }

    public Color sidebar() {
        return sidebar;
    }

    public Color content() {
        return content;
    }

    public Color card() {
        return card;
    }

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

    public Color success() {
        return success;
    }

    public Color warning() {
        return warning;
    }

    public Color error() {
        return error;
    }

    public Color chart3() {
        return chart3;
    }

    public Color keyWhite() {
        return keyWhite;
    }

    public Color keyWhiteBorder() {
        return keyWhiteBorder;
    }

    public Color keyBlack() {
        return keyBlack;
    }

    public Color keyBlackBorder() {
        return keyBlackBorder;
    }

    public Color keyPillBg() {
        return keyPillBg;
    }
}
