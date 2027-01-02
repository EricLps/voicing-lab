package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordTone;
import com.ericlopes.voicinglab.theory.Hand;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.IntConsumer;

/**
 * Permanent keyboard (F2=41 .. E5=76) at the bottom of the window. Lit keys are coloured by hand and
 * carry their degree and note name above the felt, joined to the key by a stem.
 */
@SuppressWarnings("serial")
public final class PianoDockPanel extends JPanel {

    public static final int MIN_MIDI = NoteName.PIANO_MIN; // 41 (F2)
    public static final int MAX_MIDI = NoteName.PIANO_MAX; // 76 (E5)
    public static final int KEY_COUNT = MAX_MIDI - MIN_MIDI + 1; // 36
    public static final int WHITE_KEY_COUNT = 21;

    /** Notes below this one belong to the left hand when nothing says otherwise. */
    public static final int HAND_SPLIT = 60;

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
     * Colour request for a key, as produced by the mode views. Chord tones always end up coloured by
     * hand, whatever colour is asked for; {@code secondary} is only drawn by {@link MiniPianoPanel}.
     */
    public record KeyColor(Color primary, Color secondary) {
        public KeyColor(Color solid) {
            this(solid, null);
        }
    }

    /** How a tone looks on the keyboard. */
    public enum MarkState {
        LEFT, RIGHT, NEUTRAL, WRONG
    }

    /**
     * One lit key. {@code degree} is the large text ("b7", "9") and {@code note} the small one; either
     * may be {@code null}. A {@link MarkState#WRONG} tone shows a cross when it has no degree.
     */
    public record Mark(int midi, String degree, String note, MarkState state) {
        public Mark {
            if (state == null) {
                state = MarkState.NEUTRAL;
            }
        }

        public static Mark of(ChordTone tone) {
            return new Mark(tone.midi(), tone.label(), tone.name(), tone.hand() == Hand.LH ? MarkState.LEFT : MarkState.RIGHT);
        }
    }

    private final KeyboardCanvas canvas;

    private boolean collapsed;
    private String readout = "";
    private AccidentalMode accidentalMode = AccidentalMode.FLAT;

    public PianoDockPanel() {
        super(new BorderLayout());
        setBackground(StudioTheme.BG);
        canvas = new KeyboardCanvas();
        add(canvas, BorderLayout.CENTER);
    }

    public void setCallbacks(IntConsumer onKeyPressed, IntConsumer onKeyReleased) {
        canvas.onKeyPressed = onKeyPressed;
        canvas.onKeyReleased = onKeyReleased;
    }

    public void setAccidentalMode(AccidentalMode mode) {
        accidentalMode = mode == null ? AccidentalMode.FLAT : mode;
        canvas.repaint();
    }

    /** {@code true} names every key; {@code false} names only the lit ones and each C. */
    public void setShowNotes(boolean show) {
        canvas.showNotes = show;
        canvas.repaint();
    }

    public void setShowQwerty(boolean show) {
        canvas.showQwerty = show;
        canvas.repaint();
    }

    public void setCollapsed(boolean collapsed) {
        if (this.collapsed == collapsed) {
            return;
        }
        this.collapsed = collapsed;
        canvas.setVisible(!collapsed);
        revalidate();
        repaint();
    }

    public boolean isCollapsed() {
        return collapsed;
    }

    /** Shows which side of the keyboard belongs to each hand. Turned back on when the screen changes. */
    public void setHandLabels(boolean show) {
        if (canvas.handLabels != show) {
            canvas.handLabels = show;
            canvas.repaint();
        }
    }

    /** Uses the low version of the dock, for short windows. */
    public void setCompact(boolean compact) {
        if (canvas.compact != compact) {
            canvas.compact = compact;
            revalidate();
            repaint();
        }
    }

    /**
     * Hides the strip with the degree markers, for views that draw right down to the felt themselves.
     * The shell shows it again when another screen opens.
     */
    public void setStageVisible(boolean visible) {
        if (canvas.stageVisible != visible) {
            canvas.stageVisible = visible;
            // The keys move inside the canvas even when its size stays the same.
            canvas.lastWidth = -1;
            revalidate();
            repaint();
        }
    }

    public boolean isStageVisible() {
        return canvas.stageVisible;
    }

