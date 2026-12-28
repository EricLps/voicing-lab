package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.ArpeggioCatalog.PlayedNote;
import com.ericlopes.voicinglab.theory.Hand;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * One bar of an arpeggio falling onto the piano: time runs upwards, every note is over its key and
 * carries the number of its finger.
 */
@SuppressWarnings("serial")
final class ArpeggioDrawing extends JPanel {

    private static final int LABEL_HEIGHT = 26;
    private static final int MAX_BAR_HEIGHT = 250;
    private static final int BOTTOM = 8;

    private final PianoDockPanel dock;
    private List<List<PlayedNote>> groups = List.of();
    private int beats = 4;
    /** Group being played, or -1 when all of them look the same. */
    private int current = -1;
    private String status = "";

    ArpeggioDrawing(PianoDockPanel dock, Consumer<PlayedNote> onNote) {
        this.dock = dock;
        setOpaque(false);
        setMinimumSize(new Dimension(0, 170));
        // Registers the component, so that getToolTipText(MouseEvent) is asked.
        setToolTipText("");
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                PlayedNote note = noteAt(e.getPoint());
                if (note != null) {
                    onNote.accept(note);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(Cursor.getPredefinedCursor(
                        noteAt(e.getPoint()) == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    void showBar(List<List<PlayedNote>> groups, int beats) {
        this.groups = groups;
        this.beats = beats;
        StringBuilder sb = new StringBuilder();
        for (List<PlayedNote> group : groups) {
            for (PlayedNote n : group) {
                sb.append(sb.isEmpty() ? "" : ". ").append(describe(n));
            }
        }
        getAccessibleContext().setAccessibleName("Desenho do dedilhado");
        getAccessibleContext().setAccessibleDescription(sb.toString());
        repaint();
    }

    void showStep(int current, String status) {
        this.current = current;
        this.status = status;
        repaint();
    }

    int getCurrent() {
        return current;
    }

    String getStatus() {
        return status;
    }

    static String describe(PlayedNote n) {
        String beat = String.format(Locale.ROOT, "%.2f", n.start() + 1)
                .replaceAll("0+$", "").replaceAll("\\.$", "").replace('.', ',');
        return n.tone().name() + ", mão " + (n.hand() == Hand.LH ? "esquerda" : "direita")
                + ", dedo " + n.finger() + ", tempo " + beat;
    }

    // --- Geometry ---

    private double beatHeight() {
        return Math.min(MAX_BAR_HEIGHT, getHeight() - LABEL_HEIGHT - BOTTOM) / (double) beats;
    }

    private int noteWidth() {
        return Math.max(26, Math.min(38, (int) (dock.getWidth() / 21.0 * 0.62)));
    }

    /** As tall as the closest notes in time allow. */
    private int noteHeight() {
        double closest = 1;
        for (int i = 1; i < groups.size(); i++) {
            closest = Math.min(closest, groups.get(i).getFirst().start() - groups.get(i - 1).getFirst().start());
        }
        return (int) Math.max(15, Math.min(24, beatHeight() * closest - 2));
    }

    /** Bounds of a note, right above the key that plays it. */
    Rectangle boundsOf(PlayedNote n) {
        int w = noteWidth();
        int h = noteHeight();
        int bottom = getHeight() - BOTTOM - (int) Math.round(n.start() * beatHeight());
        return new Rectangle(StudyKit.keyX(dock, this, n.tone().midi()) - w / 2, bottom - h, w, h);
    }

    private PlayedNote noteAt(Point p) {
        for (List<PlayedNote> group : groups) {
            for (PlayedNote n : group) {
                if (boundsOf(n).contains(p)) {
                    return n;
                }
            }
        }
        return null;
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        PlayedNote note = noteAt(e.getPoint());
        return note == null ? null : describe(note);
    }

    // --- Painting ---

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            StudioTheme.applyHints(g2);
            int w = getWidth();
            double beat = beatHeight();
            g2.setFont(StudioTheme.FONT_UI_SM);
            for (int i = 0; i < beats; i++) {
                int y = getHeight() - BOTTOM - (int) Math.round(i * beat) + 2;
                g2.setColor(StudioTheme.BORDER);
                g2.fillRect(StudyKit.SIDE, y, w - 2 * StudyKit.SIDE, 1);
                g2.setColor(StudioTheme.MUTED);
                g2.drawString(String.valueOf(i + 1), StudyKit.SIDE, y - 5);
            }
            paintLabels(g2, getHeight() - BOTTOM - (int) Math.round(beats * beat) - 8);
            paintContour(g2);
            for (int i = 0; i < groups.size(); i++) {
                for (PlayedNote n : groups.get(i)) {
                    paintNote(g2, n, current >= 0 && i != current);
                }
            }
        } finally {
            g2.dispose();
        }
    }

    private void paintLabels(Graphics2D g2, int baseline) {
        g2.setFont(StudioTheme.FONT_UI_BOLD.deriveFont(13f));
        g2.setColor(StudioTheme.LEFT_HAND);
        g2.drawString("Mão esquerda", StudyKit.SIDE, baseline);
        g2.setColor(StudioTheme.RIGHT_HAND);
        String right = "Mão direita";
        g2.drawString(right, getWidth() - StudyKit.SIDE - g2.getFontMetrics().stringWidth(right), baseline);
        if (!status.isEmpty()) {
            g2.setColor(StudioTheme.FG);
            g2.setFont(StudioTheme.FONT_UI_BOLD);
            StudyKit.centred(g2, status, getWidth() / 2, baseline);
        }
    }

    private void paintContour(Graphics2D g2) {
        Path2D.Double path = new Path2D.Double();
        List<PlayedNote> all = new ArrayList<>();
        groups.forEach(all::addAll);
        for (PlayedNote n : all) {
            Rectangle r = boundsOf(n);
            if (path.getCurrentPoint() == null) {
                path.moveTo(r.getCenterX(), r.getCenterY());
            } else {
                path.lineTo(r.getCenterX(), r.getCenterY());
            }
        }
        g2.setColor(StudioTheme.blend(StudioTheme.BG, StudioTheme.MUTED, 0.55f));
        g2.setStroke(StudioTheme.STROKE_1_5);
        g2.draw(path);
    }

    private void paintNote(Graphics2D g2, PlayedNote n, boolean faded) {
        Rectangle r = boundsOf(n);
        // The same fixed colours as the lit keys: white text reads on them in every theme.
        Color fill = n.hand() == Hand.LH ? StudioTheme.KEY_LEFT : StudioTheme.KEY_RIGHT;
        g2.setColor(faded ? StudioTheme.blend(StudioTheme.BG, fill, 0.38f) : fill);
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 9, 9);
        g2.setColor(faded ? StudioTheme.FG : Color.WHITE);
        g2.setFont(StudioTheme.FONT_UI_BOLD.deriveFont(r.height >= 20 ? 14f : 12f));
        StudyKit.centred(g2, String.valueOf(n.finger()), r.x + r.width / 2,
                r.y + (r.height + g2.getFontMetrics().getAscent() - g2.getFontMetrics().getDescent()) / 2);
    }
}
