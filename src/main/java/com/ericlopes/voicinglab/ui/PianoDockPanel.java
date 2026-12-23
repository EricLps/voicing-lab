package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordTone;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.ToneRole;
import com.ericlopes.voicinglab.theory.VoicedChord;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Permanent bottom Light Guide piano dock (F2=41 .. E5=76) with dual-color split key support,
 * cached geometry arrays, mode-aware legends, and click/drag glissando interaction.
 */
@SuppressWarnings("serial")
public final class PianoDockPanel extends JPanel {

    public static final int MIN_MIDI = NoteName.PIANO_MIN; // 41 (F2)
    public static final int MAX_MIDI = NoteName.PIANO_MAX; // 76 (E5)
    public static final int KEY_COUNT = MAX_MIDI - MIN_MIDI + 1; // 36
    public static final int WHITE_KEY_COUNT = 21;

    private static final int HEADER_HEIGHT = 38;
    private static final int KEYBOARD_HEIGHT = 132;
    private static final int LED_BAR_HEIGHT = 6;
    private static final int TOP_PAD = 5;

    private static final boolean[] IS_BLACK = new boolean[KEY_COUNT];
    private static final int[] WHITE_MIDIS = new int[WHITE_KEY_COUNT];
    private static final int[] BLACK_MIDIS = new int[KEY_COUNT - WHITE_KEY_COUNT];

    static {
        int wIdx = 0;
        int bIdx = 0;
        for (int m = MIN_MIDI; m <= MAX_MIDI; m++) {
            int k = m - MIN_MIDI;
            boolean black = NoteName.isBlack(m);
            IS_BLACK[k] = black;
            if (black) {
                BLACK_MIDIS[bIdx++] = m;
            } else {
                WHITE_MIDIS[wIdx++] = m;
            }
        }
    }

    /**
     * Color assignment for a single piano key. When {@code secondary} is non-null,
     * both the top Light Guide LED bar and the key body are painted with a crisp 50/50 vertical split.
     */
    public record KeyColor(Color primary, Color secondary) {
        public KeyColor(Color solid) {
            this(solid, null);
        }
    }

    private final JButton collapseBtn;
    private final JLabel readoutLabel;
    private final JPanel legendPanel;
    private final JButton notesToggleBtn;
    private final JButton qwertyToggleBtn;
    private final KeyboardCanvas canvas;

    private boolean collapsed;
    private boolean showNotes = true;
    private boolean showQwerty = true;
    private AccidentalMode accidentalMode = AccidentalMode.FLAT;
    private String legendMode = "roles";

    private Consumer<Boolean> onNotesToggle;
    private Consumer<Boolean> onQwertyToggle;
    private IntConsumer onKeyPressed;
    private IntConsumer onKeyReleased;