    /** X of the middle of a key in this panel, for drawings that line up with the keyboard. */
    public int keyCenterX(int midi) {
        canvas.ensureGeometry();
        int idx = Math.max(0, Math.min(KEY_COUNT - 1, midi - MIN_MIDI));
        return (int) Math.round(canvas.keyRects[idx].getCenterX());
    }

    public void setPressedKey(int midi, boolean pressed) {
        if (midi < MIN_MIDI || midi > MAX_MIDI) {
            return;
        }
        if (pressed ? canvas.pressed.add(midi) : canvas.pressed.remove(midi)) {
            canvas.repaint();
        }
    }

    public boolean isPressed(int midi) {
        return canvas.pressed.contains(midi);
    }

    public void clearPressedKeys() {
        canvas.pressed.clear();
        canvas.repaint();
    }

    /** Short description of what the keyboard shows; also read by assistive technology. */
    public String getReadout() {
        return readout;
    }

    // --- What is lit ---

    /**
     * Shows arbitrary tones with their labels, plus the outline of {@code ghosts} (for instance the
     * next chord). Replaces whatever was shown before.
     */
    public void showMarks(Collection<Mark> marks, Set<Integer> ghosts) {
        canvas.update(marks, ghosts, Set.of());
        describe(null, marks);
    }

    public void clearMarks() {
        showMarks(List.of(), Set.of());
    }

    /** Marks currently on the keyboard, from low to high. */
    public List<Mark> getMarks() {
        return List.copyOf(canvas.marks.values());
    }

    public Set<Integer> getGhosts() {
        return Set.copyOf(canvas.ghosts);
    }

    public void setActiveChord(VoicedChord chord, String readout) {
        List<Mark> marks = chord == null ? List.of() : chord.tones().stream().map(Mark::of).toList();
        canvas.update(marks, Set.of(), Set.of());
        describe(readout, marks);
    }

    /**
     * Entry point of the existing mode views. Tones of {@code chord} are coloured and labelled by
     * hand and degree; other keys of {@code colorMap} show their note name and take the hand of
     * their side of the keyboard, unless they ask for a hand colour or for the error colour.
     *
     * @param previewSet keys outlined as "coming next"
     * @param glowSet    lit keys emphasised as the current step
     */
    public void setState(
            VoicedChord chord,
            String readout,
            String legendMode,
            Map<Integer, KeyColor> colorMap,
            Set<Integer> previewSet,
            Set<Integer> glowSet,
            boolean showQwerty
    ) {
        Map<Integer, Mark> marks = new TreeMap<>();
        if (colorMap != null) {
            colorMap.forEach((midi, color) -> marks.put(midi, markFor(midi, color)));
        }
        if (chord != null) {
            for (ChordTone tone : chord.tones()) {
                if (colorMap == null || colorMap.containsKey(tone.midi())) {
                    marks.put(tone.midi(), Mark.of(tone));
                }
            }
        }
        setShowQwerty(showQwerty);
        canvas.update(marks.values(), previewSet, glowSet);
        describe(readout, marks.values());
    }

    public static Map<Integer, KeyColor> buildRoleColorMap(VoicedChord chord) {
        if (chord == null) {
            return Collections.emptyMap();
        }
        Map<Integer, KeyColor> map = new HashMap<>(chord.tones().size() * 2);
        for (ChordTone tone : chord.tones()) {
            map.put(tone.midi(), new KeyColor(StudioTheme.colorForHand(tone.hand())));
        }
        return map;
    }

    private Mark markFor(int midi, KeyColor color) {
        Color c = color == null ? null : color.primary();
        MarkState state;
        if (StudioTheme.LEFT_HAND.equals(c)) {
            state = MarkState.LEFT;
        } else if (StudioTheme.RIGHT_HAND.equals(c)) {
            state = MarkState.RIGHT;
        } else if (StudioTheme.ERROR.equals(c)) {
            state = MarkState.WRONG;
        } else {
            state = sideOf(midi);
        }
        return new Mark(midi, null, NoteName.format(midi, accidentalMode), state);
    }

    private static MarkState sideOf(int midi) {
        return midi < HAND_SPLIT ? MarkState.LEFT : MarkState.RIGHT;
    }

