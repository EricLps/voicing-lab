package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.NoteName;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.LayoutManager;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Reusable flat UI widgets and the safe chord HTML formatter. Everything is rounded, opaque,
 * keyboard reachable and drawn with the {@link StudioTheme} tokens in force when it is built.
 */
public final class StudioComponents {

    private static final String TOGGLE_PROP = "voicinglab.toggleOn";

    /** True after Tab, false after a mouse press: focus rings follow the keyboard, not the mouse. */
    private static volatile boolean keyboardNavigation;

    private StudioComponents() {
    }

    public static boolean isKeyboardNavigation() {
        return keyboardNavigation;
    }

    static void setKeyboardNavigation(boolean active) {
        if (keyboardNavigation != active) {
            keyboardNavigation = active;
            Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            if (owner != null) {
                owner.repaint();
            }
        }
    }

    /** Two-tone ring drawn just inside the bounds, so it reads on any fill and is never clipped. For custom painted controls. */
    public static void paintFocusRing(Graphics2D g2, JComponent c, int arc) {
        if (!keyboardNavigation || !c.isFocusOwner()) {
            return;
        }
        int w = c.getWidth();
        int h = c.getHeight();
        g2.setStroke(StudioTheme.STROKE_2);
        g2.setColor(StudioTheme.FG);
        g2.draw(new RoundRectangle2D.Float(1, 1, w - 2f, h - 2f, arc, arc));
        g2.setColor(StudioTheme.BG);
        g2.draw(new RoundRectangle2D.Float(3, 3, w - 6f, h - 6f, Math.max(0, arc - 4), Math.max(0, arc - 4)));
    }

    // --- Rounded Matte Primitives (non-opaque containers with strictly opaque fills) ---

    @SuppressWarnings({"serial", "this-escape"})
    public static class RoundedPanel extends JPanel {
        private int arc;
        private Color borderColor;
        private float borderThickness = 1.0f;
        private Color accentBarColor;

        public RoundedPanel() {
            this(new BorderLayout(), StudioTheme.CARD_ARC);
        }

        public RoundedPanel(LayoutManager layout) {
            this(layout, StudioTheme.CARD_ARC);
        }

        public RoundedPanel(LayoutManager layout, int arc) {
            super(layout);
            this.arc = Math.max(0, arc);
            setOpaque(false);
            setBackground(StudioTheme.CARD);
            this.borderColor = StudioTheme.BORDER;
        }

        public int getArc() {
            return arc;
        }

        public void setArc(int arc) {
            this.arc = Math.max(0, arc);
            repaint();
        }

        public Color getBorderColor() {
            return borderColor;
        }

        public void setBorderColor(Color borderColor) {
            this.borderColor = borderColor;
            repaint();
        }

        public void setBorderThickness(float borderThickness) {
            this.borderThickness = Math.max(0.5f, borderThickness);
            repaint();
        }

        public Color getAccentBarColor() {
            return accentBarColor;
        }

