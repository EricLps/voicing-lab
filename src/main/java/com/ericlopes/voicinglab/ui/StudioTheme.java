package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.theory.ToneRole;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.BorderFactory;
import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Matte flat dark studio design tokens, cached fonts, strokes, and FlatLaf configuration.
 */
public final class StudioTheme {

    // Core matte studio palette (updated dynamically via apply(ThemePreset))
    public static Color BG = ThemePreset.OBSIDIAN.bg();
    public static Color SIDEBAR = ThemePreset.OBSIDIAN.sidebar();
    public static Color CONTENT = ThemePreset.OBSIDIAN.content();
    public static Color CARD = ThemePreset.OBSIDIAN.card();
    public static Color ACCENT = ThemePreset.OBSIDIAN.accent();
    public static Color BORDER = ThemePreset.OBSIDIAN.border();
    public static Color BORDER_STRONG = ThemePreset.OBSIDIAN.borderStrong();

    public static Color FG = ThemePreset.OBSIDIAN.fg();
    public static Color MUTED = ThemePreset.OBSIDIAN.muted();
    public static Color PRIMARY = ThemePreset.OBSIDIAN.primary();
    public static Color PRIMARY_HOVER = ThemePreset.OBSIDIAN.primaryHover();
    public static Color PRIMARY_FG = ThemePreset.OBSIDIAN.primaryFg();
    public static Color SUCCESS = ThemePreset.OBSIDIAN.success();
    public static Color WARNING = ThemePreset.OBSIDIAN.warning();
    public static Color ERROR = ThemePreset.OBSIDIAN.error();
    public static Color CHART3 = ThemePreset.OBSIDIAN.chart3();

    // Subtle matte key surfaces
    public static Color KEY_WHITE = ThemePreset.OBSIDIAN.keyWhite();
    public static Color KEY_WHITE_BORDER = ThemePreset.OBSIDIAN.keyWhiteBorder();
    public static Color KEY_BLACK = ThemePreset.OBSIDIAN.keyBlack();
    public static Color KEY_BLACK_BORDER = ThemePreset.OBSIDIAN.keyBlackBorder();
    public static Color KEY_PILL_BG = ThemePreset.OBSIDIAN.keyPillBg();

    // Cached layout constants (Java2D arc diameters = 2x visual corner radius)
    public static final int CORNER_RADIUS = 16;
    public static final int CARD_ARC = 24;
    public static final int CONTROL_ARC = 18;
    public static final int PILL_ARC = 26;
    public static final int RAIL_WIDTH = 60;
    public static final int TOPBAR_HEIGHT = 56;

    // Cached fonts (minimum 12f everywhere)
    public static final Font FONT_UI;
    public static final Font FONT_UI_SM;
    public static final Font FONT_UI_BOLD;
    public static final Font FONT_MONO;
    public static final Font FONT_MONO_BOLD;
    public static final Font FONT_TITLE;
    public static final Font FONT_CHORD_LG;
    public static final Font FONT_CHORD_MD;
    public static final Font FONT_CHORD_SM;
    public static final Font FONT_CHORD_HERO;
    public static final Font FONT_KEY_LABEL;
    public static final Font FONT_KEY_CAP;

    // Cached strokes
    public static final BasicStroke STROKE_1 = new BasicStroke(1.0f);
    public static final BasicStroke STROKE_1_5 = new BasicStroke(1.5f);
    public static final BasicStroke STROKE_1_6_ROUND = new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    public static final BasicStroke STROKE_2 = new BasicStroke(2.0f);

    // Cached Java2D rendering hints
    public static final Map<RenderingHints.Key, Object> RENDER_HINTS;

    private static volatile ThemePreset activeTheme = ThemePreset.OBSIDIAN;

