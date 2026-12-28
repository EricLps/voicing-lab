package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.ChordTone;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioComponents.RoundedButton;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Chord drawings and flat buttons shared by the screens that work on a progression. Text is always
 * shrunk to the room it has, so a long symbol can never push or cut its neighbours.
 */
final class ChordViews {

    private ChordViews() {
    }

    // --- Text ---

    /** Draws one line, smaller when it does not fit in {@code maxWidth}. Returns the width used. */
    static int drawFitted(Graphics2D g2, String text, Font font, int x, int baseline, int maxWidth) {
        Font fitted = fit(g2, text, font, maxWidth);
        g2.setFont(fitted);
        g2.drawString(text, x, baseline);
        return g2.getFontMetrics().stringWidth(text);
    }

    private static Font fit(Graphics2D g2, String text, Font font, int maxWidth) {
        int w = g2.getFontMetrics(font).stringWidth(text);
        Font fitted = font;
        while (w > maxWidth && fitted.getSize2D() > 6f) {
            fitted = fitted.deriveFont(Math.max(6f, Math.min(fitted.getSize2D() - 0.5f, fitted.getSize2D() * maxWidth / w)));
            w = g2.getFontMetrics(fitted).stringWidth(text);
        }
        return fitted;
    }

    /** Everything after the root, slash bass included. */
    static String suffixOf(String symbol) {
        String root = NoteName.formatChordParts(symbol).root();
        return symbol.substring(Math.min(symbol.length(), root.length()));
    }

    static String rootOf(String symbol) {
        return NoteName.formatChordParts(symbol).root();
    }

    /** The big subject of a screen: a chord symbol with a large root and a smaller suffix. */
    @SuppressWarnings("serial")
    static final class ChordTitle extends JLabel {
        private static final float SUFFIX = 0.56f;
        private final Font rootFont;
        private final Font suffixFont;

        ChordTitle(int size) {
            putClientProperty("html.disable", Boolean.TRUE);
            rootFont = StudioTheme.FONT_UI_BOLD.deriveFont((float) size);
            suffixFont = StudioTheme.FONT_UI.deriveFont(size * SUFFIX);
            setForeground(StudioTheme.FG);
        }

        @Override
        public Dimension getPreferredSize() {
            String symbol = getText();
            int w = getFontMetrics(rootFont).stringWidth(rootOf(symbol))
                    + getFontMetrics(suffixFont).stringWidth(suffixOf(symbol));
            return new Dimension(w + 4, Math.round(rootFont.getSize2D() * 0.98f));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                String root = rootOf(getText());
                String suffix = suffixOf(getText());
                float scale = Math.min(1f, getWidth() / (float) Math.max(1, getPreferredSize().width));
                Font big = rootFont.deriveFont(rootFont.getSize2D() * scale);
                int baseline = Math.round(getHeight() - rootFont.getSize2D() * 0.17f);
                g2.setColor(getForeground());
                g2.setFont(big);
                g2.drawString(root, 0, baseline);
                int x = g2.getFontMetrics().stringWidth(root);
                Font small = suffixFont.deriveFont(suffixFont.getSize2D() * scale);
                g2.setFont(small);
                g2.drawString(suffix, x, baseline);
                if (!suffix.isEmpty()) {
                    // Plain is too thin next to such a big root and bold too heavy: a fine outline sits in between.
                    g2.setStroke(new BasicStroke(small.getSize2D() * 0.022f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(small.createGlyphVector(g2.getFontRenderContext(), suffix).getOutline(x, baseline));
                }
            } finally {
                g2.dispose();
            }
        }
    }

    // --- Buttons ---

    /** Text option without a frame: filled with the accent when it is the current one. */
    static JButton chip(String text, Runnable onClick) {
        return option(text, false, onClick);
    }

    /** Framed option, for values that are chords. */
    static JButton chordOption(String text, Runnable onClick) {
        return option(text, true, onClick);
    }

    private static JButton option(String text, boolean framed, Runnable onClick) {
        RoundedButton b = new OptionButton(text, framed);
        b.addActionListener(e -> onClick.run());
        return b;
    }

    static void setSelected(JButton option, boolean selected) {
        ((OptionButton) option).select(selected);
    }

    static boolean isSelected(JButton option) {
        return option instanceof OptionButton o && o.selected;
    }