        public void setAccentBarColor(Color accentBarColor) {
            this.accentBarColor = accentBarColor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                Color bg = getBackground();
                if (bg != null) {
                    Color opaqueBg = bg.getAlpha() == 255 ? bg : StudioTheme.surfaceTint(StudioTheme.CONTENT, bg, bg.getAlpha() / 255.0f);
                    g2.setColor(opaqueBg);
                    g2.fillRoundRect(0, 0, w, h, arc, arc);
                }
                if (accentBarColor != null) {
                    g2.setColor(accentBarColor);
                    int barH = Math.max(6, h - 14);
                    g2.fillRoundRect(4, 7, 3, barH, 3, 3);
                }
                if (borderColor != null) {
                    g2.setColor(borderColor);
                    g2.setStroke(borderThickness >= 1.5f ? StudioTheme.STROKE_1_5 : StudioTheme.STROKE_1);
                    float inset = borderThickness * 0.5f;
                    g2.draw(new RoundRectangle2D.Float(inset, inset, Math.max(1f, w - borderThickness), Math.max(1f, h - borderThickness), arc, arc));
                }
            } finally {
                g2.dispose();
            }
        }
    }

    @SuppressWarnings({"serial", "this-escape"})
    public static class RoundedButton extends JButton {
        private int arc = StudioTheme.CONTROL_ARC;
        private Color outlineColor;
        private boolean filled = true;

        public RoundedButton() {
            this("", null);
        }

        public RoundedButton(String text) {
            this(text, null);
        }

        public RoundedButton(Icon icon) {
            this("", icon);
        }

        public RoundedButton(String text, Icon icon) {
            super(text, icon);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            // The look and feel ring is replaced by paintFocusRing.
            setFocusPainted(false);
        }

        private boolean iconVisible = true;

        /** Hides the icon without forgetting it, for tight layouts. */
        void setIconVisible(boolean visible) {
            iconVisible = visible;
        }

        @Override
        public Icon getIcon() {
            return iconVisible ? super.getIcon() : null;
        }

        /** The tooltip doubles as the accessible name of icon-only buttons. */
        @Override
        public void setToolTipText(String text) {
            super.setToolTipText(text);
            if ((getText() == null || getText().isEmpty()) && text != null) {
                getAccessibleContext().setAccessibleName(text);
            }
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            if (!isPreferredSizeSet()) {
                d.height = Math.max(StudioTheme.CONTROL_HEIGHT, d.height);
            }
            return d;
        }

        public int getArc() {
            return arc;
        }

        public void setArc(int arc) {
            this.arc = Math.max(0, arc);
            repaint();
        }

        public Color getOutlineColor() {
            return outlineColor;
        }

        public void setOutlineColor(Color outlineColor) {
            this.outlineColor = outlineColor;
            repaint();
        }

        public boolean isFilled() {
            return filled;
        }

        public void setFilled(boolean filled) {
            this.filled = filled;
            repaint();
        }

        /** Buttons built out of labels are announced by the text of those labels. */
        @Override
        public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new AccessibleJButton() {
                    @Override
                    public String getAccessibleName() {
                        String name = super.getAccessibleName();
                        return name == null || name.isBlank() ? textOf(RoundedButton.this) : name;
                    }
                };
            }
            return accessibleContext;
        }

        private static String textOf(Container root) {
            StringBuilder sb = new StringBuilder();
            for (Component c : root.getComponents()) {
                String text = c instanceof JLabel l && l.getText() != null
                        ? l.getText().replaceAll("<[^>]*>", "")
                        : c instanceof Container inner ? textOf(inner) : "";
                if (!text.isBlank()) {
                    sb.append(sb.isEmpty() ? "" : " ").append(text.trim());
                }
            }
            return sb.toString();
        }

        /** Layouts may stretch the button only when it asks for it. */
        @Override
        public Dimension getMaximumSize() {
            return isMaximumSizeSet() ? super.getMaximumSize() : getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            if (w > 0 && h > 0) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    StudioTheme.applyHints(g2);
                    int arc = Math.min(this.arc, h);
                    if (filled) {
                        Color bg = getBackground();
                        if (bg != null) {
                            Color opaqueBg = bg.getAlpha() == 255 ? bg : StudioTheme.surfaceTint(StudioTheme.CARD, bg, bg.getAlpha() / 255.0f);
                            g2.setColor(opaqueBg);
                            g2.fillRoundRect(0, 0, w, h, arc, arc);
                        }
                    }
                    if (outlineColor != null) {
                        g2.setColor(outlineColor);
                        g2.setStroke(StudioTheme.STROKE_1);
                        g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, Math.max(1f, w - 1f), Math.max(1f, h - 1f), arc, arc));
                    }
                } finally {
                    g2.dispose();
                }
            }
            super.paintComponent(g);
            if (isFocusOwner()) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    StudioTheme.applyHints(g2);
                    paintFocusRing(g2, this, Math.min(arc, h));
                } finally {
                    g2.dispose();
                }
            }
        }
    }

    public static RoundedPanel roundedCard(LayoutManager layout, int padV, int padH) {
        RoundedPanel card = new RoundedPanel(layout, StudioTheme.CARD_ARC);
        card.setBackground(StudioTheme.CARD);
        card.setBorderColor(StudioTheme.BORDER);
        card.setBorder(roundedInsetBorder(padV, padH));
        return card;
    }

    public static RoundedPanel roundedSubCard(LayoutManager layout, int padV, int padH) {
        RoundedPanel card = new RoundedPanel(layout, StudioTheme.CONTROL_ARC);
        card.setBackground(StudioTheme.CONTENT);
        card.setBorderColor(StudioTheme.BORDER);
        card.setBorder(roundedInsetBorder(padV, padH));
        return card;
    }

    public static Border roundedInsetBorder(int padV, int padH) {
        return BorderFactory.createEmptyBorder(padV, padH, padV, padH);
    }

    @SuppressWarnings({"serial", "this-escape"})
    public static class RoundedBadge extends JLabel {
        private Color pillBorderColor;

        public RoundedBadge(String text, Color bg, Color fg) {
            super(text, SwingConstants.CENTER);
            setOpaque(false);
            setBackground(bg == null ? StudioTheme.ACCENT : bg);
            setForeground(fg == null ? StudioTheme.FG : fg);
            setFont(StudioTheme.FONT_MONO_BOLD);
            setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
        }

        public void setPillBorderColor(Color pillBorderColor) {
            this.pillBorderColor = pillBorderColor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            if (w > 0 && h > 0) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    StudioTheme.applyHints(g2);
                    Color bg = getBackground();
                    if (bg != null) {
                        Color opaque = bg.getAlpha() == 255 ? bg : StudioTheme.surfaceTint(StudioTheme.CARD, bg, bg.getAlpha() / 255.0f);
                        g2.setColor(opaque);
                        g2.fillRoundRect(0, 0, w, h, h, h);
                    }
                    if (pillBorderColor != null) {
                        g2.setColor(pillBorderColor);
                        g2.setStroke(StudioTheme.STROKE_1);
                        g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, Math.max(1f, w - 1f), Math.max(1f, h - 1f), h, h));
                    }
                } finally {
                    g2.dispose();
                }
            }
            super.paintComponent(g);
        }
    }

    public static RoundedBadge pillBadge(String text, Color bg, Color fg) {
        return new RoundedBadge(text, bg, fg);
    }

    @SuppressWarnings("serial")
    public static final class RoundedProgressBar extends JComponent {
        private int maximum;
        private int value;
        private Color trackColor;
        private Color fillColor;

        public RoundedProgressBar(int max) {
            this.maximum = Math.max(1, max);
            this.trackColor = StudioTheme.BG;
            this.fillColor = StudioTheme.SUCCESS;
            setPreferredSize(new Dimension(120, 8));
            setMinimumSize(new Dimension(48, 6));
        }

        public void setMaximum(int maximum) {
            this.maximum = Math.max(1, maximum);
            repaint();
        }

        public void setValue(int value) {
            this.value = Math.max(0, Math.min(this.maximum, value));
            repaint();
        }

        public int getValue() {
            return value;
        }

        public void setColors(Color trackColor, Color fillColor) {
            this.trackColor = trackColor == null ? StudioTheme.BG : trackColor;
            this.fillColor = fillColor == null ? StudioTheme.SUCCESS : fillColor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                g2.setColor(trackColor);
                g2.fillRoundRect(0, 0, w, h, h, h);
                if (value > 0) {
                    int fillW = Math.max(h, Math.round(w * (value / (float) maximum)));
                    fillW = Math.min(w, fillW);
                    g2.setColor(fillColor);
                    g2.fillRoundRect(0, 0, fillW, h, h, h);
                }
            } finally {
                g2.dispose();
            }
        }
    }

    // --- Flat Matte Buttons ---

    public static JButton primaryButton(String text, Icon icon) {
        RoundedButton btn = new RoundedButton(text, icon);
        btn.setFont(StudioTheme.FONT_UI_BOLD);
        btn.setForeground(StudioTheme.PRIMARY_FG);
        btn.setBackground(StudioTheme.PRIMARY);
        btn.setOutlineColor(StudioTheme.PRIMARY);
        btn.setFilled(true);
        btn.setArc(StudioTheme.CONTROL_ARC);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        btn.setIconTextGap(6);
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (btn.isEnabled()) {
                    btn.setBackground(StudioTheme.PRIMARY_HOVER);
                    btn.setOutlineColor(StudioTheme.PRIMARY_HOVER);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                btn.setBackground(StudioTheme.PRIMARY);
                btn.setOutlineColor(StudioTheme.PRIMARY);
            }
        });
        return btn;
    }

    public static JButton studioButton(String text, Icon icon) {
        RoundedButton btn = new RoundedButton(text, icon);
        btn.setFont(StudioTheme.FONT_UI);
        btn.setForeground(StudioTheme.FG);
        btn.setBackground(StudioTheme.CARD);
        btn.setOutlineColor(StudioTheme.BORDER);
        btn.setFilled(true);
        btn.setArc(StudioTheme.CONTROL_ARC);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        btn.setIconTextGap(6);
        btn.putClientProperty(TOGGLE_PROP, Boolean.FALSE);
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (!btn.isEnabled()) {
                    return;
                }
                boolean on = Boolean.TRUE.equals(btn.getClientProperty(TOGGLE_PROP));
                if (on) {
                    btn.setBackground(StudioTheme.surfaceTint(StudioTheme.CARD, StudioTheme.PRIMARY, 0.30f));
                    btn.setOutlineColor(StudioTheme.PRIMARY);
                } else {
                    btn.setBackground(StudioTheme.ACCENT);
                    btn.setOutlineColor(StudioTheme.BORDER_STRONG);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                boolean on = Boolean.TRUE.equals(btn.getClientProperty(TOGGLE_PROP));
                applyToggleVisuals(btn, on);
            }
        });
        return btn;
    }

    public static JButton ghostButton(String text, Icon icon) {
        RoundedButton btn = new RoundedButton(text, icon);
        btn.setFont(StudioTheme.FONT_UI);
        btn.setForeground(StudioTheme.FG);
        btn.setBackground(StudioTheme.CONTENT);
        btn.setOutlineColor(null);
        btn.setFilled(false);
        btn.setArc(StudioTheme.CONTROL_ARC);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        btn.setIconTextGap(6);
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (btn.isEnabled()) {
                    btn.setFilled(true);
                    btn.setBackground(StudioTheme.ACCENT);
                    btn.setForeground(StudioTheme.FG);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                btn.setFilled(false);
            }
        });
        return btn;
    }

    public static JButton iconButton(Icon icon, String tooltip) {
        RoundedButton btn = new RoundedButton(icon);
        btn.setToolTipText(tooltip);
        btn.setBackground(StudioTheme.SIDEBAR);
        btn.setOutlineColor(StudioTheme.BORDER);
        btn.setFilled(true);
        btn.setArc(StudioTheme.CONTROL_ARC);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        btn.setPreferredSize(new Dimension(StudioTheme.CONTROL_HEIGHT, StudioTheme.CONTROL_HEIGHT));
        btn.putClientProperty(TOGGLE_PROP, Boolean.FALSE);
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (!btn.isEnabled()) {
                    return;
                }
                boolean on = Boolean.TRUE.equals(btn.getClientProperty(TOGGLE_PROP));
                if (!on) {
                    btn.setBackground(StudioTheme.ACCENT);
                    btn.setOutlineColor(StudioTheme.BORDER_STRONG);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                boolean on = Boolean.TRUE.equals(btn.getClientProperty(TOGGLE_PROP));
                if (!on) {
                    btn.setBackground(StudioTheme.SIDEBAR);
                    btn.setOutlineColor(StudioTheme.BORDER);
                }
            }
        });
        return btn;
    }

    public static void setToggleOn(JButton button, boolean active) {
        button.putClientProperty(TOGGLE_PROP, Boolean.valueOf(active));
        applyToggleVisuals(button, active);
        markSelected(button, active);
    }

    private static void applyToggleVisuals(JButton button, boolean active) {
        Color base = hasText(button) ? StudioTheme.CARD : StudioTheme.SIDEBAR;
        Color bg = active ? StudioTheme.surfaceTint(base, StudioTheme.PRIMARY, 0.24f) : base;
        Color outline = active ? StudioTheme.PRIMARY : StudioTheme.BORDER;
        button.setBackground(bg);
        button.setForeground(StudioTheme.FG);
        if (button instanceof RoundedButton rb) {
            rb.setFilled(true);
            rb.setOutlineColor(outline);
        } else {
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(outline, 1),
                    hasText(button) ? BorderFactory.createEmptyBorder(5, 10, 5, 10) : BorderFactory.createEmptyBorder(0, 0, 0, 0)
            ));
        }
    }

    /** Exposes the on/off state of a custom painted button to assistive technology. */
    static void markSelected(JButton button, boolean selected) {
        button.getAccessibleContext().setAccessibleDescription(selected ? "selecionado" : null);
    }

    private static boolean hasText(JButton button) {
        String text = button.getText();
        return text != null && !text.isEmpty();
    }

    // --- Segmented Control ---

    public static SegmentedGroup segmentedGroup(List<String> labels, int activeIdx, IntConsumer onSelect) {
        return new SegmentedGroup(labels, activeIdx, onSelect);
    }

    @SuppressWarnings("serial")
    public static final class SegmentedGroup extends RoundedPanel {
        private final RoundedButton[] buttons;
        private int activeIndex;

        public SegmentedGroup(List<String> labels, int activeIdx, IntConsumer onSelect) {
            super(new GridLayout(1, labels.size(), 4, 0), StudioTheme.CONTROL_ARC);
            this.buttons = new RoundedButton[labels.size()];
            this.activeIndex = clampIndex(activeIdx, labels.size());

            for (int i = 0; i < labels.size(); i++) {
                final int idx = i;
                RoundedButton b = new RoundedButton(labels.get(i));
                b.setFont(StudioTheme.FONT_UI_SM);
                b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                b.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
                b.addActionListener(e -> {
                    setActiveIndex(idx);
                    if (onSelect != null) {
                        onSelect.accept(idx);
                    }
                });
                buttons[i] = b;
                add(b);
            }
            refreshVisuals();
        }

        /** The options stand on their own: there is no track behind them. */
        @Override
        protected void paintComponent(Graphics g) {
            // Nothing to paint.
        }

        public int getActiveIndex() {
            return activeIndex;
        }

        public void setActiveIndex(int index) {
            this.activeIndex = clampIndex(index, buttons.length);
            refreshVisuals();
        }

        private void refreshVisuals() {
            for (int i = 0; i < buttons.length; i++) {
                boolean active = i == activeIndex;
                RoundedButton b = buttons[i];
                b.setBackground(active ? StudioTheme.PRIMARY : StudioTheme.CARD);
                b.setOutlineColor(active ? StudioTheme.PRIMARY : StudioTheme.BORDER);
                b.setForeground(active ? StudioTheme.PRIMARY_FG : StudioTheme.FG);
                markSelected(b, active);
            }
        }

        private static int clampIndex(int idx, int size) {
            if (size <= 0) {
                return 0;
            }
            if (idx < 0) {
                return 0;
            }
            return Math.min(idx, size - 1);
        }
    }

    // --- Safe Chord HTML Formatter ---

    public static String escapeHtml(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String formatChordHtml(String symbol, int pxSize) {
        int safeRootPx = Math.max(12, Math.min(96, pxSize));
        int safeQualityPx = Math.max(12, Math.round(safeRootPx * 0.62f));
        int safeBassPx = Math.max(12, Math.round(safeRootPx * 0.72f));

        NoteName.ChordSymbolParts parts = NoteName.formatChordParts(symbol);
        String root = escapeHtml(parts.root());
        String quality = escapeHtml(parts.quality());
        String bass = escapeHtml(parts.bass());

        String fgHex = StudioTheme.hex(StudioTheme.FG);
        String qualHex = StudioTheme.hex(StudioTheme.surfaceTint(StudioTheme.FG, StudioTheme.MUTED, 0.25f));
        String bassHex = StudioTheme.hex(StudioTheme.MUTED);

        StringBuilder html = new StringBuilder(160);
        html.append("<html><span style='font-weight:bold;color:").append(fgHex).append(";font-size:")
                .append(safeRootPx)
                .append("px;'>")
                .append(root)
                .append("</span>");
        if (!quality.isEmpty()) {
            html.append("<span style='font-weight:normal;color:").append(qualHex).append(";font-size:")
                    .append(safeQualityPx)
                    .append("px;'>")
                    .append(quality)
                    .append("</span>");
        }
        if (!bass.isEmpty()) {
            html.append("<span style='font-weight:normal;color:").append(bassHex).append(";font-size:")
                    .append(safeBassPx)
                    .append("px;'>/")
                    .append(bass)
                    .append("</span>");
        }
        html.append("</html>");
        return html.toString();
    }

    // --- Section Card & Dual Swatch ---

    public static JPanel sectionCard(String title, Color accent) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(0, 10), StudioTheme.CARD_ARC);
        card.setBackground(StudioTheme.CARD);
        card.setBorderColor(StudioTheme.BORDER);
        card.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        if (title != null && !title.isBlank()) {
            JLabel lbl = new JLabel(title);
            lbl.setFont(StudioTheme.FONT_UI_BOLD);
            lbl.setForeground(accent == null ? StudioTheme.FG : accent);
            card.add(lbl, BorderLayout.NORTH);
        }
        return card;
    }

    /**
     * Flat side-by-side 2-half color swatch representing dual-color keys (anchor + hand).
     */
    public static JComponent buildDualSwatch(Color stayColor, Color handColor) {
        Color left = stayColor == null ? StudioTheme.WARNING : stayColor;
        Color right = handColor == null ? StudioTheme.PRIMARY : handColor;
        return new JComponent() {
            private static final int W = 18;
            private static final int H = 10;

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(W, H);
            }

            @Override
            public Dimension getMinimumSize() {
                return new Dimension(W, H);
            }

            @Override
            public Dimension getMaximumSize() {
                return new Dimension(W, H);
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    int half = getWidth() / 2;
                    int h = getHeight();
                    g2.setColor(left);
                    g2.fillRect(0, 0, half, h);
                    g2.setColor(right);
                    g2.fillRect(half, 0, getWidth() - half, h);
                    g2.setColor(StudioTheme.BORDER_STRONG);
                    g2.setStroke(StudioTheme.STROKE_1);
                    g2.drawRect(0, 0, getWidth() - 1, h - 1);
                } finally {
                    g2.dispose();
                }
            }
        };
    }

    // --- Page Bar: Grey Segmented Bar ---

    /** One entry of a {@link SegmentedBar}. */
    public record Segment(String label, Icon icon, String tooltip) {
        public Segment(String label, Icon icon) {
            this(label, icon, null);
        }
    }

    public static SegmentedBar segmentedBar(List<Segment> segments, int activeIdx, IntConsumer onSelect) {
        return new SegmentedBar(segments, activeIdx, onSelect);
    }

    /** Grey bar that switches between sibling screens. */
    @SuppressWarnings("serial")
    public static final class SegmentedBar extends RoundedPanel {
        private final List<Segment> segments;
        private final RoundedButton[] buttons;
        private int activeIndex;

        private SegmentedBar(List<Segment> segments, int activeIdx, IntConsumer onSelect) {
            super(new FlowLayout(FlowLayout.LEFT, 0, 0), StudioTheme.CONTROL_ARC);
            this.segments = List.copyOf(segments);
            this.buttons = new RoundedButton[segments.size()];
            setBackground(StudioTheme.SEGMENT_TRACK);
            setBorderColor(null);
            for (int i = 0; i < buttons.length; i++) {
                final int idx = i;
                Segment segment = this.segments.get(i);
                RoundedButton b = new RoundedButton(segment.label(), segment.icon());
                b.setFont(StudioTheme.FONT_UI_BOLD);
                b.setIconTextGap(8);
                b.setToolTipText(segment.tooltip());
                b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                b.setBorder(BorderFactory.createEmptyBorder(7, 13, 7, 13));
                b.addActionListener(e -> {
                    setActiveIndex(idx);
                    if (onSelect != null) {
                        onSelect.accept(idx);
                    }
                });
                buttons[i] = b;
                add(b);
            }
            setActiveIndex(activeIdx);
        }

        public int getActiveIndex() {
            return activeIndex;
        }

        public void setActiveIndex(int index) {
            activeIndex = Math.max(0, Math.min(buttons.length - 1, index));
            for (int i = 0; i < buttons.length; i++) {
                boolean active = i == activeIndex;
                RoundedButton b = buttons[i];
                Color ink = active ? StudioTheme.FG : StudioTheme.MUTED;
                b.setFilled(active);
                b.setBackground(StudioTheme.SEGMENT_ACTIVE);
                b.setForeground(ink);
                b.setIcon(StudioIcons.tinted(segments.get(i).icon(), ink));
                markSelected(b, active);
            }
        }
    }

    // --- Dropdown ---

    public static <T> Dropdown<T> dropdown(List<T> items, int selected, Function<T, String> label, Consumer<T> onSelect) {
        return new Dropdown<>(items, selected, label, onSelect);
    }

    /**
     * Button that opens a list in the app's style. The list is fully keyboard driven (arrows, first
     * letter, Enter, Esc) and scrolls after {@link #setMaxVisibleRows(int)} rows.
     */
    @SuppressWarnings("serial")
    public static final class Dropdown<T> extends RoundedButton {
        private static final int ROW_HEIGHT = 36;

        private final Function<T, String> labeler;
        private final Consumer<T> onSelect;
        private List<T> items;
        private Function<T, String> detail;
        private Function<T, Icon> face;
        private String prefix = "";
        private int selectedIndex;
        private int maxVisibleRows = 10;

        private Dropdown(List<T> items, int selected, Function<T, String> labeler, Consumer<T> onSelect) {
            this.items = List.copyOf(items);
            this.labeler = Objects.requireNonNull(labeler, "labeler");
            this.onSelect = onSelect;
            styleAsDropdown(this, StudioTheme.BORDER);
            addActionListener(e -> togglePopup());
            getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "openPopup");
            getActionMap().put("openPopup", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    togglePopup();
                }
            });
            setSelectedIndex(selected);
        }

        /** Text shown before the selected item, such as "Tom de ". */
        public Dropdown<T> setPrefix(String prefix) {
            this.prefix = prefix == null ? "" : prefix;
            setSelectedIndex(selectedIndex);
            return this;
        }

        /** Optional muted text at the right of each row. */
        public Dropdown<T> setDetail(Function<T, String> detail) {
            this.detail = detail;
            return this;
        }

        /**
         * Draws the closed button as {@code face} instead of a framed control, for a title that is
         * also a selector. The face must include its own chevron.
         */
        public Dropdown<T> setFace(Function<T, Icon> face) {
            this.face = face;
            setFilled(false);
            setOutlineColor(null);
            setBorder(BorderFactory.createEmptyBorder());
            setSelectedIndex(selectedIndex);
            return this;
        }

        public Dropdown<T> setMaxVisibleRows(int rows) {
            this.maxVisibleRows = Math.max(3, rows);
            return this;
        }

        public void setItems(List<T> items, int selected) {
            this.items = List.copyOf(items);
            setSelectedIndex(selected);
        }

        public int getSelectedIndex() {
            return selectedIndex;
        }

        public T getSelectedItem() {
            return items.isEmpty() ? null : items.get(selectedIndex);
        }

        /** Updates the button without calling the selection callback. */
        public void setSelectedIndex(int index) {
            selectedIndex = Math.max(0, Math.min(items.size() - 1, index));
            String text = items.isEmpty() ? prefix.trim() : prefix + labeler.apply(items.get(selectedIndex));
            if (face == null || items.isEmpty()) {
                setText(text);
            } else {
                setText("");
                setIcon(face.apply(items.get(selectedIndex)));
                getAccessibleContext().setAccessibleName(text);
            }
        }

        private void togglePopup() {
            if (items.isEmpty()) {
                return;
            }
            DefaultListModel<T> model = new DefaultListModel<>();
            model.addAll(items);
            JList<T> list = new JList<>(model);
            list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            list.setSelectedIndex(selectedIndex);
            list.setFixedCellHeight(ROW_HEIGHT);
            list.setVisibleRowCount(Math.min(maxVisibleRows, items.size()));
            list.setBackground(StudioTheme.CARD);
            list.setCellRenderer(new RowRenderer());
            String name = getAccessibleContext().getAccessibleName();
            list.getAccessibleContext().setAccessibleName(name == null ? "Opções" : name);

            JScrollPane scroll = new JScrollPane(list);
            scroll.setBorder(BorderFactory.createEmptyBorder());
            scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            onCard(scroll);
            Dimension rows = list.getPreferredScrollableViewportSize();
            boolean scrolls = items.size() > maxVisibleRows;
            int width = Math.max(getWidth() - 20, list.getPreferredSize().width + (scrolls ? 14 : 0));
            scroll.setPreferredSize(new Dimension(Math.min(420, width), rows.height));

            StudioPopover popover = StudioPopover.toggle(this, scroll, StudioPopover.Align.LEFT, null);
            if (popover == null) {
                return;
            }
            list.ensureIndexIsVisible(selectedIndex);
            Runnable choose = () -> {
                int index = list.getSelectedIndex();
                popover.close();
                if (index >= 0 && index != selectedIndex) {
                    setSelectedIndex(index);
                    if (onSelect != null) {
                        onSelect.accept(items.get(index));
                    }
                }
            };
            AbstractAction chooseAction = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    choose.run();
                }
            };
            list.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "choose");
            list.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "choose");
            list.getActionMap().put("choose", chooseAction);
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    int index = list.locationToIndex(e.getPoint());
                    if (index >= 0) {
                        list.setSelectedIndex(index);
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (list.contains(e.getPoint())) {
                        choose.run();
                    }
                }
            };
            list.addMouseListener(mouse);
            list.addMouseMotionListener(mouse);
        }

        /** Rounded row with the current value ticked. */
        private final class RowRenderer extends RoundedPanel implements ListCellRenderer<T> {
            private final JLabel text = plainLabel("", StudioTheme.FONT_UI_BOLD, StudioTheme.FG);
            private final JLabel extra = plainLabel("", StudioTheme.FONT_UI_SM, StudioTheme.MUTED);

            private RowRenderer() {
                super(new BorderLayout(18, 0), StudioTheme.CONTROL_ARC);
                setBorderColor(null);
                setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                extra.setHorizontalTextPosition(SwingConstants.LEFT);
                extra.setIconTextGap(12);
                add(text, BorderLayout.CENTER);
                add(extra, BorderLayout.EAST);
            }

            @Override
            public Component getListCellRendererComponent(
                    JList<? extends T> list, T value, int index, boolean highlighted, boolean focused
            ) {
                text.setText(labeler.apply(value));
                extra.setText(detail == null ? "" : detail.apply(value));
                extra.setIcon(index == selectedIndex ? StudioIcons.check(StudioTheme.FG) : BLANK_ICON);
                setBackground(highlighted ? StudioTheme.ACCENT : StudioTheme.CARD);
                getAccessibleContext().setAccessibleName(text.getText());
                return this;
            }
        }
    }

    /** Keeps the rows of a dropdown aligned when they have no tick. */
    private static final Icon BLANK_ICON = new Icon() {
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            // Empty on purpose.
        }

        @Override
        public int getIconWidth() {
            return 16;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }
    };

    private static void styleAsDropdown(RoundedButton b, Color outline) {
        b.setFont(StudioTheme.FONT_UI_BOLD);
        b.setForeground(StudioTheme.FG);
        b.setBackground(StudioTheme.CARD);
        b.setOutlineColor(outline);
        b.setIcon(StudioIcons.chevD(StudioTheme.FG));
        b.setHorizontalTextPosition(SwingConstants.LEFT);
        b.setIconTextGap(8);
        b.setBorder(BorderFactory.createEmptyBorder(6, 13, 6, 11));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty("html.disable", Boolean.TRUE);
        installHover(b, StudioTheme.CARD);
    }

    private static void installHover(RoundedButton b, Color rest) {
        b.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (b.isEnabled()) {
                    b.setBackground(StudioTheme.ACCENT);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                b.setBackground(rest);
            }
        });
    }

    // --- Key Button ---

    /**
     * "Tom de C" button opening the circle of fifths. Place one next to the content it changes; it
     * follows the controller while it is on screen and needs no clean-up.
     */
    public static JButton keyButton(AppController controller) {
        return new KeyButton(controller);
    }

    @SuppressWarnings("serial")
    private static final class KeyButton extends RoundedButton {
        private final AppController controller;
        private final Runnable listener = this::sync;

        private KeyButton(AppController controller) {
            this.controller = Objects.requireNonNull(controller, "controller");
            styleAsDropdown(this, StudioTheme.BORDER_STRONG);
            setToolTipText("Trocar o tom");
            addActionListener(e -> StudioPopover.toggle(
                    this, new CircleOfFifthsPanel(controller), StudioPopover.Align.LEFT, null));
            sync();
        }

        private void sync() {
            setText("Tom de " + NoteName.format(controller.getKeyPc(), controller.getAccidentalMode()));
        }

        @Override
        public void addNotify() {
            super.addNotify();
            controller.addStateListener(listener);
            sync();
        }

        @Override
        public void removeNotify() {
            controller.removeStateListener(listener);
            super.removeNotify();
        }
    }

    // --- Info Popover ---

    /** "i" button that explains a screen: goal, three steps and a tip. */
    public static JButton infoButton(Supplier<ModeId> mode) {
        RoundedButton b = new RoundedButton(StudioIcons.info(StudioTheme.MUTED));
        b.setToolTipText("Como usar esta tela");
        b.setFilled(false);
        b.setBackground(StudioTheme.ACCENT);
        b.setBorder(BorderFactory.createEmptyBorder());
        b.setPreferredSize(new Dimension(StudioTheme.CONTROL_HEIGHT, StudioTheme.CONTROL_HEIGHT));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                b.setFilled(true);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                b.setFilled(false);
            }
        });
        b.addActionListener(e -> {
            ModeId m = mode.get();
            StudioPopover.toggle(b, infoPanel(m.guideGoal(), m.guideSteps(), m.guideTip()), StudioPopover.Align.LEFT, null);
        });
        return b;
    }

    /** Content of the info popover, reusable for other explanations. */
    public static JPanel infoPanel(String goal, List<String> steps, String tip) {
        final int width = 300;
        JPanel body = popoverBody();
        body.add(wrappedText(goal, StudioTheme.FONT_TITLE, StudioTheme.FG, width));
        int number = 1;
        for (String step : steps) {
            body.add(gap(10));
            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setBackground(StudioTheme.CARD);
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            JLabel n = plainLabel(String.valueOf(number++), StudioTheme.FONT_UI_BOLD, StudioTheme.MUTED);
            n.setPreferredSize(new Dimension(12, n.getPreferredSize().height));
            n.setVerticalAlignment(SwingConstants.TOP);
            row.add(n, BorderLayout.WEST);
            row.add(wrappedText(step, StudioTheme.FONT_UI, StudioTheme.FG, width - 22), BorderLayout.CENTER);
            body.add(row);
        }
        if (tip != null && !tip.isBlank()) {
            body.add(gap(14));
            body.add(wrappedText(tip, StudioTheme.FONT_UI_SM, StudioTheme.MUTED, width));
        }
        return body;
    }

    /** Vertical card-coloured panel with the padding every popover uses. */
    static JPanel popoverBody() {
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(StudioTheme.CARD);
        body.setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));
        return body;
    }

    /** Blends the scrollbar of a card-coloured list or panel with the card. */
    static void onCard(JScrollPane scroll) {
        scroll.getVerticalScrollBar().putClientProperty("FlatLaf.style", "track: " + StudioTheme.hex(StudioTheme.CARD)
                + "; hoverTrackColor: " + StudioTheme.hex(StudioTheme.CARD));
    }

    /** Vertical gap for {@link #popoverBody()}, aligned with its left-aligned rows. */
    static Component gap(int height) {
        JComponent strut = (JComponent) Box.createVerticalStrut(height);
        strut.setAlignmentX(Component.LEFT_ALIGNMENT);
        return strut;
    }

    /** Plain label: its text is never interpreted as HTML. */
    public static JLabel plainLabel(String text, Font font, Color color) {
        JLabel l = new JLabel();
        l.putClientProperty("html.disable", Boolean.TRUE);
        l.setText(text);
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    /** Plain text wrapped at {@code width} pixels, with the right preferred height. */
    public static JTextArea wrappedText(String text, Font font, Color color, int width) {
        JTextArea area = new JTextArea(text);
        area.setFont(font);
        area.setForeground(color);
        area.setOpaque(false);
        area.setEditable(false);
        area.setFocusable(false);
        area.setCursor(Cursor.getDefaultCursor());
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(BorderFactory.createEmptyBorder());
        area.setMargin(new Insets(0, 0, 0, 0));
        area.setAlignmentX(Component.LEFT_ALIGNMENT);
        area.setSize(width, Short.MAX_VALUE);
        Dimension d = new Dimension(width, area.getPreferredSize().height);
        area.setPreferredSize(d);
        area.setMaximumSize(new Dimension(Integer.MAX_VALUE, d.height));
        return area;
    }

    // --- Progress Marks ---

    /** Row of dots or dashes showing "value of total". */
    @SuppressWarnings("serial")
    public static final class ProgressMarks extends JComponent {
        private final boolean dashes;
        private int total;
        private int value;

        private ProgressMarks(int total, int value, boolean dashes) {
            this.dashes = dashes;
            setProgress(value, total);
        }

        public void setProgress(int value, int total) {
            this.total = Math.max(0, total);
            this.value = Math.max(0, Math.min(this.total, value));
            getAccessibleContext().setAccessibleName(this.value + " de " + this.total);
            revalidate();
            repaint();
        }

        public int getValue() {
            return value;
        }

        @Override
        public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new AccessibleJComponent() {
                    @Override
                    public AccessibleRole getAccessibleRole() {
                        return AccessibleRole.PROGRESS_BAR;
                    }
                };
            }
            return accessibleContext;
        }

        private int markWidth() {
            return dashes ? 10 : 8;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(Math.max(0, total * (markWidth() + 4) - 4), dashes ? 5 : 8);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int w = markWidth();
                int h = dashes ? 5 : 8;
                int y = (getHeight() - h) / 2;
                for (int i = 0; i < total; i++) {
                    g2.setColor(i < value ? StudioTheme.PRIMARY : StudioTheme.BORDER);
                    g2.fillRoundRect(i * (w + 4), y, w, h, h, h);
                }
            } finally {
                g2.dispose();
            }
        }
    }

    public static ProgressMarks progressDots(int value, int total) {
        return new ProgressMarks(total, value, false);
    }

    public static ProgressMarks progressDashes(int value, int total) {
        return new ProgressMarks(total, value, true);
    }

    // --- Rows ---

    /** Full-width button with a strong label at the left and quieter content at the right. */
    @SuppressWarnings("serial")
    private static class RowButton extends RoundedButton {
        private final JLabel title;
        private final JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        private boolean selected;

        private RowButton(String label, Icon icon, Runnable onClick) {
            setLayout(new GridBagLayout());
            title = plainLabel(label, StudioTheme.FONT_UI_BOLD, StudioTheme.FG);
            title.setIcon(icon);
            title.setIconTextGap(12);
            right.setOpaque(false);
            GridBagConstraints gc = new GridBagConstraints();
            gc.weightx = 1;
            gc.anchor = GridBagConstraints.WEST;
            gc.fill = GridBagConstraints.HORIZONTAL;
            add(title, gc);
            gc.weightx = 0;
            gc.anchor = GridBagConstraints.EAST;
            gc.fill = GridBagConstraints.NONE;
            add(right, gc);
            setBackground(StudioTheme.CARD);
            setBorder(BorderFactory.createEmptyBorder(4, 14, 4, 4));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            installHover(this, StudioTheme.CARD);
            setRowSelected(false);
            if (onClick != null) {
                addActionListener(e -> onClick.run());
            }
        }

        final void addRight(JComponent c) {
            right.add(c);
        }

        public void setRowSelected(boolean selected) {
            this.selected = selected;
            setOutlineColor(selected ? StudioTheme.FG : StudioTheme.BORDER);
            markSelected(this, selected);
        }

        public boolean isRowSelected() {
            return selected;
        }

        @Override
        public Dimension getPreferredSize() {
            if (isPreferredSizeSet()) {
                return super.getPreferredSize();
            }
            Dimension d = getLayout().preferredLayoutSize(this);
            return new Dimension(d.width, Math.max(40, d.height));
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    }

    /** "De memória ●●○ 2 de 3" row. The tooltip explains how to fulfil it. */
    @SuppressWarnings("serial")
    public static final class RequirementRow extends RowButton {
        private final String label;
        private final ProgressMarks marks;
        private final JLabel status = plainLabel("", StudioTheme.FONT_UI_SM, StudioTheme.MUTED);

        public RequirementRow(String label, int value, int total, String tooltip, Runnable onClick) {
            super(label, null, onClick);
            this.label = label;
            this.marks = progressDots(value, total);
            addRight(marks);
            addRight(status);
            setToolTipText(tooltip);
            setProgress(value, total);
        }

        public void setProgress(int value, int total) {
            marks.setProgress(value, total);
            status.setText(value >= total ? "Feito" : value + " de " + total);
            getAccessibleContext().setAccessibleName(label + ", " + status.getText());
        }

        public String statusText() {
            return status.getText();
        }
    }

    /** Playable example: play icon, name and a short caption. */
    @SuppressWarnings("serial")
    public static final class ExampleRow extends RowButton {
        public ExampleRow(String label, String caption, Runnable onPlay) {
            super(label, StudioIcons.play(StudioTheme.FG), onPlay);
            addRight(plainLabel(caption == null ? "" : caption, StudioTheme.FONT_UI_SM, StudioTheme.MUTED));
            getAccessibleContext().setAccessibleName(
                    "Ouvir " + label + (caption == null || caption.isBlank() ? "" : ", " + caption));
        }
    }

    public static RequirementRow requirementRow(String label, int value, int total, String tooltip, Runnable onClick) {
        return new RequirementRow(label, value, total, tooltip, onClick);
    }

    public static ExampleRow exampleRow(String label, String caption, Runnable onPlay) {
        return new ExampleRow(label, caption, onPlay);
    }
}