    static {
        String uiFamily = pickFontFamily(new String[]{"Inter", "Segoe UI", "SF Pro Text", "Ubuntu", "SansSerif"}, Font.SANS_SERIF);
        String monoFamily = pickFontFamily(new String[]{"JetBrains Mono", "Cascadia Mono", "Consolas", "SF Mono", "Monospaced"}, Font.MONOSPACED);

        FONT_UI = new Font(uiFamily, Font.PLAIN, 13);
        FONT_UI_SM = new Font(uiFamily, Font.PLAIN, 12);
        FONT_UI_BOLD = new Font(uiFamily, Font.BOLD, 13);
        FONT_MONO = new Font(monoFamily, Font.PLAIN, 12);
        FONT_MONO_BOLD = new Font(monoFamily, Font.BOLD, 12);
        FONT_TITLE = new Font(uiFamily, Font.BOLD, 15);
        FONT_CHORD_HERO = new Font(uiFamily, Font.BOLD, 44);
        FONT_CHORD_LG = new Font(uiFamily, Font.BOLD, 28);
        FONT_CHORD_MD = new Font(uiFamily, Font.BOLD, 20);
        FONT_CHORD_SM = new Font(uiFamily, Font.BOLD, 15);
        FONT_KEY_LABEL = new Font(uiFamily, Font.BOLD, 12);
        FONT_KEY_CAP = new Font(monoFamily, Font.BOLD, 12);

        Map<RenderingHints.Key, Object> hints = new HashMap<>(4);
        hints.put(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        hints.put(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        hints.put(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        hints.put(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        RENDER_HINTS = Map.copyOf(hints);
    }

    private StudioTheme() {
    }

    /**
     * Returns the currently active {@link ThemePreset}.
     */
    public static ThemePreset currentTheme() {
        return activeTheme;
    }

    /**
     * Returns {@code true} when the active theme uses light surfaces.
     */
    public static boolean isLight() {
        return activeTheme.isLight();
    }

    /**
     * Formats {@code c} as an uppercase CSS hex string ({@code #RRGGBB}).
     */
    public static String hex(Color c) {
        Color safe = c == null ? FG : c;
        return String.format(Locale.ROOT, "#%02X%02X%02X", safe.getRed(), safe.getGreen(), safe.getBlue());
    }

    /**
     * Applies the currently selected theme preset and matte UIManager defaults.
     */
    public static synchronized void apply() {
        apply(activeTheme);
    }

    /**
     * Switches all studio color tokens to {@code preset} and configures FlatLaf accordingly.
     */
    public static synchronized void apply(ThemePreset preset) {
        ThemePreset target = preset == null ? ThemePreset.OBSIDIAN : preset;
        activeTheme = target;

        BG = target.bg();
        SIDEBAR = target.sidebar();
        CONTENT = target.content();
        CARD = target.card();
        ACCENT = target.accent();
        BORDER = target.border();
        BORDER_STRONG = target.borderStrong();
        FG = target.fg();
        MUTED = target.muted();
        PRIMARY = target.primary();
        PRIMARY_HOVER = target.primaryHover();
        PRIMARY_FG = target.primaryFg();
        SUCCESS = target.success();
        WARNING = target.warning();
        ERROR = target.error();
        CHART3 = target.chart3();
        KEY_WHITE = target.keyWhite();
        KEY_WHITE_BORDER = target.keyWhiteBorder();
        KEY_BLACK = target.keyBlack();
        KEY_BLACK_BORDER = target.keyBlackBorder();
        KEY_PILL_BG = target.keyPillBg();

        System.setProperty("flatlaf.useWindowDecorations", "true");
        System.setProperty("flatlaf.menuBarEmbedded", "true");

        try {
            if (target.isLight()) {
                FlatLightLaf.setup();
            } else {
                FlatDarkLaf.setup();
            }
        } catch (RuntimeException ignored) {
            // Keep default LAF only if FlatLaf cannot initialize in a restricted environment.
        }

        ColorUIResource bgRes = new ColorUIResource(BG);
        ColorUIResource sidebarRes = new ColorUIResource(SIDEBAR);
        ColorUIResource contentRes = new ColorUIResource(CONTENT);
        ColorUIResource cardRes = new ColorUIResource(CARD);
        ColorUIResource accentRes = new ColorUIResource(ACCENT);
        ColorUIResource borderRes = new ColorUIResource(BORDER);
        ColorUIResource borderStrongRes = new ColorUIResource(BORDER_STRONG);
        ColorUIResource fgRes = new ColorUIResource(FG);
        ColorUIResource mutedRes = new ColorUIResource(MUTED);
        ColorUIResource primaryRes = new ColorUIResource(PRIMARY);
        ColorUIResource primaryFgRes = new ColorUIResource(PRIMARY_FG);
        FontUIResource uiFontRes = new FontUIResource(FONT_UI);
        FontUIResource smFontRes = new FontUIResource(FONT_UI_SM);

        // Zero focus glow blur & generous rounded matte geometry
        UIManager.put("defaultFont", uiFontRes);
        UIManager.put("Component.arc", CORNER_RADIUS);
        UIManager.put("Button.arc", 16);
        UIManager.put("TextComponent.arc", 14);
        UIManager.put("ComboBox.arc", 14);
        UIManager.put("CheckBox.arc", 6);
        UIManager.put("ProgressBar.arc", 12);
        UIManager.put("TabbedPane.tabArc", 10);
        UIManager.put("Component.borderWidth", 1);
        UIManager.put("Component.focusWidth", 0);
        UIManager.put("Component.innerFocusWidth", 0);
        UIManager.put("Component.innerOutlineWidth", 0);
        UIManager.put("Button.focusWidth", 0);
        UIManager.put("Button.innerFocusWidth", 0);
        UIManager.put("Component.borderColor", borderRes);
        UIManager.put("Component.focusedBorderColor", borderStrongRes);
        UIManager.put("Component.focusColor", borderStrongRes);
        UIManager.put("Component.disabledBorderColor", borderRes);
        UIManager.put("Component.arrowType", "chevron");

        // Flat surfaces
        UIManager.put("Panel.background", contentRes);
        UIManager.put("Panel.foreground", fgRes);
        UIManager.put("RootPane.background", bgRes);
        UIManager.put("Viewport.background", contentRes);
        UIManager.put("Label.foreground", fgRes);
        UIManager.put("Label.font", uiFontRes);

        // Dark titlebar (FlatLaf custom window decorations)
        UIManager.put("TitlePane.background", sidebarRes);
        UIManager.put("TitlePane.inactiveBackground", bgRes);
        UIManager.put("TitlePane.foreground", fgRes);
        UIManager.put("TitlePane.inactiveForeground", mutedRes);
        UIManager.put("TitlePane.unifiedBackground", Boolean.TRUE);
        UIManager.put("TitlePane.buttonHoverBackground", accentRes);
        UIManager.put("TitlePane.buttonPressedBackground", borderStrongRes);

        // Buttons
        UIManager.put("Button.background", cardRes);
        UIManager.put("Button.foreground", fgRes);
        UIManager.put("Button.hoverBackground", accentRes);
        UIManager.put("Button.pressedBackground", borderStrongRes);
        UIManager.put("Button.borderColor", borderRes);
        UIManager.put("Button.hoverBorderColor", borderStrongRes);
        UIManager.put("Button.default.background", primaryRes);
        UIManager.put("Button.default.foreground", primaryFgRes);
        UIManager.put("Button.default.borderColor", primaryRes);
        UIManager.put("Button.font", uiFontRes);

        // Inputs & selectors
        UIManager.put("TextField.background", bgRes);
        UIManager.put("TextField.foreground", fgRes);
        UIManager.put("TextField.caretForeground", fgRes);
        UIManager.put("TextField.selectionBackground", primaryRes);
        UIManager.put("TextField.selectionForeground", primaryFgRes);
        UIManager.put("ComboBox.background", cardRes);
        UIManager.put("ComboBox.foreground", fgRes);
        UIManager.put("ComboBox.buttonBackground", cardRes);
        UIManager.put("ComboBox.buttonHoverArrowColor", fgRes);
        UIManager.put("ComboBox.selectionBackground", accentRes);
        UIManager.put("ComboBox.selectionForeground", fgRes);
        UIManager.put("ComboBox.popupBackground", cardRes);
        UIManager.put("List.background", cardRes);
        UIManager.put("List.foreground", fgRes);
        UIManager.put("List.selectionBackground", accentRes);
        UIManager.put("List.selectionForeground", fgRes);

        // CheckBox & Slider
        UIManager.put("CheckBox.icon.background", bgRes);
        UIManager.put("CheckBox.icon.borderColor", borderStrongRes);
        UIManager.put("CheckBox.icon.selectedBackground", primaryRes);
        UIManager.put("CheckBox.icon.selectedBorderColor", primaryRes);
        UIManager.put("CheckBox.icon.checkmarkColor", primaryFgRes);
        UIManager.put("Slider.trackColor", borderRes);
        UIManager.put("Slider.trackValueColor", primaryRes);
        UIManager.put("Slider.thumbColor", fgRes);
        UIManager.put("Slider.hoverThumbColor", primaryFgRes);
        UIManager.put("Slider.focusColor", new ColorUIResource(tint(PRIMARY, 0.0f)));

        // Popups & Menus
        UIManager.put("PopupMenu.background", cardRes);
        UIManager.put("PopupMenu.foreground", fgRes);
        UIManager.put("PopupMenu.border", BorderFactory.createLineBorder(BORDER_STRONG, 1));
        UIManager.put("MenuItem.background", cardRes);
        UIManager.put("MenuItem.foreground", fgRes);
        UIManager.put("MenuItem.selectionBackground", accentRes);
        UIManager.put("MenuItem.selectionForeground", fgRes);
        UIManager.put("Popup.dropShadowPainted", Boolean.FALSE);

        // Tooltips
        UIManager.put("ToolTip.background", accentRes);
        UIManager.put("ToolTip.foreground", fgRes);
        UIManager.put("ToolTip.font", smFontRes);
        UIManager.put("ToolTip.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_STRONG, 1),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)
        ));

        // Scrollbars
        UIManager.put("ScrollPane.background", contentRes);
        UIManager.put("ScrollBar.background", contentRes);
        UIManager.put("ScrollBar.track", contentRes);
        UIManager.put("ScrollBar.thumb", borderStrongRes);
        UIManager.put("ScrollBar.hoverThumbColor", mutedRes);
        UIManager.put("ScrollBar.pressedThumbColor", fgRes);
        UIManager.put("ScrollBar.width", 8);
        UIManager.put("ScrollBar.thumbArc", 12);
        UIManager.put("ScrollBar.trackArc", 0);
        UIManager.put("ScrollBar.showButtons", Boolean.FALSE);
        UIManager.put("ScrollBar.minimumThumbSize", new java.awt.Dimension(8, 32));

        // TabbedPane & Separator
        UIManager.put("TabbedPane.background", cardRes);
        UIManager.put("TabbedPane.foreground", mutedRes);
        UIManager.put("TabbedPane.selectedForeground", fgRes);
        UIManager.put("TabbedPane.underlineColor", primaryRes);
        UIManager.put("TabbedPane.hoverColor", accentRes);
        UIManager.put("TabbedPane.contentAreaColor", borderRes);
        UIManager.put("Separator.foreground", borderRes);
        UIManager.put("Separator.background", borderRes);

        // Dialogs / OptionPane
        UIManager.put("OptionPane.background", cardRes);
        UIManager.put("OptionPane.messageForeground", fgRes);

        StudioIcons.clearThemeCaches();
    }

    /**
     * Returns {@code c} with the given opacity {@code alpha} clamped to [0, 1].
     * Do NOT pass translucent colors returned by this method to {@code JComponent.setBackground(...)}
     * on opaque Swing components (that causes backbuffer ghosting); use {@link #surfaceTint(Color, Color, float)} instead.
     */
    public static Color tint(Color c, float alpha) {
        if (c == null) {
            return new Color(0, 0, 0, 0);
        }
        float clamped = Math.max(0.0f, Math.min(1.0f, alpha));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(clamped * 255.0f));
    }

    /**
     * Blends an opaque {@code surface} toward {@code accent} by {@code ratio} clamped to [0, 1]
     * and always returns a fully opaque color ({@code alpha == 255}) safe for Swing component backgrounds.
     */
    public static Color surfaceTint(Color surface, Color accent, float ratio) {
        Color base = surface == null ? BG : surface;
        Color over = accent == null ? PRIMARY : accent;
        float t = Math.max(0.0f, Math.min(1.0f, ratio));
        float inv = 1.0f - t;
        int r = Math.round(base.getRed() * inv + over.getRed() * t);
        int g = Math.round(base.getGreen() * inv + over.getGreen() * t);
        int b = Math.round(base.getBlue() * inv + over.getBlue() * t);
        return new Color(clampByte(r), clampByte(g), clampByte(b));
    }

    /**
     * Linearly blends {@code base} toward {@code over} by {@code ratio} clamped to [0, 1].
     */
    public static Color blend(Color base, Color over, float ratio) {
        float t = Math.max(0.0f, Math.min(1.0f, ratio));
        float inv = 1.0f - t;
        int r = Math.round(base.getRed() * inv + over.getRed() * t);
        int g = Math.round(base.getGreen() * inv + over.getGreen() * t);
        int b = Math.round(base.getBlue() * inv + over.getBlue() * t);
        int a = Math.round(base.getAlpha() * inv + over.getAlpha() * t);
        return new Color(clampByte(r), clampByte(g), clampByte(b), clampByte(a));
    }

    /**
     * Maps a harmonic {@link ToneRole} to its flat studio accent color.
     */
    public static Color colorForRole(ToneRole role) {
        if (role == null) {
            return PRIMARY;
        }
        return switch (role) {
            case ROOT -> PRIMARY;
            case GUIDE -> SUCCESS;
            case FIFTH -> CHART3;
            case EXTENSION -> WARNING;
        };
    }

    /**
     * Applies cached crisp rendering hints to a {@link java.awt.Graphics2D} context.
     */
    public static void applyHints(java.awt.Graphics2D g2) {
        g2.addRenderingHints(RENDER_HINTS);
    }

    private static int clampByte(int value) {
        if (value < 0) {
            return 0;
        }
        return Math.min(value, 255);
    }

    private static String pickFontFamily(String[] preferred, String fallback) {
        try {
            GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
            String[] names = ge.getAvailableFontFamilyNames(Locale.ROOT);
            Set<String> available = Set.of(names);
            for (String candidate : preferred) {
                if (available.contains(candidate)) {
                    return candidate;
                }
            }
        } catch (RuntimeException ignored) {
            // Fall back safely in restricted headless environments.
        }
        return fallback;
    }
}