    public PianoDockPanel() {
        super(new BorderLayout());
        setBackground(StudioTheme.SIDEBAR);
        setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, StudioTheme.BORDER));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setBackground(StudioTheme.SIDEBAR);
        header.setPreferredSize(new Dimension(0, HEADER_HEIGHT));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, StudioTheme.BORDER),
                BorderFactory.createEmptyBorder(0, 10, 0, 10)
        ));

        // Left: Collapse + readout + range pill
        JPanel leftGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        leftGroup.setBackground(StudioTheme.SIDEBAR);

        collapseBtn = StudioComponents.studioButton("Teclado", StudioIcons.chevD(StudioTheme.MUTED));
        collapseBtn.setFont(StudioTheme.FONT_UI_SM);
        collapseBtn.setBorder(BorderFactory.createEmptyBorder(3, 9, 3, 9));
        collapseBtn.addActionListener(e -> setCollapsed(!collapsed));
        leftGroup.add(collapseBtn);

        JLabel rangeBadge = new JLabel("F2-E5");
        rangeBadge.setFont(StudioTheme.FONT_MONO);
        rangeBadge.setForeground(StudioTheme.MUTED);
        rangeBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(2, 6, 2, 6)
        ));
        leftGroup.add(rangeBadge);

        readoutLabel = new JLabel("Pronto para tocar");
        readoutLabel.setFont(StudioTheme.FONT_UI_SM);
        readoutLabel.setForeground(StudioTheme.FG);
        leftGroup.add(readoutLabel);

        header.add(leftGroup, BorderLayout.WEST);

        // Center: Mode-aware legend
        legendPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 7));
        legendPanel.setBackground(StudioTheme.SIDEBAR);
        header.add(legendPanel, BorderLayout.CENTER);

        // Right: Notas + Teclas PC toggles
        JPanel rightGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        rightGroup.setBackground(StudioTheme.SIDEBAR);

        notesToggleBtn = StudioComponents.studioButton("Notas", StudioIcons.eye(StudioTheme.FG));
        notesToggleBtn.setFont(StudioTheme.FONT_UI_SM);
        StudioComponents.setToggleOn(notesToggleBtn, showNotes);
        compactToggleBorder(notesToggleBtn);
        notesToggleBtn.addActionListener(e -> {
            setShowNotes(!showNotes);
            if (onNotesToggle != null) {
                onNotesToggle.accept(showNotes);
            }
        });

        qwertyToggleBtn = StudioComponents.studioButton("Teclas PC", null);
        qwertyToggleBtn.setFont(StudioTheme.FONT_UI_SM);
        StudioComponents.setToggleOn(qwertyToggleBtn, showQwerty);
        compactToggleBorder(qwertyToggleBtn);
        qwertyToggleBtn.addActionListener(e -> {
            setShowQwerty(!showQwerty);
            if (onQwertyToggle != null) {
                onQwertyToggle.accept(showQwerty);
            }
        });

        rightGroup.add(notesToggleBtn);
        rightGroup.add(qwertyToggleBtn);
        header.add(rightGroup, BorderLayout.EAST);

        add(header, BorderLayout.NORTH);

        canvas = new KeyboardCanvas();
        canvas.setPreferredSize(new Dimension(0, KEYBOARD_HEIGHT));
        add(canvas, BorderLayout.CENTER);

        rebuildLegend("roles");
    }

    public void setCallbacks(
            IntConsumer onKeyPressed,
            IntConsumer onKeyReleased,
            Consumer<Boolean> onNotesToggle,
            Consumer<Boolean> onQwertyToggle
    ) {
        this.onKeyPressed = onKeyPressed;
        this.onKeyReleased = onKeyReleased;
        this.onNotesToggle = onNotesToggle;
        this.onQwertyToggle = onQwertyToggle;
        canvas.setListeners(onKeyPressed, onKeyReleased);
    }

    public void setAccidentalMode(AccidentalMode mode) {
        AccidentalMode safe = mode == null ? AccidentalMode.FLAT : mode;
        if (this.accidentalMode != safe) {
            this.accidentalMode = safe;
            canvas.setAccidentalMode(safe);
        }
    }

    public void setShowNotes(boolean show) {
        this.showNotes = show;
        notesToggleBtn.setIcon(show ? StudioIcons.eye(StudioTheme.FG) : StudioIcons.eyeOff(StudioTheme.MUTED));
        StudioComponents.setToggleOn(notesToggleBtn, show);
        compactToggleBorder(notesToggleBtn);
        canvas.setShowNotes(show);
    }

    public void setShowQwerty(boolean show) {
        this.showQwerty = show;
        StudioComponents.setToggleOn(qwertyToggleBtn, show);
        compactToggleBorder(qwertyToggleBtn);
        canvas.setShowQwerty(show);
    }

    public void setCollapsed(boolean collapsed) {
        if (this.collapsed == collapsed) {
            return;
        }
        this.collapsed = collapsed;
        canvas.setVisible(!collapsed);
        collapseBtn.setIcon(collapsed ? StudioIcons.chevU(StudioTheme.MUTED) : StudioIcons.chevD(StudioTheme.MUTED));
        revalidate();
        repaint();
    }

    public boolean isCollapsed() {
        return collapsed;
    }

    public void setPressedKey(int midi, boolean pressed) {
        canvas.setExternalPressed(midi, pressed);
    }

    public void clearPressedKeys() {
        canvas.clearExternalPressed();
    }

    public void setActiveChord(VoicedChord chord, String readout) {
        Map<Integer, KeyColor> map = chord == null ? Collections.emptyMap() : buildRoleColorMap(chord);
        setState(chord, readout, "roles", map, Collections.emptySet(), Collections.emptySet(), showQwerty);
    }

    public void setState(
            VoicedChord chord,
            String readout,
            String legendMode,
            Map<Integer, KeyColor> colorMap,
            Set<Integer> previewSet,
            Set<Integer> glowSet,
            boolean showQwerty
    ) {
        if (readout != null) {
            readoutLabel.setText(readout);
        } else if (chord != null) {
            readoutLabel.setText(chord.symbol() + "  ·  " + chord.formula());
        } else {
            readoutLabel.setText("Pronto para tocar");
        }

        String safeLegend = (legendMode == null || legendMode.isBlank()) ? "roles" : legendMode;
        if (!safeLegend.equals(this.legendMode)) {
            this.legendMode = safeLegend;
            rebuildLegend(safeLegend);
        }

        if (this.showQwerty != showQwerty) {
            setShowQwerty(showQwerty);
        }

        Map<Integer, KeyColor> effectiveColors = colorMap != null
                ? colorMap
                : (chord != null ? buildRoleColorMap(chord) : Collections.emptyMap());

        canvas.updateState(
                effectiveColors,
                previewSet != null ? previewSet : Collections.emptySet(),
                glowSet != null ? glowSet : Collections.emptySet()
        );
    }

    public static Map<Integer, KeyColor> buildRoleColorMap(VoicedChord chord) {
        if (chord == null) {
            return Collections.emptyMap();
        }
        Map<Integer, KeyColor> map = new HashMap<>(chord.tones().size() * 2);
        for (ChordTone tone : chord.tones()) {
            map.put(tone.midi(), new KeyColor(StudioTheme.colorForRole(tone.role()), null));
        }
        return map;
    }

    private void rebuildLegend(String mode) {
        legendPanel.removeAll();
        switch (mode) {
            case "vl" -> {
                legendPanel.add(legendItem(StudioTheme.WARNING, "Âncora"));
                legendPanel.add(legendItem(StudioTheme.PRIMARY, "Esq"));
                legendPanel.add(legendItem(StudioTheme.CHART3, "Dir"));
                legendPanel.add(dualLegendItem(StudioTheme.WARNING, StudioTheme.PRIMARY, "Misto"));
            }
            case "arp" -> {
                legendPanel.add(legendItem(StudioTheme.PRIMARY, "Mão Esq"));
                legendPanel.add(legendItem(StudioTheme.CHART3, "Mão Dir"));
                legendPanel.add(outlineLegendItem("Passo atual"));
            }
            case "ear" -> {
                legendPanel.add(legendItem(StudioTheme.PRIMARY, "Notas do desafio"));
                legendPanel.add(legendItem(StudioTheme.SUCCESS, "Acerto"));
                legendPanel.add(legendItem(StudioTheme.ERROR, "Erro"));
            }
            case "input" -> {
                legendPanel.add(legendItem(StudioTheme.PRIMARY, "Tecla ativa"));
                legendPanel.add(legendItem(StudioTheme.SUCCESS, "Acorde detectado"));
            }
            default -> {
                legendPanel.add(legendItem(StudioTheme.colorForRole(ToneRole.ROOT), "Tônica"));
                legendPanel.add(legendItem(StudioTheme.colorForRole(ToneRole.GUIDE), "3ª/7ª"));
                legendPanel.add(legendItem(StudioTheme.colorForRole(ToneRole.FIFTH), "5ª"));
                legendPanel.add(legendItem(StudioTheme.colorForRole(ToneRole.EXTENSION), "Cor"));
                legendPanel.add(dotLegendItem(StudioTheme.WARNING, "Próx"));
            }
        }
        legendPanel.revalidate();
        legendPanel.repaint();
    }

    private static JPanel legendItem(Color color, String label) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        p.setBackground(StudioTheme.SIDEBAR);
        JPanel sw = new JPanel();
        sw.setBackground(color);
        sw.setPreferredSize(new Dimension(10, 10));
        sw.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1));
        JLabel l = new JLabel(label);
        l.setFont(StudioTheme.FONT_UI_SM);
        l.setForeground(StudioTheme.MUTED);
        p.add(sw);
        p.add(l);
        return p;
    }

    private static JPanel dualLegendItem(Color c1, Color c2, String label) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        p.setBackground(StudioTheme.SIDEBAR);
        p.add(StudioComponents.buildDualSwatch(c1, c2));
        JLabel l = new JLabel(label);
        l.setFont(StudioTheme.FONT_UI_SM);
        l.setForeground(StudioTheme.MUTED);
        p.add(l);
        return p;
    }

    private static JPanel outlineLegendItem(String label) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        p.setBackground(StudioTheme.SIDEBAR);
        JPanel sw = new JPanel();
        sw.setBackground(StudioTheme.BG);
        sw.setPreferredSize(new Dimension(10, 10));
        sw.setBorder(BorderFactory.createLineBorder(StudioTheme.FG, 2));
        JLabel l = new JLabel(label);
        l.setFont(StudioTheme.FONT_UI_SM);
        l.setForeground(StudioTheme.MUTED);
        p.add(sw);
        p.add(l);
        return p;
    }

    private static JPanel dotLegendItem(Color color, String label) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        p.setBackground(StudioTheme.SIDEBAR);
        JPanel dot = new JPanel() {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(10, 10);
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    StudioTheme.applyHints(g2);
                    g2.setColor(color);
                    g2.fillOval(1, 1, 8, 8);
                } finally {
                    g2.dispose();
                }
            }
        };
        dot.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(StudioTheme.FONT_UI_SM);
        l.setForeground(StudioTheme.MUTED);
        p.add(dot);
        p.add(l);
        return p;
    }

    private static void compactToggleBorder(JButton btn) {
        if (btn instanceof StudioComponents.RoundedButton rb) {
            Color borderColor = Boolean.TRUE.equals(btn.getClientProperty("voicinglab.toggleOn"))
                    ? StudioTheme.PRIMARY
                    : StudioTheme.BORDER;
            rb.setOutlineColor(borderColor);
            rb.setBorder(BorderFactory.createEmptyBorder(3, 9, 3, 9));
        } else {
            Color borderColor = Boolean.TRUE.equals(btn.getClientProperty("voicinglab.toggleOn"))
                    ? StudioTheme.PRIMARY
                    : StudioTheme.BORDER;
            btn.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(borderColor, 1),
                    BorderFactory.createEmptyBorder(3, 8, 3, 8)
            ));
        }
    }

    // --- Interactive High-DPI Keyboard Canvas ---

    @SuppressWarnings("serial")
    private static final class KeyboardCanvas extends JPanel {
        private static final Color PILL_LIGHT_TEXT = new Color(0xF4F6FA);
        private static final Color PILL_LIGHT_MUTED = new Color(0xCBD5E1);
        private static final Color WHITE_KEY_TEXT = new Color(0x1E2430);
        private static final Color WHITE_KEY_CAP = new Color(0x64748B);
        private static final Color BLACK_KEY_TEXT = new Color(0xCBD5E1);
        private static final Color BLACK_KEY_CAP = new Color(0x94A3B8);

        private final KeyColor pressedDefault = new KeyColor(StudioTheme.PRIMARY, null);

        private final Rectangle2D.Double[] keyRects = new Rectangle2D.Double[KEY_COUNT];
        private final int[] keyX = new int[KEY_COUNT];
        private final int[] keyY = new int[KEY_COUNT];
        private final int[] keyW = new int[KEY_COUNT];
        private final int[] keyH = new int[KEY_COUNT];
        private final int[] ledX = new int[KEY_COUNT];
        private final int[] ledY = new int[KEY_COUNT];
        private final int[] ledW = new int[KEY_COUNT];
        private final int[] ledH = new int[KEY_COUNT];
        private final String[] flatLabels = new String[KEY_COUNT];
        private final String[] sharpLabels = new String[KEY_COUNT];
        private final String[] qwertyLabels = new String[KEY_COUNT];

        private final Map<Integer, KeyColor> colorMap = new HashMap<>();
        private final Set<Integer> previewSet = new HashSet<>();
        private final Set<Integer> glowSet = new HashSet<>();
        private final Set<Integer> externalPressed = new HashSet<>();

        private AccidentalMode accidentalMode = AccidentalMode.FLAT;
        private boolean showNotes = true;
        private boolean showQwerty = true;
        private int lastWidth = -1;
        private int lastHeight = -1;
        private int draggingMidi = -1;

        private IntConsumer onKeyPressed;
        private IntConsumer onKeyReleased;

        private KeyboardCanvas() {
            setBackground(StudioTheme.BG);
            setOpaque(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            for (int i = 0; i < KEY_COUNT; i++) {
                int midi = MIN_MIDI + i;
                keyRects[i] = new Rectangle2D.Double();
                flatLabels[i] = NoteName.format(midi, AccidentalMode.FLAT);
                sharpLabels[i] = NoteName.format(midi, AccidentalMode.SHARP);
                qwertyLabels[i] = AppController.MIDI_TO_QWERTY_LABEL.get(midi);
            }

            addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    recomputeGeometry();
                }
            });

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    int midi = hitTest(e.getX(), e.getY());
                    if (midi >= MIN_MIDI) {
                        draggingMidi = midi;
                        externalPressed.add(midi);
                        if (onKeyPressed != null) {
                            onKeyPressed.accept(midi);
                        }
                        repaintKey(midi);
                    }
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    int midi = hitTest(e.getX(), e.getY());
                    if (midi != draggingMidi) {
                        int prev = draggingMidi;
                        if (prev >= MIN_MIDI) {
                            externalPressed.remove(prev);
                            if (onKeyReleased != null) {
                                onKeyReleased.accept(prev);
                            }
                            repaintKey(prev);
                        }
                        draggingMidi = midi;
                        if (midi >= MIN_MIDI) {
                            externalPressed.add(midi);
                            if (onKeyPressed != null) {
                                onKeyPressed.accept(midi);
                            }
                            repaintKey(midi);
                        }
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (draggingMidi >= MIN_MIDI) {
                        int released = draggingMidi;
                        draggingMidi = -1;
                        externalPressed.remove(released);
                        if (onKeyReleased != null) {
                            onKeyReleased.accept(released);
                        }
                        repaintKey(released);
                    }
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        private void setListeners(IntConsumer press, IntConsumer release) {
            this.onKeyPressed = press;
            this.onKeyReleased = release;
        }

        private void setAccidentalMode(AccidentalMode mode) {
            this.accidentalMode = mode;
            repaint();
        }

        private void setShowNotes(boolean show) {
            this.showNotes = show;
            repaint();
        }

        private void setShowQwerty(boolean show) {
            this.showQwerty = show;
            repaint();
        }

        private void setExternalPressed(int midi, boolean pressed) {
            if (midi < MIN_MIDI || midi > MAX_MIDI) {
                return;
            }
            boolean changed = pressed ? externalPressed.add(midi) : externalPressed.remove(midi);
            if (changed) {
                repaintKey(midi);
            }
        }

        private void repaintKey(int midi) {
            if (midi < MIN_MIDI || midi > MAX_MIDI) {
                return;
            }
            if (getWidth() != lastWidth || getHeight() != lastHeight) {
                repaint();
                return;
            }
            int idx = midi - MIN_MIDI;
            int x = keyX[idx] - 2;
            int y = ledY[idx] - 2;
            int w = keyW[idx] + 4;
            int h = (keyY[idx] + keyH[idx]) - ledY[idx] + 4;
            repaint(x, y, w, h);
        }

        private void clearExternalPressed() {
            if (!externalPressed.isEmpty()) {
                externalPressed.clear();
                repaint();
            }
        }

        private void updateState(Map<Integer, KeyColor> colors, Set<Integer> previews, Set<Integer> glows) {
            colorMap.clear();
            colorMap.putAll(colors);
            previewSet.clear();
            previewSet.addAll(previews);
            glowSet.clear();
            glowSet.addAll(glows);
            repaint();
        }

        private void recomputeGeometry() {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            lastWidth = w;
            lastHeight = h;

            double whiteW = (double) w / WHITE_KEY_COUNT;
            double keyTop = TOP_PAD + LED_BAR_HEIGHT;
            double whiteH = Math.max(20.0, h - keyTop - 2.0);
            double blackW = whiteW * 0.62;
            double blackH = whiteH * 0.61;

            int whiteIndex = 0;
            for (int m = MIN_MIDI; m <= MAX_MIDI; m++) {
                int idx = m - MIN_MIDI;
                if (!IS_BLACK[idx]) {
                    double x = whiteIndex * whiteW;
                    double lx = x + 1.0;
                    double lw = Math.max(1.0, whiteW - 2.0);
                    double lh = LED_BAR_HEIGHT - 1.0;
                    keyRects[idx].setRect(x, keyTop, whiteW, whiteH);
                    keyX[idx] = (int) Math.round(x);
                    keyY[idx] = (int) Math.round(keyTop);
                    keyW[idx] = Math.max(1, (int) Math.round(whiteW));
                    keyH[idx] = Math.max(1, (int) Math.round(whiteH));
                    ledX[idx] = (int) Math.round(lx);
                    ledY[idx] = TOP_PAD;
                    ledW[idx] = Math.max(1, (int) Math.round(lw));
                    ledH[idx] = Math.max(1, (int) Math.round(lh));
                    whiteIndex++;
                }
            }
            for (int m = MIN_MIDI; m <= MAX_MIDI; m++) {
                int idx = m - MIN_MIDI;
                if (IS_BLACK[idx]) {
                    Rectangle2D.Double prevWhite = keyRects[idx - 1];
                    double x = prevWhite.x + prevWhite.width - blackW * 0.5;
                    double lx = x + 1.0;
                    double lw = Math.max(1.0, blackW - 2.0);
                    double lh = LED_BAR_HEIGHT - 1.0;
                    keyRects[idx].setRect(x, keyTop, blackW, blackH);
                    keyX[idx] = (int) Math.round(x);
                    keyY[idx] = (int) Math.round(keyTop);
                    keyW[idx] = Math.max(1, (int) Math.round(blackW));
                    keyH[idx] = Math.max(1, (int) Math.round(blackH));
                    ledX[idx] = (int) Math.round(lx);
                    ledY[idx] = TOP_PAD;
                    ledW[idx] = Math.max(1, (int) Math.round(lw));
                    ledH[idx] = Math.max(1, (int) Math.round(lh));
                }
            }
        }

        private int hitTest(int x, int y) {
            // Check black keys first since they overlap white keys visually.
            for (int m : BLACK_MIDIS) {
                if (keyRects[m - MIN_MIDI].contains(x, y)) {
                    return m;
                }
            }
            for (int m : WHITE_MIDIS) {
                if (keyRects[m - MIN_MIDI].contains(x, y)) {
                    return m;
                }
            }
            return -1;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getWidth() != lastWidth || getHeight() != lastHeight) {
                recomputeGeometry();
            }
            Graphics2D g2 = (Graphics2D) g;
            StudioTheme.applyHints(g2);

            Rectangle clip = g2.getClipBounds();
            String[] labels = accidentalMode == AccidentalMode.SHARP ? sharpLabels : flatLabels;
            FontMetrics capFm = showQwerty ? g2.getFontMetrics(StudioTheme.FONT_KEY_CAP) : null;
            FontMetrics noteFm = showNotes ? g2.getFontMetrics(StudioTheme.FONT_KEY_LABEL) : null;

            // Top LED strip gutter
            g2.setColor(StudioTheme.BG);
            g2.fillRect(0, 0, getWidth(), TOP_PAD + LED_BAR_HEIGHT);

            // White keys pass
            for (int m : WHITE_MIDIS) {
                int idx = m - MIN_MIDI;
                if (clip == null || clip.intersects(keyX[idx] - 2, ledY[idx] - 2, keyW[idx] + 4, (keyY[idx] + keyH[idx]) - ledY[idx] + 4)) {
                    paintKey(g2, m, false, labels[idx], capFm, noteFm);
                }
            }
            // Black keys pass
            for (int m : BLACK_MIDIS) {
                int idx = m - MIN_MIDI;
                if (clip == null || clip.intersects(keyX[idx] - 2, ledY[idx] - 2, keyW[idx] + 4, (keyY[idx] + keyH[idx]) - ledY[idx] + 4)) {
                    paintKey(g2, m, true, labels[idx], capFm, noteFm);
                }
            }
        }

        private void paintKey(Graphics2D g2, int midi, boolean black, String noteLabel, FontMetrics capFm, FontMetrics noteFm) {
            int idx = midi - MIN_MIDI;
            int kx = keyX[idx];
            int ky = keyY[idx];
            int kw = keyW[idx];
            int kh = keyH[idx];
            int lx = ledX[idx];
            int ly = ledY[idx];
            int lw = ledW[idx];
            int lh = ledH[idx];

            KeyColor kc = colorMap.get(midi);
            boolean pressed = externalPressed.contains(midi);
            boolean glow = glowSet.contains(midi);
            boolean preview = previewSet.contains(midi);

            Color baseFill = black ? StudioTheme.KEY_BLACK : StudioTheme.KEY_WHITE;
            if (pressed && kc == null) {
                kc = pressedDefault;
            }

            // Light Guide LED bar (crisp rounded pill, 50/50 split if secondary != null)
            int ledInsetX = lx + 1;
            int ledDrawW = Math.max(2, lw - 2);
            if (kc != null && kc.primary() != null) {
                if (kc.secondary() != null) {
                    int halfW = ledDrawW / 2;
                    g2.setColor(kc.primary());
                    g2.fillRoundRect(ledInsetX, ly, halfW + 1, lh, 3, 3);
                    g2.setColor(kc.secondary());
                    g2.fillRoundRect(ledInsetX + halfW, ly, ledDrawW - halfW, lh, 3, 3);
                } else {
                    g2.setColor(kc.primary());
                    g2.fillRoundRect(ledInsetX, ly, ledDrawW, lh, 3, 3);
                }
            } else {
                g2.setColor(black ? StudioTheme.ACCENT : StudioTheme.BORDER);
                g2.fillRoundRect(ledInsetX, ly, ledDrawW, lh, 3, 3);
            }

            // Key body fill (square top, crisp 5px rounded bottom)
            int keyArc = black ? 4 : 6;
            boolean isDual = kc != null && kc.primary() != null && kc.secondary() != null;
            if (kc != null && kc.primary() != null) {
                if (isDual) {
                    int halfW = kw / 2;
                    g2.setColor(kc.primary());
                    g2.fillRect(kx, ky, halfW, kh - keyArc);
                    g2.fillRoundRect(kx, ky + kh - keyArc * 2, halfW + 1, keyArc * 2, keyArc, keyArc);
                    g2.setColor(kc.secondary());
                    g2.fillRect(kx + halfW, ky, kw - halfW, kh - keyArc);
                    g2.fillRoundRect(kx + halfW - 1, ky + kh - keyArc * 2, kw - halfW + 1, keyArc * 2, keyArc, keyArc);
                } else {
                    float mix = black ? 0.88f : 0.82f;
                    g2.setColor(StudioTheme.blend(baseFill, kc.primary(), mix));
                    g2.fillRect(kx, ky, kw, Math.max(1, kh - keyArc));
                    g2.fillRoundRect(kx, ky, kw, kh, keyArc, keyArc);
                }
            } else {
                g2.setColor(baseFill);
                g2.fillRect(kx, ky, kw, Math.max(1, kh - keyArc));
                g2.fillRoundRect(kx, ky, kw, kh, keyArc, keyArc);
            }

            // Crisp hairline border (or 2px active outline for glowSet — zero blur)
            if (glow) {
                g2.setColor(StudioTheme.isLight() ? StudioTheme.PRIMARY : StudioTheme.FG);
                g2.setStroke(StudioTheme.STROKE_2);
                g2.drawRoundRect(kx + 1, ky + 1, Math.max(1, kw - 2), Math.max(1, kh - 2), keyArc, keyArc);
            } else {
                g2.setColor(black ? StudioTheme.KEY_BLACK_BORDER : StudioTheme.KEY_WHITE_BORDER);
                g2.setStroke(StudioTheme.STROKE_1);
                g2.drawRoundRect(kx, ky, kw, kh, keyArc, keyArc);
            }

            // Preview amber dot (Metronome PROX)
            if (preview) {
                int dotSize = black ? 7 : 8;
                int dx = kx + (kw - dotSize) / 2;
                int dy = ky + (black ? 8 : kh - (showNotes ? 38 : 20));
                g2.setColor(StudioTheme.BG);
                g2.fillOval(dx - 1, dy - 1, dotSize + 2, dotSize + 2);
                g2.setColor(StudioTheme.WARNING);
                g2.fillOval(dx, dy, dotSize, dotSize);
            }

            // Labels
            if (showQwerty && capFm != null && qwertyLabels[idx] != null && (!black || kw >= 19)) {
                g2.setFont(StudioTheme.FONT_KEY_CAP);
                String cap = qwertyLabels[idx];
                int capW = capFm.stringWidth(cap);
                int capX = kx + (kw - capW) / 2;
                int capY = black ? (ky + kh - (showNotes ? 26 : 10)) : (ky + kh - (showNotes ? 28 : 10));
                if (capY > ky + 12) {
                    if (kc != null) {
                        g2.setColor(StudioTheme.KEY_PILL_BG);
                        g2.fillRoundRect(capX - 3, capY - capFm.getAscent() + 1, capW + 6, capFm.getAscent() + 3, 4, 4);
                        g2.setColor(PILL_LIGHT_MUTED);
                    } else if (black) {
                        g2.setColor(StudioTheme.KEY_PILL_BG);
                        g2.fillRoundRect(capX - 3, capY - capFm.getAscent() + 1, capW + 6, capFm.getAscent() + 3, 4, 4);
                        g2.setColor(BLACK_KEY_CAP);
                    } else {
                        g2.setColor(WHITE_KEY_CAP);
                    }
                    g2.drawString(cap, capX, capY);
                }
            }

            if (showNotes && noteFm != null && (!black || kw >= 22 || kc != null)) {
                g2.setFont(StudioTheme.FONT_KEY_LABEL);
                int nw = noteFm.stringWidth(noteLabel);
                int nx = kx + (kw - nw) / 2;
                int ny = ky + kh - 8;

                if (kc != null) {
                    g2.setColor(StudioTheme.KEY_PILL_BG);
                    g2.fillRoundRect(nx - 4, ny - noteFm.getAscent() + 1, nw + 8, noteFm.getAscent() + 3, 4, 4);
                    g2.setColor(PILL_LIGHT_TEXT);
                    g2.drawString(noteLabel, nx, ny);
                } else {
                    g2.setColor(black ? BLACK_KEY_TEXT : WHITE_KEY_TEXT);
                    g2.drawString(noteLabel, nx, ny);
                }
            }
        }
    }

    // --- Compact Non-Interactive Mini Piano for Grid Cards ---

    @SuppressWarnings("serial")
    public static final class MiniPianoPanel extends JPanel {
        private static final int MINI_MIN = 41; // F2
        private static final int MINI_MAX = 76; // E5
        private static final int MINI_COUNT = MINI_MAX - MINI_MIN + 1;
        private static final int MINI_WHITES = 21;

        private final Rectangle2D.Double[] rects = new Rectangle2D.Double[MINI_COUNT];
        private final Map<Integer, KeyColor> colorMap = new HashMap<>();
        private int lastW = -1;
        private int lastH = -1;

        public MiniPianoPanel() {
            setBackground(StudioTheme.BG);
            setOpaque(true);
            setPreferredSize(new Dimension(180, 34));
            for (int i = 0; i < MINI_COUNT; i++) {
                rects[i] = new Rectangle2D.Double();
            }
            addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    computeMiniGeometry();
                }
            });
        }

        public void setChord(VoicedChord chord) {
            colorMap.clear();
            if (chord != null) {
                for (ChordTone t : chord.tones()) {
                    colorMap.put(t.midi(), new KeyColor(StudioTheme.colorForRole(t.role()), null));
                }
            }
            repaint();
        }

        public void setColorMap(Map<Integer, KeyColor> colors) {
            colorMap.clear();
            if (colors != null) {
                colorMap.putAll(colors);
            }
            repaint();
        }

        private void computeMiniGeometry() {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            lastW = w;
            lastH = h;
            double whiteW = (double) w / MINI_WHITES;
            double blackW = whiteW * 0.62;
            double blackH = h * 0.58;
            int wi = 0;
            for (int m = MINI_MIN; m <= MINI_MAX; m++) {
                int idx = m - MINI_MIN;
                if (!IS_BLACK[idx]) {
                    rects[idx].setRect(wi * whiteW, 0, whiteW, h);
                    wi++;
                }
            }
            for (int m = MINI_MIN; m <= MINI_MAX; m++) {
                int idx = m - MINI_MIN;
                if (IS_BLACK[idx]) {
                    Rectangle2D.Double prev = rects[idx - 1];
                    rects[idx].setRect(prev.x + prev.width - blackW * 0.5, 0, blackW, blackH);
                }
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getWidth() != lastW || getHeight() != lastH) {
                computeMiniGeometry();
            }
            Graphics2D g2 = (Graphics2D) g;
            g2.setStroke(StudioTheme.STROKE_1);

            for (int m : WHITE_MIDIS) {
                paintMiniKey(g2, m, false);
            }
            for (int m : BLACK_MIDIS) {
                paintMiniKey(g2, m, true);
            }
        }

        private void paintMiniKey(Graphics2D g2, int midi, boolean black) {
            Rectangle2D.Double r = rects[midi - MINI_MIN];
            int x = (int) Math.round(r.x);
            int y = (int) Math.round(r.y);
            int w = Math.max(1, (int) Math.round(r.width));
            int h = Math.max(1, (int) Math.round(r.height));
            KeyColor kc = colorMap.get(midi);
            if (kc != null && kc.primary() != null) {
                if (kc.secondary() != null) {
                    int half = w / 2;
                    g2.setColor(kc.primary());
                    g2.fillRect(x, y, half, h);
                    g2.setColor(kc.secondary());
                    g2.fillRect(x + half, y, w - half, h);
                } else {
                    g2.setColor(kc.primary());
                    g2.fillRect(x, y, w, h);
                }
            } else {
                g2.setColor(black ? StudioTheme.KEY_BLACK : StudioTheme.ACCENT);
                g2.fillRect(x, y, w, h);
            }
            g2.setColor(StudioTheme.BG);
            g2.drawRect(x, y, w, h);
        }
    }
}
