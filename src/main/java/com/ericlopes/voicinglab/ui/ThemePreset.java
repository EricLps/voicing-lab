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
            "Obsidian", "Escuro · Neutro", false,
            new Color(0x0C0E12), new Color(0x11141A), new Color(0x141820), new Color(0x191E28),
            new Color(0x222938), new Color(0x262D3B), new Color(0x394152),
            new Color(0xF4F6FA), new Color(0x98A2B3),
            new Color(0x528BFF), new Color(0x3B76F6), new Color(0xFFFFFF),
            new Color(0x22C55E), new Color(0xF59E0B), new Color(0xEF4444), new Color(0x06B6D4),
            new Color(0xECEEF2), new Color(0x394152), new Color(0x181C24), new Color(0x090B0E),
            new Color(12, 14, 18, 196)
    ),

    MIDNIGHT(
            "Midnight", "Escuro · Índigo", false,
            new Color(0x0B0D15), new Color(0x101320), new Color(0x131726), new Color(0x191F33),
            new Color(0x232B45), new Color(0x29304C), new Color(0x3E4769),
            new Color(0xF1F3FA), new Color(0x949CB8),
            new Color(0x7C6EF6), new Color(0x6858E8), new Color(0xFFFFFF),
            new Color(0x34D399), new Color(0xFBBF24), new Color(0xF87171), new Color(0x38BDF8),
            new Color(0xECEFF7), new Color(0x3E4769), new Color(0x161A2B), new Color(0x090B12),
            new Color(11, 13, 21, 196)
    ),

    ROSEWOOD(
            "Warm Studio", "Escuro · Analógico", false,
            new Color(0x13110E), new Color(0x191612), new Color(0x1C1814), new Color(0x24201B),
            new Color(0x302A23), new Color(0x342E28), new Color(0x4A4239),
            new Color(0xF5F2ED), new Color(0xA69D93),
            new Color(0xE08E45), new Color(0xCA7B33), new Color(0x141210),
            new Color(0x65C466), new Color(0xEAB308), new Color(0xE05A5A), new Color(0x58B8C8),
            new Color(0xF3EFE8), new Color(0x4A4239), new Color(0x1F1B17), new Color(0x0D0B09),
            new Color(19, 17, 14, 196)
    ),

    NORD(
            "Nordic", "Escuro · Nórdico", false,
            new Color(0x171C23), new Color(0x1D232C), new Color(0x202731), new Color(0x27303D),
            new Color(0x323D4E), new Color(0x364152), new Color(0x49576D),
            new Color(0xECEFF4), new Color(0x9CA8B8),
            new Color(0x88C0D0), new Color(0x73AEC0), new Color(0x141920),
            new Color(0xA3BE8C), new Color(0xEBCB8B), new Color(0xBF616A), new Color(0x81A1C1),
            new Color(0xECEFF4), new Color(0x49576D), new Color(0x1E242E), new Color(0x11151B),
            new Color(23, 28, 35, 196)
    ),

    PAPER(
            "Studio Light", "Claro · Papel", true,
            new Color(0xECEFF4), new Color(0xF7F8FA), new Color(0xF2F4F8), new Color(0xFFFFFF),
            new Color(0xE5EAF2), new Color(0xD6DEE9), new Color(0xB8C4D4),
            new Color(0x111827), new Color(0x5B6678),
            new Color(0x2563EB), new Color(0x1D4ED8), new Color(0xFFFFFF),
            new Color(0x16A34A), new Color(0xD97706), new Color(0xDC2626), new Color(0x0891B2),
            new Color(0xFFFFFF), new Color(0xCBD5E1), new Color(0x1F2430), new Color(0x0F1218),
            new Color(22, 26, 34, 208)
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