    /** Toggle or option that is black on light (or the theme accent) while it is on. */
    @SuppressWarnings("serial")
    static class OptionButton extends RoundedButton {
        private final boolean framed;
        private boolean selected;
        private boolean hover;

        OptionButton(String text, boolean framed) {
            super(text);
            this.framed = framed;
            putClientProperty("html.disable", Boolean.TRUE);
            setFont(StudioTheme.FONT_UI_BOLD);
            setBorder(BorderFactory.createEmptyBorder(6, 13, 6, 13));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    restyle();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    restyle();
                }
            });
            select(false);
        }

        final void select(boolean on) {
            selected = on;
            getAccessibleContext().setAccessibleDescription(on ? "selecionado" : null);
            restyle();
        }

        private void restyle() {
            setFilled(selected || framed || hover);
            setBackground(selected ? StudioTheme.PRIMARY : hover ? StudioTheme.ACCENT : StudioTheme.CARD);
            setOutlineColor(!framed ? null : selected ? StudioTheme.PRIMARY : StudioTheme.BORDER);
            setForeground(selected ? StudioTheme.PRIMARY_FG : StudioTheme.FG);
        }
    }

    /** Underlined text action, for things that are possible but not the point of the screen. */
    static JButton link(String text, Runnable onClick) {
        RoundedButton b = new RoundedButton(text) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                FontMetrics fm = g.getFontMetrics(getFont());
                int w = fm.stringWidth(getText());
                int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent() + 2;
                g.setColor(getForeground());
                g.fillRect((getWidth() - w) / 2, y, w, 1);
            }
        };
        b.putClientProperty("html.disable", Boolean.TRUE);
        b.setFont(StudioTheme.FONT_UI);
        b.setForeground(StudioTheme.FG);
        b.setFilled(false);
        b.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> onClick.run());
        return b;
    }

    /** Dashed frame of a place that can still receive a chord. */
    static void paintDashedFrame(Graphics2D g2, int w, int h, int arc, Color color) {
        g2.setColor(color);
        g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[]{4f, 3f}, 0f));
        g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, arc, arc));
    }

    /** Place of a sequence that has no chord yet. */
    @SuppressWarnings("serial")
    static final class EmptyPlace extends JComponent {
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                paintDashedFrame(g2, getWidth(), getHeight(), StudioTheme.CONTROL_ARC, StudioTheme.BORDER);
            } finally {
                g2.dispose();
            }
        }
    }

    /** "+" inside a dashed frame. */
    @SuppressWarnings("serial")
    static final class PlusButton extends RoundedButton {
        private boolean hover;

        PlusButton(String name, Runnable onClick) {
            setFilled(false);
            setBorder(BorderFactory.createEmptyBorder());
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(name);
            addActionListener(e -> onClick.run());
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int arc = Math.min(StudioTheme.CONTROL_ARC, getHeight());
                if (hover && isEnabled()) {
                    g2.setColor(StudioTheme.ACCENT);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
                }
                paintDashedFrame(g2, getWidth(), getHeight(), arc, isEnabled() ? StudioTheme.MUTED : StudioTheme.BORDER);
                g2.setColor(isEnabled() ? StudioTheme.FG : StudioTheme.BORDER);
                g2.setStroke(StudioTheme.STROKE_1_6_ROUND);
                float cx = getWidth() / 2f;
                float cy = getHeight() / 2f;
                g2.draw(new Line2D.Float(cx - 5, cy, cx + 5, cy));
                g2.draw(new Line2D.Float(cx, cy - 5, cx, cy + 5));
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    // --- Mini voicing ---

    /** The notes of a chord as short bars placed like the keys of the piano, coloured by hand. */
    static void paintVoicing(Graphics2D g2, VoicedChord chord, Rectangle r) {
        g2.setColor(StudioTheme.BORDER);
        g2.fillRect(r.x, r.y + r.height - 1, r.width, 1);
        int bar = r.width < 110 ? 4 : 5;
        double step = (r.width - bar) / (double) (NoteName.PIANO_MAX - NoteName.PIANO_MIN);
        for (ChordTone tone : chord.tones()) {
            int x = r.x + (int) Math.round((tone.midi() - NoteName.PIANO_MIN) * step);
            g2.setColor(StudioTheme.colorForHand(tone.hand()));
            g2.fillRoundRect(x, r.y, bar, r.height - 1, 3, 3);
        }
    }

    // --- Chord card ---

    /**
     * Card of one chord: degree, root, suffix and mini voicing. A hidden card keeps its place and
     * shows a question mark.
     */
    @SuppressWarnings("serial")
    static final class ChordCard extends RoundedButton {
        private VoicedChord chord;
        private String caption = "";
        private String note = "";
        private boolean concealed;
        private boolean selected;
        private boolean hover;

        ChordCard(Runnable onClick) {
            setArc(StudioTheme.CARD_ARC);
            setFilled(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addActionListener(e -> onClick.run());
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        void show(VoicedChord chord, String caption, boolean selected) {
            show(chord, caption, "", selected, false);
        }

        /** @param note small text at the top right corner, such as the positions in a sequence */
        void show(VoicedChord chord, String caption, String note, boolean selected, boolean concealed) {
            this.chord = chord;
            this.caption = caption;
            this.note = note;
            this.selected = selected;
            this.concealed = concealed;
            getAccessibleContext().setAccessibleName(caption + ", " + (concealed ? "acorde escondido" : chord.symbol()));
            getAccessibleContext().setAccessibleDescription(selected ? "selecionado" : null);
            repaint();
        }

        String symbol() {
            return concealed ? "?" : chord.symbol();
        }

        boolean isShownSelected() {
            return selected;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int w = getWidth();
                int h = getHeight();
                int arc = Math.min(getArc(), h);
                g2.setColor(hover ? StudioTheme.surfaceTint(StudioTheme.CARD, StudioTheme.ACCENT, 0.45f) : StudioTheme.CARD);
                g2.fillRoundRect(0, 0, w, h, arc, arc);
                g2.setColor(selected ? StudioTheme.FG : StudioTheme.BORDER);
                float line = selected ? 2f : 1f;
                g2.setStroke(selected ? StudioTheme.STROKE_2 : StudioTheme.STROKE_1);
                g2.draw(new RoundRectangle2D.Float(line / 2, line / 2, w - line, h - line, arc, arc));
                if (chord != null) {
                    if (h >= 104) {
                        paintTall(g2, w, h);
                    } else {
                        paintLow(g2, w, h);
                    }
                }
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }

        private void paintTall(Graphics2D g2, int w, int h) {
            int pad = w < 130 ? 10 : 14;
            int inner = w - 2 * pad;
            g2.setColor(StudioTheme.MUTED);
            drawFitted(g2, caption, StudioTheme.FONT_UI_SM, pad, 24, inner);
            g2.setColor(StudioTheme.FG);
            drawFitted(g2, concealed ? "?" : rootOf(chord.symbol()), StudioTheme.FONT_UI_BOLD.deriveFont(30f), pad, 54, inner);
            if (!concealed) {
                drawFitted(g2, suffixOf(chord.symbol()), StudioTheme.FONT_UI_BOLD.deriveFont(15f), pad, 75, inner);
                paintVoicing(g2, chord, new Rectangle(pad, h - 35, inner, 23));
            }
        }

        private void paintLow(Graphics2D g2, int w, int h) {
            int pad = 14;
            int voicing = Math.max(60, Math.min(130, w / 3));
            int inner = w - 3 * pad - voicing;
            g2.setColor(StudioTheme.MUTED);
            int captionWidth = drawFitted(g2, caption, StudioTheme.FONT_UI_SM, pad, 24, inner);
            if (!note.isEmpty()) {
                g2.setColor(StudioTheme.FG);
                drawFitted(g2, note, StudioTheme.FONT_MONO_BOLD, pad + captionWidth + 10, 24, inner - captionWidth - 10);
            }
            g2.setColor(StudioTheme.FG);
            drawFitted(g2, symbol(), StudioTheme.FONT_UI_BOLD.deriveFont(21f), pad, h / 2 + 18, inner);
            if (!concealed) {
                paintVoicing(g2, chord, new Rectangle(w - pad - voicing, h / 2 - 12, voicing, 24));
            }
        }
    }

    // --- Bars with beats ---

    /** One block per bar, with a dash for each beat. The current bar is filled as it is played. */
    @SuppressWarnings("serial")
    static final class BarStrip extends JPanel {
        private static final int GAP = 6;
        private final IntConsumer onPick;

        BarStrip(IntConsumer onPick) {
            super(null);
            this.onPick = onPick;
            setBackground(StudioTheme.BG);
        }

        void setBars(List<String> symbols, List<Integer> beats) {
            while (getComponentCount() > symbols.size()) {
                remove(getComponentCount() - 1);
            }
            while (getComponentCount() < symbols.size()) {
                int index = getComponentCount();
                add(new Bar(() -> onPick.accept(index)));
            }
            for (int i = 0; i < symbols.size(); i++) {
                bar(i).show(i, symbols.get(i), beats.get(i));
            }
            revalidate();
            repaint();
        }

        /** @param litBeats beats already played in the active bar; the others show none */
        void setActive(int index, int litBeats) {
            for (int i = 0; i < getComponentCount(); i++) {
                bar(i).setProgress(i == index, i == index ? litBeats : 0);
            }
        }

        Bar bar(int index) {
            return (Bar) getComponent(index);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(getComponentCount() * 110, 56);
        }

        @Override
        public void doLayout() {
            int n = getComponentCount();
            for (int i = 0; i < n; i++) {
                int from = i * (getWidth() + GAP) / n;
                int to = (i + 1) * (getWidth() + GAP) / n - GAP;
                getComponent(i).setBounds(from, 0, to - from, getHeight());
            }
        }

        static final class Bar extends RoundedButton {
            private String symbol = "";
            private int beats = 4;
            private boolean active;
            private int lit;

            private Bar(Runnable onClick) {
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                addActionListener(e -> onClick.run());
            }

            private void show(int index, String symbol, int beats) {
                this.symbol = symbol;
                this.beats = beats;
                getAccessibleContext().setAccessibleName("Compasso " + (index + 1) + ", " + symbol);
            }

            private void setProgress(boolean active, int lit) {
                if (this.active != active || this.lit != lit) {
                    this.active = active;
                    this.lit = lit;
                    getAccessibleContext().setAccessibleDescription(active ? "atual" : null);
                    repaint();
                }
            }

            boolean isActive() {
                return active;
            }

            int litBeats() {
                return lit;
            }

            String symbol() {
                return symbol;
            }

            @Override
            protected void paintComponent(Graphics g) {
                setBackground(active ? StudioTheme.PRIMARY : StudioTheme.CARD);
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    StudioTheme.applyHints(g2);
                    Color ink = active ? StudioTheme.PRIMARY_FG : StudioTheme.FG;
                    int pad = getWidth() < 130 ? 9 : 14;
                    int inner = getWidth() - 2 * pad;
                    g2.setColor(ink);
                    drawFitted(g2, symbol, StudioTheme.FONT_UI_BOLD.deriveFont(17f), pad, 28, inner);
                    Color off = StudioTheme.surfaceTint(getBackground(), ink, 0.24f);
                    int gap = inner < 90 ? 3 : 4;
                    for (int k = 0; k < beats; k++) {
                        int from = k * (inner + gap) / beats;
                        int to = (k + 1) * (inner + gap) / beats - gap;
                        g2.setColor(active && k < lit ? ink : off);
                        g2.fillRoundRect(pad + from, getHeight() - 15, to - from, 5, 5, 5);
                    }
                } finally {
                    g2.dispose();
                }
            }
        }
    }

    // --- Popover content ---

    /** Column on a card surface, for the content of a popover. */
    static ViewLayout.Column popoverBody() {
        ViewLayout.Column body = new ViewLayout.Column(StudioTheme.CARD);
        body.setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));
        return body;
    }

    static JLabel caption(String text) {
        return StudioComponents.plainLabel(text, StudioTheme.FONT_UI_SM, StudioTheme.MUTED);
    }

    static JLabel heading(String text) {
        return StudioComponents.plainLabel(text, StudioTheme.FONT_TITLE.deriveFont(16f), StudioTheme.FG);
    }

    /** Label over a value, as in "Depois" over the next chord. */
    static JPanel stacked(JComponent top, JComponent bottom, int gap) {
        ViewLayout.Column column = new ViewLayout.Column(StudioTheme.BG);
        column.add(top, 0);
        column.add(bottom, gap);
        return column;
    }

    /** Keeps a component at a fixed width inside a row, whatever its content asks for. */
    static <T extends Component> T fixedWidth(T c, int width) {
        c.setPreferredSize(new Dimension(width, Math.max(c.getPreferredSize().height, StudioTheme.CONTROL_HEIGHT)));
        return c;
    }
}
