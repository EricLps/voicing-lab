package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.audio.Timbre;
import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.NotationStyle;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.ToneRole;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.VoicingStyle;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;

/**
 * Reusable flat matte UI widgets, safe chord HTML formatter, popups, and inline study guide dialog.
 */
public final class StudioComponents {

    private static final String TOGGLE_PROP = "voicinglab.toggleOn";
    private static final String[] PREFERRED_STYLES = {
            "Nenhum", "Pop", "Worship", "Gospel", "Neo-Soul", "Lo-Fi",
            "Jazz", "Bossa", "MPB", "Blues", "Balada", "Trilha"
    };

    private StudioComponents() {
    }

    // --- Flat Matte Buttons ---

    public static JButton primaryButton(String text, Icon icon) {
        JButton btn = new JButton(text, icon);
        btn.setFont(StudioTheme.FONT_UI_BOLD);
        btn.setForeground(StudioTheme.PRIMARY_FG);
        btn.setBackground(StudioTheme.PRIMARY);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.PRIMARY, 1),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)
        ));
        btn.setIconTextGap(6);
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (btn.isEnabled()) {
                    btn.setBackground(StudioTheme.PRIMARY_HOVER);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                btn.setBackground(StudioTheme.PRIMARY);
            }
        });
        return btn;
    }

    public static JButton studioButton(String text, Icon icon) {
        JButton btn = new JButton(text, icon);
        btn.setFont(StudioTheme.FONT_UI);
        btn.setForeground(StudioTheme.FG);
        btn.setBackground(StudioTheme.CARD);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(5, 10, 5, 10)
        ));
        btn.setIconTextGap(6);
        btn.putClientProperty(TOGGLE_PROP, Boolean.FALSE);
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (!btn.isEnabled()) {
                    return;
                }
                boolean on = Boolean.TRUE.equals(btn.getClientProperty(TOGGLE_PROP));
                btn.setBackground(on ? StudioTheme.blend(StudioTheme.PRIMARY, StudioTheme.FG, 0.08f) : StudioTheme.ACCENT);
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
        JButton btn = new JButton(text, icon);
        btn.setFont(StudioTheme.FONT_UI);
        btn.setForeground(StudioTheme.MUTED);
        btn.setBackground(StudioTheme.CONTENT);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
        btn.setIconTextGap(6);
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (btn.isEnabled()) {
                    btn.setOpaque(true);
                    btn.setContentAreaFilled(true);
                    btn.setBackground(StudioTheme.ACCENT);
                    btn.setForeground(StudioTheme.FG);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                btn.setOpaque(false);
                btn.setContentAreaFilled(false);
                btn.setForeground(StudioTheme.MUTED);
            }
        });
        return btn;
    }

    public static JButton iconButton(Icon icon, String tooltip) {
        JButton btn = new JButton(icon);
        btn.setToolTipText(tooltip);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setBackground(StudioTheme.SIDEBAR);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER, 1));
        btn.setPreferredSize(new Dimension(32, 30));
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
                    btn.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1));
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                boolean on = Boolean.TRUE.equals(btn.getClientProperty(TOGGLE_PROP));
                if (!on) {
                    btn.setBackground(StudioTheme.SIDEBAR);
                    btn.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER, 1));
                }
            }
        });
        return btn;
    }

    public static void setToggleOn(JButton button, boolean active) {
        button.putClientProperty(TOGGLE_PROP, Boolean.valueOf(active));
        applyToggleVisuals(button, active);
    }

    private static void applyToggleVisuals(JButton button, boolean active) {
        if (active) {
            button.setBackground(StudioTheme.surfaceTint(hasText(button) ? StudioTheme.CARD : StudioTheme.SIDEBAR, StudioTheme.PRIMARY, 0.24f));
            button.setForeground(StudioTheme.FG);
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.PRIMARY, 1),
                    hasText(button) ? BorderFactory.createEmptyBorder(5, 10, 5, 10) : BorderFactory.createEmptyBorder(0, 0, 0, 0)
            ));
        } else {
            button.setBackground(hasText(button) ? StudioTheme.CARD : StudioTheme.SIDEBAR);
            button.setForeground(StudioTheme.FG);
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                    hasText(button) ? BorderFactory.createEmptyBorder(5, 10, 5, 10) : BorderFactory.createEmptyBorder(0, 0, 0, 0)
            ));
        }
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
    public static final class SegmentedGroup extends JPanel {
        private final JButton[] buttons;
        private int activeIndex;

        public SegmentedGroup(List<String> labels, int activeIdx, IntConsumer onSelect) {
            Objects.requireNonNull(labels, "labels");
            setLayout(new GridLayout(1, labels.size(), 2, 0));
            setBackground(StudioTheme.BG);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(2, 2, 2, 2)
            ));
            this.buttons = new JButton[labels.size()];
            this.activeIndex = clampIndex(activeIdx, labels.size());

            for (int i = 0; i < labels.size(); i++) {
                final int idx = i;
                JButton b = new JButton(labels.get(i));
                b.setFont(StudioTheme.FONT_UI_SM);
                b.setFocusPainted(false);
                b.setOpaque(true);
                b.setContentAreaFilled(true);
                b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                b.setBorder(BorderFactory.createEmptyBorder(4, 9, 4, 9));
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
                JButton b = buttons[i];
                if (active) {
                    b.setBackground(StudioTheme.ACCENT);
                    b.setForeground(StudioTheme.FG);
                    b.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                            BorderFactory.createEmptyBorder(3, 8, 3, 8)
                    ));
                } else {
                    b.setBackground(StudioTheme.BG);
                    b.setForeground(StudioTheme.MUTED);
                    b.setBorder(BorderFactory.createEmptyBorder(4, 9, 4, 9));
                }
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

        StringBuilder html = new StringBuilder(160);
        html.append("<html><span style='font-weight:bold;color:#F3F4F6;font-size:")
                .append(safeRootPx)
                .append("px;'>")
                .append(root)
                .append("</span>");
        if (!quality.isEmpty()) {
            html.append("<span style='font-weight:normal;color:#D1D5DB;font-size:")
                    .append(safeQualityPx)
                    .append("px;'>")
                    .append(quality)
                    .append("</span>");
        }
        if (!bass.isEmpty()) {
            html.append("<span style='font-weight:normal;color:#9CA3AF;font-size:")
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
        JPanel card = new JPanel(new BorderLayout(0, 8));
        card.setBackground(StudioTheme.CARD);
        Color borderAccent = accent == null ? StudioTheme.BORDER : accent;
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, accent == null ? 0 : 2, 0, 0, borderAccent),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                        BorderFactory.createEmptyBorder(12, 14, 12, 14)
                )
        ));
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

    // --- Circle of Fifths Popup ---

    @SuppressWarnings("serial")
    public static final class CircleOfFifthsPopup extends JPopupMenu {
        private final AppController controller;
        private final WheelCanvas wheel;
        private final SegmentedGroup accToggle;

        public CircleOfFifthsPopup(AppController controller) {
            this.controller = Objects.requireNonNull(controller, "controller");
            setBackground(StudioTheme.CARD);
            setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1));
            setLayout(new BorderLayout(0, 8));

            JPanel header = new JPanel(new BorderLayout(8, 0));
            header.setBackground(StudioTheme.CARD);
            header.setBorder(BorderFactory.createEmptyBorder(10, 12, 0, 12));
            JLabel title = new JLabel("Ciclo de Quintas");
            title.setFont(StudioTheme.FONT_UI_BOLD);
            title.setForeground(StudioTheme.FG);
            header.add(title, BorderLayout.WEST);

            accToggle = segmentedGroup(
                    List.of("b", "#"),
                    controller.getAccidentalMode() == AccidentalMode.SHARP ? 1 : 0,
                    idx -> {
                        controller.setAccidentalMode(idx == 1 ? AccidentalMode.SHARP : AccidentalMode.FLAT);
                        wheelRepaint();
                    }
            );
            header.add(accToggle, BorderLayout.EAST);
            add(header, BorderLayout.NORTH);

            wheel = new WheelCanvas(controller, this);
            add(wheel, BorderLayout.CENTER);

            JLabel hint = new JLabel("Clique em um tom para transpor", SwingConstants.CENTER);
            hint.setFont(StudioTheme.FONT_UI_SM);
            hint.setForeground(StudioTheme.MUTED);
            hint.setBorder(BorderFactory.createEmptyBorder(0, 12, 10, 12));
            add(hint, BorderLayout.SOUTH);
        }

        public void refreshFromController() {
            accToggle.setActiveIndex(controller.getAccidentalMode() == AccidentalMode.SHARP ? 1 : 0);
            wheel.repaint();
        }

        private void wheelRepaint() {
            wheel.repaint();
        }

        @SuppressWarnings("serial")
        private static final class WheelCanvas extends JComponent {
            private static final int SIZE = 248;
            private static final double OUTER_R = 112.0;
            private static final double INNER_R = 46.0;
            private static final double LABEL_R = 79.0;

            private final AppController controller;
            private final JPopupMenu owner;
            private final Font wedgeFont = StudioTheme.FONT_UI_BOLD;
            private final Font centerFont = StudioTheme.FONT_CHORD_MD;
            private int hoveredIdx = -1;

            private int lastW = -1;
            private int lastH = -1;
            private double centerX;
            private double centerY;
            private Ellipse2D.Double outerCircle;
            private Ellipse2D.Double innerCircle;
            private final Arc2D.Double[] wedges = new Arc2D.Double[12];
            private final double[] labelX = new double[12];
            private final double[] labelY = new double[12];

            private WheelCanvas(AppController controller, JPopupMenu owner) {
                this.controller = controller;
                this.owner = owner;
                setPreferredSize(new Dimension(SIZE, SIZE));
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

                MouseAdapter adapter = new MouseAdapter() {
                    @Override
                    public void mouseMoved(MouseEvent e) {
                        int idx = hitTestWedge(e.getPoint());
                        if (idx != hoveredIdx) {
                            hoveredIdx = idx;
                            repaint();
                        }
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        if (hoveredIdx != -1) {
                            hoveredIdx = -1;
                            repaint();
                        }
                    }

                    @Override
                    public void mouseClicked(MouseEvent e) {
                        int idx = hitTestWedge(e.getPoint());
                        if (idx >= 0) {
                            int pc = NoteName.COF_ORDER[idx];
                            controller.setKeyPc(pc, true);
                            repaint();
                            owner.setVisible(false);
                        }
                    }
                };
                addMouseListener(adapter);
                addMouseMotionListener(adapter);
            }

            private int hitTestWedge(Point p) {
                double cx = getWidth() * 0.5;
                double cy = getHeight() * 0.5;
                double dx = p.x - cx;
                double dy = p.y - cy;
                double dist = Math.hypot(dx, dy);
                if (dist < INNER_R || dist > OUTER_R) {
                    return -1;
                }
                // Angle clockwise from 12 o'clock (-90 deg)
                double angle = Math.toDegrees(Math.atan2(dy, dx)) + 90.0 + 15.0;
                while (angle < 0.0) {
                    angle += 360.0;
                }
                while (angle >= 360.0) {
                    angle -= 360.0;
                }
                return Math.min(11, (int) (angle / 30.0));
            }

            private void ensureGeometry() {
                int w = getWidth();
                int h = getHeight();
                if (w == lastW && h == lastH && outerCircle != null) {
                    return;
                }
                lastW = w;
                lastH = h;
                centerX = w * 0.5;
                centerY = h * 0.5;
                outerCircle = new Ellipse2D.Double(centerX - OUTER_R, centerY - OUTER_R, OUTER_R * 2, OUTER_R * 2);
                innerCircle = new Ellipse2D.Double(centerX - INNER_R, centerY - INNER_R, INNER_R * 2, INNER_R * 2);
                for (int i = 0; i < 12; i++) {
                    double startDeg = 90.0 - i * 30.0 - 15.0;
                    wedges[i] = new Arc2D.Double(
                            centerX - OUTER_R, centerY - OUTER_R, OUTER_R * 2, OUTER_R * 2,
                            startDeg, 30.0, Arc2D.PIE
                    );
                    double rad = Math.toRadians(i * 30.0 - 90.0);
                    labelX[i] = centerX + Math.cos(rad) * LABEL_R;
                    labelY[i] = centerY + Math.sin(rad) * LABEL_R;
                }
            }

            @Override
            protected void paintComponent(Graphics g) {
                ensureGeometry();
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    StudioTheme.applyHints(g2);
                    int activePc = controller.getKeyPc();
                    AccidentalMode acc = controller.getAccidentalMode();

                    // Outer matte disk
                    g2.setColor(StudioTheme.BG);
                    g2.fill(outerCircle);

                    for (int i = 0; i < 12; i++) {
                        int pc = NoteName.COF_ORDER[i];
                        boolean active = pc == activePc;
                        boolean hovered = i == hoveredIdx;

                        Color fill;
                        if (active) {
                            fill = StudioTheme.PRIMARY;
                        } else if (hovered) {
                            fill = StudioTheme.ACCENT;
                        } else {
                            fill = (i % 2 == 0) ? StudioTheme.CARD : StudioTheme.SIDEBAR;
                        }

                        Arc2D.Double wedge = wedges[i];
                        g2.setColor(fill);
                        g2.fill(wedge);
                        g2.setColor(StudioTheme.BORDER);
                        g2.setStroke(StudioTheme.STROKE_1);
                        g2.draw(wedge);
                    }

                    // Inner cutout circle
                    g2.setColor(StudioTheme.CARD);
                    g2.fill(innerCircle);
                    g2.setColor(StudioTheme.BORDER_STRONG);
                    g2.setStroke(StudioTheme.STROKE_1);
                    g2.draw(innerCircle);

                    // Outer hairline ring
                    g2.draw(outerCircle);

                    // Wedge labels
                    g2.setFont(wedgeFont);
                    FontMetrics fm = g2.getFontMetrics();
                    for (int i = 0; i < 12; i++) {
                        int pc = NoteName.COF_ORDER[i];
                        String name = NoteName.format(pc, acc);
                        g2.setColor(pc == activePc ? StudioTheme.PRIMARY_FG : StudioTheme.FG);
                        int tx = (int) Math.round(labelX[i] - fm.stringWidth(name) * 0.5);
                        int ty = (int) Math.round(labelY[i] + (fm.getAscent() - fm.getDescent()) * 0.5);
                        g2.drawString(name, tx, ty);
                    }

                    // Active center key name
                    g2.setFont(centerFont);
                    FontMetrics cfm = g2.getFontMetrics();
                    String centerLabel = NoteName.format(activePc, acc);
                    g2.setColor(StudioTheme.FG);
                    g2.drawString(
                            centerLabel,
                            (int) Math.round(centerX - cfm.stringWidth(centerLabel) * 0.5),
                            (int) Math.round(centerY + (cfm.getAscent() - cfm.getDescent()) * 0.5)
                    );
                } finally {
                    g2.dispose();
                }
            }
        }
    }

    // --- Audio & Notation Popup ---

    @SuppressWarnings("serial")
    public static final class AudioNotationPopup extends JPopupMenu {
        private final AppController controller;
        private final SegmentedGroup timbreGroup;
        private final JSlider reverbSlider;
        private final JLabel reverbValueLabel;
        private final JLabel soundFontLabel;
        private final JButton clearSfButton;
        private final SegmentedGroup notationGroup;
        private final SegmentedGroup accidentalGroup;
        private final JComboBox<String> styleCombo;
        private final JCheckBox arpCheck;
        private boolean updating;

        public AudioNotationPopup(AppController controller, Component dialogParent) {
            this.controller = Objects.requireNonNull(controller, "controller");
            setBackground(StudioTheme.CARD);
            setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1));
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

            JPanel content = new JPanel();
            content.setBackground(StudioTheme.CARD);
            content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
            content.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
            content.setPreferredSize(new Dimension(320, 412));

            content.add(sectionLabel("TIMBRE"));
            content.add(Box.createVerticalStrut(4));
            timbreGroup = segmentedGroup(
                    List.of("Piano", "Rhodes", "Felt", "Pad"),
                    controller.getTimbre().ordinal(),
                    idx -> {
                        if (!updating) {
                            Timbre[] values = Timbre.values();
                            if (idx >= 0 && idx < values.length) {
                                controller.setTimbre(values[idx]);
                            }
                        }
                    }
            );
            alignLeft(timbreGroup);
            content.add(timbreGroup);
            content.add(Box.createVerticalStrut(12));

            // Reverb slider with live readout
            JPanel revRow = new JPanel(new BorderLayout(8, 0));
            revRow.setBackground(StudioTheme.CARD);
            revRow.add(sectionLabel("REVERB"), BorderLayout.WEST);
            reverbValueLabel = new JLabel(controller.getReverbPercent() + "%");
            reverbValueLabel.setFont(StudioTheme.FONT_MONO_BOLD);
            reverbValueLabel.setForeground(StudioTheme.FG);
            revRow.add(reverbValueLabel, BorderLayout.EAST);
            alignLeft(revRow);
            content.add(revRow);
            content.add(Box.createVerticalStrut(4));

            reverbSlider = new JSlider(AppState.MIN_REVERB_PERCENT, AppState.MAX_REVERB_PERCENT, controller.getReverbPercent());
            reverbSlider.setBackground(StudioTheme.CARD);
            reverbSlider.setFocusable(false);
            reverbSlider.addChangeListener(e -> {
                int val = reverbSlider.getValue();
                reverbValueLabel.setText(val + "%");
                if (!updating) {
                    if (reverbSlider.getValueIsAdjusting()) {
                        controller.setReverbPercentLive(val);
                    } else {
                        controller.setReverbPercent(val);
                    }
                }
            });
            alignLeft(reverbSlider);
            content.add(reverbSlider);
            content.add(Box.createVerticalStrut(12));

            // SoundFont loader
            content.add(sectionLabel("SOUNDFONT (.SF2 / .DLS)"));
            content.add(Box.createVerticalStrut(4));
            soundFontLabel = new JLabel(controller.getSoundFontDisplayName());
            soundFontLabel.putClientProperty("html.disable", Boolean.TRUE);
            soundFontLabel.setFont(StudioTheme.FONT_UI_SM);
            soundFontLabel.setForeground(StudioTheme.MUTED);
            alignLeft(soundFontLabel);
            content.add(soundFontLabel);
            content.add(Box.createVerticalStrut(6));

            JPanel sfBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            sfBtns.setBackground(StudioTheme.CARD);
            JButton loadSfButton = studioButton("Carregar...", StudioIcons.edit(StudioTheme.FG));
            loadSfButton.addActionListener(e -> chooseSoundFont(dialogParent));
            clearSfButton = studioButton("Limpar", StudioIcons.close(StudioTheme.MUTED));
            clearSfButton.addActionListener(e -> {
                controller.clearSoundFont();
                refreshFromController();
                controller.showToast("Sintetizador interno ativo.");
            });
            sfBtns.add(loadSfButton);
            sfBtns.add(clearSfButton);
            alignLeft(sfBtns);
            content.add(sfBtns);
            content.add(Box.createVerticalStrut(14));

            // Notation
            content.add(sectionLabel("CIFRAGEM"));
            content.add(Box.createVerticalStrut(4));
            notationGroup = segmentedGroup(
                    List.of("BR", "US", "Jazz"),
                    controller.getNotationStyle().ordinal(),
                    idx -> {
                        if (!updating) {
                            NotationStyle[] styles = NotationStyle.values();
                            if (idx >= 0 && idx < styles.length) {
                                controller.setNotationStyle(styles[idx]);
                            }
                        }
                    }
            );
            alignLeft(notationGroup);
            content.add(notationGroup);
            content.add(Box.createVerticalStrut(12));

            // Accidentals
            content.add(sectionLabel("ACIDENTES"));
            content.add(Box.createVerticalStrut(4));
            accidentalGroup = segmentedGroup(
                    List.of("b (Bemóis)", "# (Sustenidos)"),
                    controller.getAccidentalMode() == AccidentalMode.SHARP ? 1 : 0,
                    idx -> {
                        if (!updating) {
                            controller.setAccidentalMode(idx == 1 ? AccidentalMode.SHARP : AccidentalMode.FLAT);
                        }
                    }
            );
            alignLeft(accidentalGroup);
            content.add(accidentalGroup);
            content.add(Box.createVerticalStrut(12));

            // Preferred style
            content.add(sectionLabel("ESTILO PREFERIDO"));
            content.add(Box.createVerticalStrut(4));
            styleCombo = new JComboBox<>(PREFERRED_STYLES);
            styleCombo.setFont(StudioTheme.FONT_UI);
            styleCombo.setBackground(StudioTheme.BG);
            styleCombo.setForeground(StudioTheme.FG);
            styleCombo.setFocusable(false);
            styleCombo.setRenderer(new MatteListRenderer());
            styleCombo.addActionListener(e -> {
                if (!updating && styleCombo.getSelectedItem() instanceof String selected) {
                    controller.setPreferredStyle(selected);
                }
            });
            alignLeft(styleCombo);
            content.add(styleCombo);
            content.add(Box.createVerticalStrut(12));

            // Arpeggio + Test button
            JPanel bottomRow = new JPanel(new BorderLayout(8, 0));
            bottomRow.setBackground(StudioTheme.CARD);
            arpCheck = new JCheckBox("Arpejo suave", controller.isArpeggio());
            arpCheck.setFont(StudioTheme.FONT_UI);
            arpCheck.setForeground(StudioTheme.FG);
            arpCheck.setBackground(StudioTheme.CARD);
            arpCheck.setFocusPainted(false);
            arpCheck.addActionListener(e -> {
                if (!updating) {
                    controller.setArpeggio(arpCheck.isSelected());
                }
            });
            JButton testBtn = primaryButton("Testar", StudioIcons.play(StudioTheme.PRIMARY_FG));
            testBtn.addActionListener(e -> {
                var chord = VoicingEngine.applyVoicing(
                        controller.getKeyPc(),
                        ChordQuality.MAJ9,
                        VoicingStyle.ABERTO,
                        controller.getAccidentalMode(),
                        controller.getNotationStyle(),
                        "I",
                        null
                );
                controller.playChord(chord);
            });
            bottomRow.add(arpCheck, BorderLayout.WEST);
            bottomRow.add(testBtn, BorderLayout.EAST);
            alignLeft(bottomRow);
            content.add(bottomRow);

            add(content);
            refreshFromController();
        }

        private void chooseSoundFont(Component parent) {
            setVisible(false);
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Selecionar SoundFont (.sf2 ou .dls)");
            chooser.setFileFilter(new FileNameExtensionFilter("SoundFont (*.sf2, *.dls)", "sf2", "dls"));
            chooser.setAcceptAllFileFilterUsed(false);
            int res = chooser.showOpenDialog(parent);
            if (res == JFileChooser.APPROVE_OPTION && chooser.getSelectedFile() != null) {
                Path path = chooser.getSelectedFile().toPath();
                soundFontLabel.setText("Carregando...");
                soundFontLabel.setForeground(StudioTheme.MUTED);
                clearSfButton.setEnabled(false);
                controller.loadSoundFontAsync(path, error -> {
                    refreshFromController();
                    if (error == null) {
                        controller.showToast("SoundFont carregado: " + controller.getSoundFontDisplayName());
                    } else {
                        JOptionPane.showMessageDialog(
                                parent,
                                "Não foi possível carregar o SoundFont:\n" + error,
                                "Erro ao carregar SoundFont",
                                JOptionPane.ERROR_MESSAGE
                        );
                    }
                });
            }
        }

        public void refreshFromController() {
            updating = true;
            try {
                timbreGroup.setActiveIndex(controller.getTimbre().ordinal());
                int rev = controller.getReverbPercent();
                reverbSlider.setValue(rev);
                reverbValueLabel.setText(rev + "%");
                soundFontLabel.setText(controller.getSoundFontDisplayName());
                soundFontLabel.setForeground(controller.isSoundFontLoaded() ? StudioTheme.SUCCESS : StudioTheme.MUTED);
                clearSfButton.setEnabled(controller.isSoundFontLoaded());
                notationGroup.setActiveIndex(controller.getNotationStyle().ordinal());
                accidentalGroup.setActiveIndex(controller.getAccidentalMode() == AccidentalMode.SHARP ? 1 : 0);
                styleCombo.setSelectedItem(controller.getPreferredStyle());
                arpCheck.setSelected(controller.isArpeggio());
            } finally {
                updating = false;
            }
        }

        private static JLabel sectionLabel(String text) {
            JLabel l = new JLabel(text);
            l.setFont(StudioTheme.FONT_UI_SM);
            l.setForeground(StudioTheme.MUTED);
            alignLeft(l);
            return l;
        }

        private static void alignLeft(JComponent c) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            Dimension pref = c.getPreferredSize();
            c.setMaximumSize(new Dimension(Integer.MAX_VALUE, pref.height));
        }

        @SuppressWarnings("serial")
        private static final class MatteListRenderer extends DefaultListCellRenderer {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus
            ) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                setFont(StudioTheme.FONT_UI);
                setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
                if (isSelected) {
                    setBackground(StudioTheme.ACCENT);
                    setForeground(StudioTheme.FG);
                } else {
                    setBackground(StudioTheme.CARD);
                    setForeground(StudioTheme.FG);
                }
                return this;
            }
        }
    }

    // --- Guide Dialog (Non-blocking 3 tabs) ---

    @SuppressWarnings("serial")
    public static final class GuideDialog extends JDialog {
        private final AppController controller;
        private final JTabbedPane tabs;
        private final JPanel currentModePanel;

        public GuideDialog(Window owner, AppController controller) {
            super(owner, "Guia do Voicing Lab", ModalityType.MODELESS);
            this.controller = Objects.requireNonNull(controller, "controller");
            setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
            setSize(new Dimension(620, 480));
            setMinimumSize(new Dimension(520, 380));
            getContentPane().setBackground(StudioTheme.CONTENT);
            setLayout(new BorderLayout());

            tabs = new JTabbedPane();
            tabs.setFont(StudioTheme.FONT_UI_BOLD);
            tabs.setBackground(StudioTheme.CARD);
            tabs.setForeground(StudioTheme.FG);

            currentModePanel = new JPanel(new BorderLayout());
            currentModePanel.setBackground(StudioTheme.CONTENT);
            tabs.addTab("Modo Atual", wrapScroll(currentModePanel));
            tabs.addTab("Todos os Modos", wrapScroll(buildAllModesPanel()));
            tabs.addTab("Cores & Atalhos", wrapScroll(buildColorsAndShortcutsPanel()));

            add(tabs, BorderLayout.CENTER);
            refreshCurrentMode();
            setLocationRelativeTo(owner);
        }

        public void showForTab(int tabIndex) {
            refreshCurrentMode();
            int safe = Math.max(0, Math.min(tabs.getTabCount() - 1, tabIndex));
            tabs.setSelectedIndex(safe);
            setVisible(true);
            toFront();
        }

        public void refreshCurrentMode() {
            currentModePanel.removeAll();
            ModeId mode = controller.getCurrentMode();

            JPanel body = new JPanel();
            body.setBackground(StudioTheme.CONTENT);
            body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
            body.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

            JLabel title = new JLabel(mode.label(), StudioIcons.forMode(mode, 20, StudioTheme.PRIMARY), SwingConstants.LEFT);
            title.setFont(StudioTheme.FONT_CHORD_MD);
            title.setForeground(StudioTheme.FG);
            title.setIconTextGap(10);
            title.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(title);
            body.add(Box.createVerticalStrut(10));

            JPanel goalCard = sectionCard("OBJETIVO", StudioTheme.PRIMARY);
            JLabel goalText = new JLabel("<html><body style='width:500px'>" + escapeHtml(mode.guideGoal()) + "</body></html>");
            goalText.setFont(StudioTheme.FONT_UI);
            goalText.setForeground(StudioTheme.FG);
            goalCard.add(goalText, BorderLayout.CENTER);
            goalCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(goalCard);
            body.add(Box.createVerticalStrut(12));

            JPanel stepsCard = sectionCard("COMO ESTUDAR", StudioTheme.SUCCESS);
            JPanel stepsList = new JPanel();
            stepsList.setBackground(StudioTheme.CARD);
            stepsList.setLayout(new BoxLayout(stepsList, BoxLayout.Y_AXIS));
            int num = 1;
            for (String step : mode.guideSteps()) {
                JLabel s = new JLabel("<html><body style='width:500px'><b>" + num + ".</b> " + escapeHtml(step) + "</body></html>");
                s.setFont(StudioTheme.FONT_UI);
                s.setForeground(StudioTheme.FG);
                s.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
                stepsList.add(s);
                num++;
            }
            stepsCard.add(stepsList, BorderLayout.CENTER);
            stepsCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(stepsCard);
            body.add(Box.createVerticalStrut(12));

            JPanel tipCard = sectionCard("DICA PRÁTICA", StudioTheme.WARNING);
            JLabel tipText = new JLabel("<html><body style='width:500px'>" + escapeHtml(mode.guideTip()) + "</body></html>");
            tipText.setFont(StudioTheme.FONT_UI);
            tipText.setForeground(StudioTheme.FG);
            tipCard.add(tipText, BorderLayout.CENTER);
            tipCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(tipCard);

            currentModePanel.add(body, BorderLayout.NORTH);
            currentModePanel.revalidate();
            currentModePanel.repaint();
        }

        private JPanel buildAllModesPanel() {
            JPanel list = new JPanel();
            list.setBackground(StudioTheme.CONTENT);
            list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
            list.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            for (ModeId mode : ModeId.values()) {
                JPanel row = new JPanel(new BorderLayout(12, 0));
                row.setBackground(StudioTheme.CARD);
                row.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                        BorderFactory.createEmptyBorder(10, 12, 10, 12)
                ));
                JLabel icon = new JLabel(StudioIcons.forMode(mode, 18, StudioTheme.PRIMARY));
                row.add(icon, BorderLayout.WEST);

                JPanel text = new JPanel(new BorderLayout(0, 2));
                text.setBackground(StudioTheme.CARD);
                JLabel name = new JLabel(mode.label());
                name.setFont(StudioTheme.FONT_UI_BOLD);
                name.setForeground(StudioTheme.FG);
                JLabel desc = new JLabel("<html><body style='width:340px'>" + escapeHtml(mode.guideGoal()) + "</body></html>");
                desc.setFont(StudioTheme.FONT_UI_SM);
                desc.setForeground(StudioTheme.MUTED);
                text.add(name, BorderLayout.NORTH);
                text.add(desc, BorderLayout.CENTER);
                row.add(text, BorderLayout.CENTER);

                JButton openBtn = studioButton("Abrir", StudioIcons.arrowUR(StudioTheme.FG));
                openBtn.addActionListener(e -> {
                    controller.switchMode(mode);
                    setVisible(false);
                });
                row.add(openBtn, BorderLayout.EAST);
                row.setAlignmentX(Component.LEFT_ALIGNMENT);
                list.add(row);
                list.add(Box.createVerticalStrut(6));
            }
            return list;
        }

        private JPanel buildColorsAndShortcutsPanel() {
            JPanel body = new JPanel();
            body.setBackground(StudioTheme.CONTENT);
            body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
            body.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JPanel colorsCard = sectionCard("CORES DAS TECLAS (LIGHT GUIDE)", StudioTheme.CHART3);
            JPanel colorGrid = new JPanel(new GridLayout(0, 2, 10, 8));
            colorGrid.setBackground(StudioTheme.CARD);
            for (ToneRole role : ToneRole.values()) {
                colorGrid.add(colorLegendRow(StudioTheme.colorForRole(role), role.label()));
            }
            colorGrid.add(dualLegendRow(StudioTheme.WARNING, StudioTheme.PRIMARY, "Nota âncora + mão (Condução)"));
            colorGrid.add(colorLegendRow(StudioTheme.WARNING, "Ponto âmbar: próximo acorde (Metrônomo)"));
            colorsCard.add(colorGrid, BorderLayout.CENTER);
            colorsCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(colorsCard);
            body.add(Box.createVerticalStrut(12));

            JPanel shortcutsCard = sectionCard("ATALHOS DE TECLADO", StudioTheme.PRIMARY);
            JPanel grid = new JPanel(new GridBagLayout());
            grid.setBackground(StudioTheme.CARD);
            String[][] rows = {
                    {"Cima / Baixo", "Transpor tom (+1 / -1 semitom)"},
                    {"Esc", "Sair do modo Zen, fechar popups ou parar áudio"},
                    {"Z .. M (com S,D,G,H,J)", "Oitava grave no teclado do PC (C3 - B3)"},
                    {"Q .. U (com 2,3,5,6,7)", "Oitava média no teclado do PC (C4 - B4)"}
            };
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(4, 0, 4, 14);
            gc.anchor = GridBagConstraints.WEST;
            for (int i = 0; i < rows.length; i++) {
                gc.gridx = 0;
                gc.gridy = i;
                gc.weightx = 0;
                JLabel keyLbl = new JLabel(rows[i][0]);
                keyLbl.setFont(StudioTheme.FONT_MONO_BOLD);
                keyLbl.setForeground(StudioTheme.FG);
                keyLbl.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                        BorderFactory.createEmptyBorder(2, 6, 2, 6)
                ));
                grid.add(keyLbl, gc);

                gc.gridx = 1;
                gc.weightx = 1;
                JLabel desc = new JLabel(rows[i][1]);
                desc.setFont(StudioTheme.FONT_UI);
                desc.setForeground(StudioTheme.MUTED);
                grid.add(desc, gc);
            }
            shortcutsCard.add(grid, BorderLayout.CENTER);
            shortcutsCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(shortcutsCard);

            return body;
        }

        private static JPanel colorLegendRow(Color color, String label) {
            JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            row.setBackground(StudioTheme.CARD);
            JPanel dot = new JPanel();
            dot.setBackground(color);
            dot.setPreferredSize(new Dimension(12, 12));
            dot.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1));
            JLabel lbl = new JLabel(label);
            lbl.setFont(StudioTheme.FONT_UI_SM);
            lbl.setForeground(StudioTheme.FG);
            row.add(dot);
            row.add(lbl);
            return row;
        }

        private static JPanel dualLegendRow(Color left, Color right, String label) {
            JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            row.setBackground(StudioTheme.CARD);
            row.add(buildDualSwatch(left, right));
            JLabel lbl = new JLabel(label);
            lbl.setFont(StudioTheme.FONT_UI_SM);
            lbl.setForeground(StudioTheme.FG);
            row.add(lbl);
            return row;
        }

        private static JScrollPane wrapScroll(JComponent content) {
            JScrollPane sp = new JScrollPane(content);
            sp.setBorder(BorderFactory.createEmptyBorder());
            sp.getViewport().setBackground(StudioTheme.CONTENT);
            sp.getVerticalScrollBar().setUnitIncrement(16);
            sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            return sp;
        }
    }
}