    private void describe(String text, Collection<Mark> marks) {
        if (text != null) {
            readout = text;
        } else {
            StringBuilder sb = new StringBuilder();
            for (Mark m : marks) {
                sb.append(sb.isEmpty() ? "" : " ").append(NoteName.format(m.midi(), accidentalMode));
            }
            readout = sb.toString();
        }
        canvas.getAccessibleContext().setAccessibleDescription(readout);
    }

    // --- Keyboard and marker stage ---

    private static final class KeyboardCanvas extends JPanel {
        private static final Color WHITE_KEY_TEXT = new Color(0x3C4745);
        private static final Color BLACK_KEY_TEXT = new Color(0xDDE3E1);
        private static final Color GHOST_ON_WHITE = new Color(0x12181A);
        private static final Color GHOST_ON_BLACK = new Color(0xC7D0CD);
        private static final Color WRONG_KEY = new Color(0xB9C2BF);
        private static final BasicStroke GHOST_STROKE = new BasicStroke(3f);
        private static final int FELT_HEIGHT = 5;
        private static final int MIN_STEM = 6;
        private static final String LEFT_TEXT = "Mão esquerda";
        private static final String RIGHT_TEXT = "Mão direita";

        /** Width of a white key at which the text keeps its base size; wider keys scale it up. */
        private static final double BASE_WHITE_KEY = 52.0;
        private static final float MAX_TEXT_SCALE = 1.4f;

        private final Rectangle2D.Double[] keyRects = new Rectangle2D.Double[KEY_COUNT];
        private float textScale = 1f;
        private final Map<Integer, Mark> marks = new TreeMap<>();
        private final Set<Integer> ghosts = new HashSet<>();
        private final Set<Integer> glow = new HashSet<>();
        private final Set<Integer> pressed = new HashSet<>();

        private boolean compact;
        private boolean stageVisible = true;
        private boolean handLabels = true;
        private boolean showNotes = true;
        private boolean showQwerty = true;
        private int lastWidth = -1;
        private int lastHeight = -1;
        private int draggingMidi = -1;
        private IntConsumer onKeyPressed;
        private IntConsumer onKeyReleased;

        private KeyboardCanvas() {
            setBackground(StudioTheme.BG);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName("Piano");
            for (int i = 0; i < KEY_COUNT; i++) {
                keyRects[i] = new Rectangle2D.Double();
            }
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    drag(hitTest(e.getX(), e.getY()));
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    drag(hitTest(e.getX(), e.getY()));
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    drag(-1);
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        /** Glissando: releases the previous key and presses the new one. */
        private void drag(int midi) {
            if (midi == draggingMidi) {
                return;
            }
            int previous = draggingMidi;
            draggingMidi = midi;
            if (previous >= MIN_MIDI) {
                pressed.remove(previous);
                if (onKeyReleased != null) {
                    onKeyReleased.accept(previous);
                }
            }
            if (midi >= MIN_MIDI) {
                pressed.add(midi);
                if (onKeyPressed != null) {
                    onKeyPressed.accept(midi);
                }
            }
            repaint();
        }

        private void update(Collection<Mark> newMarks, Set<Integer> newGhosts, Set<Integer> newGlow) {
            marks.clear();
            for (Mark m : newMarks) {
                if (m.midi() >= MIN_MIDI && m.midi() <= MAX_MIDI) {
                    marks.put(m.midi(), m);
                }
            }
            ghosts.clear();
            if (newGhosts != null) {
                ghosts.addAll(newGhosts);
            }
            glow.clear();
            if (newGlow != null) {
                glow.addAll(newGlow);
            }
            repaint();
        }

        private int stageHeight() {
            return !stageVisible ? 0 : compact ? 80 : 98;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(0, stageHeight() + FELT_HEIGHT + (compact ? 96 : 122));
        }

        private void ensureGeometry() {
            int w = getWidth();
            int h = getHeight();
            if (w == lastWidth && h == lastHeight) {
                return;
            }
            lastWidth = w;
            lastHeight = h;
            double whiteW = (double) w / WHITE_KEY_COUNT;
            textScale = (float) Math.max(1.0, Math.min(MAX_TEXT_SCALE, whiteW / BASE_WHITE_KEY));
            double top = stageHeight() + FELT_HEIGHT;
            double whiteH = Math.max(20.0, h - top);
            double blackW = whiteW * 0.62;
            for (int i = 0; i < WHITE_KEY_COUNT; i++) {
                keyRects[WHITE_MIDIS[i] - MIN_MIDI].setRect(i * whiteW, top, whiteW, whiteH);
            }
            for (int m : BLACK_MIDIS) {
                Rectangle2D.Double left = keyRects[m - 1 - MIN_MIDI];
                keyRects[m - MIN_MIDI].setRect(left.x + whiteW - blackW / 2, top, blackW, whiteH * 0.61);
            }
        }

        private int hitTest(int x, int y) {
            ensureGeometry();
            // Black keys first: they lie on top of the white ones.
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
            ensureGeometry();
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                if (stageVisible) {
                    g2.setColor(StudioTheme.BORDER);
                    g2.fillRect(0, 0, getWidth(), 1);
                    paintStage(g2);
                }
                int stage = stageHeight();
                g2.setColor(StudioTheme.FELT);
                g2.fillRect(0, stage, getWidth(), FELT_HEIGHT);
                g2.setColor(StudioTheme.KEY_BLACK_BORDER);
                g2.fillRect(0, stage + FELT_HEIGHT, getWidth(), getHeight());
                for (int m : WHITE_MIDIS) {
                    paintKey(g2, m, false);
                }
                for (int m : BLACK_MIDIS) {
                    paintKey(g2, m, true);
                }
            } finally {
                g2.dispose();
            }
        }

        // --- Markers ---

        /** Text sizes tried in turn until every marker fits. A note size of 0 hides the note name. */
        /** Marker text sizes, biggest first; the two largest grow with the keys. */
        private int[][] textSizes() {
            int[][] base = compact
                    ? new int[][]{{18, 13}, {15, 12}, {14, 0}, {12, 0}}
                    : new int[][]{{21, 13}, {17, 12}, {14, 0}, {12, 0}};
            for (int i = 0; i < 2; i++) {
                base[i][0] = Math.round(base[i][0] * textScale);
                base[i][1] = Math.round(base[i][1] * textScale);
            }
            return base;
        }

        private void paintStage(Graphics2D g2) {
            int stage = stageHeight();
            int n = marks.size();
            List<Mark> list = new ArrayList<>(marks.values());
            list.sort(Comparator.comparingInt(Mark::midi));
            int[] centers = new int[n];
            for (int i = 0; i < n; i++) {
                centers[i] = (int) Math.round(keyRects[list.get(i).midi() - MIN_MIDI].getCenterX());
            }

            boolean leftFree = handLabels;
            boolean rightFree = handLabels;
            FontMetrics label = g2.getFontMetrics(StudioTheme.FONT_UI_SM.deriveFont(Font.BOLD, 13f * textScale));
            int leftEdge = 16 + label.stringWidth(LEFT_TEXT) + 8;
            int rightEdge = getWidth() - 16 - label.stringWidth(RIGHT_TEXT) - 8;

            int[] widths = new int[n];
            int[][] sizes = textSizes();
            for (int attempt = 0; attempt < sizes.length && n > 0; attempt++) {
                Font big = StudioTheme.FONT_UI_BOLD.deriveFont((float) sizes[attempt][0]);
                Font small = sizes[attempt][1] == 0 ? null : StudioTheme.FONT_UI_SM.deriveFont((float) sizes[attempt][1]);
                FontMetrics bigFm = g2.getFontMetrics(big);
                FontMetrics smallFm = small == null ? null : g2.getFontMetrics(small);
                for (int i = 0; i < n; i++) {
                    widths[i] = bigFm.stringWidth(bigText(list.get(i)));
                    String second = smallText(list.get(i));
                    if (smallFm != null && second != null) {
                        widths[i] = Math.max(widths[i], smallFm.stringWidth(second));
                    }
                }
                int block = sizes[attempt][0] + (small == null ? 2 : sizes[attempt][1] + 3);
                int levels = Math.max(1, (stage - MIN_STEM - 6) / block);
                int[] assigned = MarkerLayout.assign(centers, widths, levels);
                List<Integer> visible = null;
                if (assigned == null) {
                    if (attempt < sizes.length - 1) {
                        continue;
                    }
                    assigned = new int[n];
                    visible = MarkerLayout.keepOnOneLevel(centers, widths);
                }
                int used = 0;
                for (int level : assigned) {
                    used = Math.max(used, level + 1);
                }
                int top = compact ? 6 : 9;
                for (int i = 0; i < n; i++) {
                    if (visible != null && !visible.contains(i)) {
                        continue;
                    }
                    int y = top + (used - 1 - assigned[i]) * block;
                    int half = widths[i] / 2;
                    // The first and last keys sit at the window edge: keep the text inside it.
                    int textX = Math.max(half + 2, Math.min(getWidth() - half - 2, centers[i]));
                    paintMark(g2, list.get(i), centers[i], textX, y, block, big, small);
                    leftFree &= centers[i] - half > leftEdge;
                    rightFree &= centers[i] + half < rightEdge;
                }
                break;
            }

            g2.setFont(StudioTheme.FONT_UI_SM.deriveFont(Font.BOLD, 13f * textScale));
            int baseline = stage - 9;
            if (leftFree) {
                g2.setColor(StudioTheme.LEFT_HAND);
                g2.drawString(LEFT_TEXT, 16, baseline);
            }
            if (rightFree) {
                g2.setColor(StudioTheme.RIGHT_HAND);
                g2.drawString(RIGHT_TEXT, getWidth() - 16 - g2.getFontMetrics().stringWidth(RIGHT_TEXT), baseline);
            }
        }

        private void paintMark(Graphics2D g2, Mark mark, int x, int textX, int y, int block, Font big, Font small) {
            g2.setColor(markColor(mark.state()));
            g2.setFont(big);
            String text = bigText(mark);
            int baseline = y + Math.round(big.getSize() * 0.86f);
            g2.drawString(text, textX - g2.getFontMetrics().stringWidth(text) / 2, baseline);
            int stemTop = baseline + 5;
            String second = smallText(mark);
            if (small != null && second != null) {
                g2.setFont(small);
                baseline += small.getSize() + 1;
                g2.drawString(second, textX - g2.getFontMetrics().stringWidth(second) / 2, baseline);
                stemTop = baseline + 4;
            }
            g2.fillRect(x - 1, stemTop, 2, Math.max(0, stageHeight() - stemTop));
        }

        private static String bigText(Mark m) {
            if (m.degree() != null && !m.degree().isBlank()) {
                return m.degree();
            }
            if (m.state() == MarkState.WRONG) {
                return "\u00D7";
            }
            return m.note() == null ? "" : m.note();
        }

        /** Note name below the big text, unless the big text already is the note name. */
        private static String smallText(Mark m) {
            String note = m.note();
            return note == null || note.isBlank() || note.equals(bigText(m)) ? null : note;
        }

        private static Color markColor(MarkState state) {
            return switch (state) {
                case LEFT -> StudioTheme.LEFT_HAND;
                case RIGHT -> StudioTheme.RIGHT_HAND;
                case NEUTRAL -> StudioTheme.FG;
                case WRONG -> StudioTheme.MUTED;
            };
        }

        // --- Keys ---

        private static Color keyFill(MarkState state) {
            return switch (state) {
                case LEFT -> StudioTheme.KEY_LEFT;
                case RIGHT -> StudioTheme.KEY_RIGHT;
                case NEUTRAL -> StudioTheme.KEY_NEUTRAL;
                case WRONG -> WRONG_KEY;
            };
        }

        /** Theme colour translated to the fixed key palette. */
        private static Color keyFill(Color c) {
            if (StudioTheme.LEFT_HAND.equals(c)) {
                return StudioTheme.KEY_LEFT;
            }
            return StudioTheme.RIGHT_HAND.equals(c) ? StudioTheme.KEY_RIGHT : StudioTheme.KEY_NEUTRAL;
        }

        private void paintKey(Graphics2D g2, int midi, boolean black) {
            Rectangle2D.Double r = keyRects[midi - MIN_MIDI];
            int x = (int) Math.round(r.x) + (black ? 0 : 1);
            int right = (int) Math.round(r.x + r.width) - (black ? 0 : 1);
            int y = (int) Math.round(r.y);
            int w = right - x;
            int h = (int) Math.round(r.height);
            int arc = black ? 8 : 12;
            Mark mark = marks.get(midi);
            boolean down = pressed.contains(midi);

            Color fill = black ? StudioTheme.KEY_BLACK : StudioTheme.KEY_WHITE;
            Color ink = black ? BLACK_KEY_TEXT : WHITE_KEY_TEXT;
            if (mark != null) {
                fill = keyFill(mark.state());
                ink = mark.state() == MarkState.WRONG ? GHOST_ON_WHITE : Color.WHITE;
            } else if (down) {
                fill = keyFill(sideOf(midi));
                ink = Color.WHITE;
            }
            if (mark != null && down) {
                fill = StudioTheme.blend(fill, Color.BLACK, 0.28f);
                ink = mark.state() == MarkState.WRONG ? GHOST_ON_WHITE : Color.WHITE;
            }

            if (black) {
                // Dark edge that keeps neighbouring lit keys apart.
                g2.setColor(StudioTheme.KEY_BLACK_BORDER);
                g2.fill(keyShape(x - 1, y, w + 2, h + 1, arc));
            }
            g2.setColor(fill);
            g2.fill(keyShape(x, y, w, h, arc));

            if (mark == null && !down && ghosts.contains(midi)) {
                g2.setColor(black ? GHOST_ON_BLACK : GHOST_ON_WHITE);
                g2.setStroke(GHOST_STROKE);
                g2.draw(keyShape(x + 2, y + 2, w - 4, h - 4, arc - 3));
            }
            if (glow.contains(midi)) {
                g2.setColor(Color.WHITE);
                g2.setStroke(GHOST_STROKE);
                g2.draw(keyShape(x + 4, y + 4, w - 8, h - 8, arc - 4));
            }
            paintKeyText(g2, midi, black, x, y, w, h, ink, mark != null || down);
        }

        private void paintKeyText(Graphics2D g2, int midi, boolean black, int x, int y, int w, int h, Color ink, boolean lit) {
            String name = null;
            Mark mark = marks.get(midi);
            if (showNotes || lit) {
                name = mark != null && mark.note() != null && mark.state() != MarkState.WRONG ? mark.note() : NoteName.format(midi, dock().accidentalMode);
            }
            if (NoteName.wrapPc(midi) == 0 && !lit) {
                name = "C" + (midi / 12 - 1);
            }
            g2.setColor(ink);
            int baseline = y + h - (black ? 7 : 10);
            if (name != null) {
                Font font = StudioTheme.FONT_KEY_LABEL.deriveFont(13f * textScale);
                if (black && g2.getFontMetrics(font).stringWidth(name) > w - 2) {
                    font = font.deriveFont(11f * textScale);
                }
                g2.setFont(font);
                g2.drawString(name, x + (w - g2.getFontMetrics().stringWidth(name)) / 2, baseline);
                baseline -= Math.round(17 * textScale);
            }
            String cap = showQwerty ? AppController.MIDI_TO_QWERTY_LABEL.get(midi) : null;
            if (cap != null) {
                g2.setFont(StudioTheme.FONT_KEY_CAP.deriveFont(12f * textScale));
                g2.drawString(cap, x + (w - g2.getFontMetrics().stringWidth(cap)) / 2, baseline);
            }
        }

        private PianoDockPanel dock() {
            return (PianoDockPanel) getParent();
        }

        /** Square at the top, rounded at the bottom. */
        private static Path2D.Double keyShape(double x, double y, double w, double h, double arc) {
            double r = Math.max(0, Math.min(arc / 2, Math.min(w, h) / 2));
            Path2D.Double p = new Path2D.Double();
            p.moveTo(x, y);
            p.lineTo(x + w, y);
            p.lineTo(x + w, y + h - r);
            p.quadTo(x + w, y + h, x + w - r, y + h);
            p.lineTo(x + r, y + h);
            p.quadTo(x, y + h, x, y + h - r);
            p.closePath();
            return p;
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
                    colorMap.put(t.midi(), new KeyColor(StudioTheme.colorForHand(t.hand())));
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
                    g2.setColor(KeyboardCanvas.keyFill(kc.primary()));
                    g2.fillRect(x, y, half, h);
                    g2.setColor(KeyboardCanvas.keyFill(kc.secondary()));
                    g2.fillRect(x + half, y, w - half, h);
                } else {
                    g2.setColor(KeyboardCanvas.keyFill(kc.primary()));
                    g2.fillRect(x, y, w, h);
                }
            } else {
                g2.setColor(black ? StudioTheme.KEY_BLACK : StudioTheme.KEY_WHITE);
                g2.fillRect(x, y, w, h);
            }
            g2.setColor(StudioTheme.BORDER_STRONG);
            g2.drawRect(x, y, w, h);
        }
    }
}
