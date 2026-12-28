package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioComponents.RoundedButton;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.text.View;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * Layout and widgets shared by the study screens (Aulas, Ouvido, Condução and Arpejos): flat rows that
 * know their height for a given width, large chord names and choice chips.
 */
final class StudyKit {

    /** Distance from the window edge, the same as the page bar. */
    static final int SIDE = 20;

    /** Below this width the screens use their narrow version. */
    private static final int NARROW = 1180;

    private static final JLabel PROBE = new JLabel();

    private StudyKit() {
    }

    /** Component whose height depends on the width it gets. */
    interface WidthAware {
        int heightFor(int width);
    }

    static int heightOf(Component c, int width) {
        return c instanceof WidthAware w ? w.heightFor(width) : c.getPreferredSize().height;
    }

    static boolean isNarrow(int width) {
        return width < NARROW;
    }

    /** Width of the scroll pane around a view, known before the view itself is laid out. */
    static int viewportWidth(Component view) {
        Container viewport = SwingUtilities.getAncestorOfClass(JViewport.class, view);
        int width = viewport == null ? view.getWidth() : viewport.getWidth();
        return width > 0 ? width : 980;
    }

    // --- Layout ---

    /** Children stacked from the top, each as wide as the column. One of them may take the space left. */
    @SuppressWarnings("serial")
    static class Column extends JPanel implements WidthAware {
        private final Map<Component, Integer> gaps = new HashMap<>();
        private Component fill;

        Column() {
            super(null);
            setBackground(StudioTheme.BG);
        }

        Column row(JComponent c, int gapAbove) {
            gaps.put(c, gapAbove);
            add(c);
            return this;
        }

        /** Adds the child that takes all the height left, and at least its minimum height. */
        Column fill(JComponent c, int gapAbove) {
            fill = c;
            return row(c, gapAbove);
        }

        void setGap(Component c, int gapAbove) {
            gaps.put(c, gapAbove);
        }

        private int heightOfChild(Component c, int width) {
            return c == fill ? c.getMinimumSize().height : heightOf(c, width);
        }

        @Override
        public int heightFor(int width) {
            Insets in = getInsets();
            int inner = width - in.left - in.right;
            int h = in.top + in.bottom;
            for (Component c : getComponents()) {
                if (c.isVisible()) {
                    h += gaps.getOrDefault(c, 0) + heightOfChild(c, inner);
                }
            }
            return h;
        }

        @Override
        public Dimension getPreferredSize() {
            int width = viewportWidth(this);
            return new Dimension(width, heightFor(width));
        }

        @Override
        public void doLayout() {
            Insets in = getInsets();
            int inner = getWidth() - in.left - in.right;
            int spare = Math.max(0, getHeight() - heightFor(getWidth()));
            int y = in.top;
            for (Component c : getComponents()) {
                if (!c.isVisible()) {
                    continue;
                }
                int h = heightOfChild(c, inner) + (c == fill ? spare : 0);
                y += gaps.getOrDefault(c, 0);
                c.setBounds(in.left, y, inner, h);
                y += h;
            }
        }
    }

    /** Two columns side by side; the left one takes {@code share} of the width. */
    @SuppressWarnings("serial")
    static final class Halves extends JPanel implements WidthAware {
        private final JComponent left;
        private final JComponent right;
        private final double share;
        private final int gap;

        Halves(JComponent left, JComponent right, double share, int gap) {
            super(null);
            this.left = left;
            this.right = right;
            this.share = share;
            this.gap = gap;
            setBackground(StudioTheme.BG);
            add(left);
            add(right);
        }

        private int leftWidth(int width) {
            return (int) Math.round((width - gap) * share);
        }

        @Override
        public int heightFor(int width) {
            int l = leftWidth(width);
            return Math.max(heightOf(left, l), heightOf(right, width - gap - l));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(getWidth(), heightFor(getWidth()));
        }

        @Override
        public void doLayout() {
            int l = leftWidth(getWidth());
            left.setBounds(0, 0, l, getHeight());
            right.setBounds(l + gap, 0, getWidth() - gap - l, getHeight());
        }
    }

    /** One line with a group at each side. What does not fit continues on the next line. */
    @SuppressWarnings("serial")
    static class Line extends JPanel implements WidthAware {
        private final int gap;
        private final List<Component> right = new ArrayList<>();

        Line(int gap) {
            super(null);
            this.gap = gap;
            setBackground(StudioTheme.BG);
        }

        Line left(JComponent... items) {
            for (JComponent c : items) {
                add(c);
            }
            return this;
        }

        Line right(JComponent... items) {
            for (JComponent c : items) {
                add(c);
                right.add(c);
            }
            return this;
        }

        @Override
        public void removeAll() {
            right.clear();
            super.removeAll();
        }

        /** Places the children for a width and returns the total height. */
        private int place(int width, Map<Component, Rectangle> out) {
            List<List<Component>> lines = new ArrayList<>();
            List<Integer> used = new ArrayList<>();
            boolean inRight = false;
            for (Component c : getComponents()) {
                if (!c.isVisible()) {
                    continue;
                }
                int w = Math.min(width, c.getPreferredSize().width);
                boolean first = lines.isEmpty();
                if (!first && !inRight && right.contains(c)) {
                    inRight = true;
                    // The right group stays together: it moves down as a whole.
                    first = used.getLast() + gap + widthOf(right) > width;
                }
                if (first || used.getLast() + gap + w > width) {
                    lines.add(new ArrayList<>());
                    used.add(-gap);
                }
                lines.getLast().add(c);
                used.set(used.size() - 1, used.getLast() + gap + w);
            }
            int y = 0;
            for (int i = 0; i < lines.size(); i++) {
                int h = 0;
                for (Component c : lines.get(i)) {
                    h = Math.max(h, c.getPreferredSize().height);
                }
                int x = 0;
                boolean pushed = false;
                for (Component c : lines.get(i)) {
                    Dimension d = c.getPreferredSize();
                    if (!pushed && right.contains(c)) {
                        pushed = true;
                        x += width - used.get(i);
                    }
                    int w = Math.min(width, d.width);
                    out.put(c, new Rectangle(x, y + (h - d.height) / 2, w, d.height));
                    x += w + gap;
                }
                y += h + (i < lines.size() - 1 ? 8 : 0);
            }
            return y;
        }

        private int widthOf(List<Component> items) {
            int w = -gap;
            for (Component c : items) {
                if (c.isVisible()) {
                    w += gap + c.getPreferredSize().width;
                }
            }
            return Math.max(0, w);
        }

        @Override
        public int heightFor(int width) {
            return place(width, new HashMap<>());
        }

        @Override
        public Dimension getPreferredSize() {
            int width = widthOf(List.of(getComponents()));
            return new Dimension(width, heightFor(width));
        }

        @Override
        public void doLayout() {
            Map<Component, Rectangle> bounds = new HashMap<>();
            place(getWidth(), bounds);
            bounds.forEach(Component::setBounds);
        }
    }

    /** Equal columns that reach both edges, unlike a grid layout, which centres the pixels left over. */
    @SuppressWarnings("serial")
    static class EvenRow extends JPanel {
        private final int gap;

        EvenRow(int gap) {
            super(null);
            this.gap = gap;
            setBackground(StudioTheme.BG);
        }

        @Override
        public Dimension getPreferredSize() {
            int h = 0;
            for (Component c : getComponents()) {
                h = Math.max(h, c.getPreferredSize().height);
            }
            return new Dimension(getComponentCount() * 50, h);
        }

        @Override
        public void doLayout() {
            int n = getComponentCount();
            double w = (getWidth() + gap) / (double) n;
            for (int i = 0; i < n; i++) {
                int x = (int) Math.round(i * w);
                getComponent(i).setBounds(x, 0, (int) Math.round((i + 1) * w) - gap - x, getHeight());
            }
        }
    }

    /** Wrapped plain text that grows with its content. */
    @SuppressWarnings("serial")
    static final class Paragraph extends JTextArea implements WidthAware {
        private final int minLines;

        Paragraph(Font font, Color color, int minLines) {
            this.minLines = minLines;
            setFont(font);
            setForeground(color);
            setOpaque(false);
            setEditable(false);
            setFocusable(false);
            setCursor(Cursor.getDefaultCursor());
            setLineWrap(true);
            setWrapStyleWord(true);
            setBorder(BorderFactory.createEmptyBorder());
            setMargin(new Insets(0, 0, 0, 0));
        }

        @Override
        public int heightFor(int width) {
            View root = getUI().getRootView(this);
            root.setSize(width, Short.MAX_VALUE);
            return (int) Math.ceil(Math.max(minLines * getRowHeight(), root.getPreferredSpan(View.Y_AXIS)));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(getWidth(), heightFor(Math.max(1, getWidth())));
        }
    }

    // --- Text drawn as an icon ---

    private record Run(String text, Font font, Color color) {
    }

    /** Text in several sizes on one baseline, optionally followed by a chevron. */
    static final class RichText implements Icon {
        private final List<Run> runs = new ArrayList<>();
        private int width;
        private int size;
        private int chevron;

        RichText add(String text, Font font, Color color) {
            if (text != null && !text.isEmpty()) {
                runs.add(new Run(text, font, color));
                width += PROBE.getFontMetrics(font).stringWidth(text);
                size = Math.max(size, font.getSize());
            }
            return this;
        }

        RichText chevron(int length) {
            chevron = length;
            return this;
        }

        @Override
        public int getIconWidth() {
            return width + (chevron == 0 ? 0 : 14 + chevron);
        }

        @Override
        public int getIconHeight() {
            return Math.round(size * 1.12f);
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int baseline = y + Math.round(size * 0.86f);
                int at = x;
                for (Run run : runs) {
                    g2.setFont(run.font());
                    g2.setColor(run.color());
                    g2.drawString(run.text(), at, baseline);
                    at += PROBE.getFontMetrics(run.font()).stringWidth(run.text());
                }
                if (chevron > 0) {
                    double top = baseline - size * 0.36 - chevron * 0.25;
                    Path2D.Double p = new Path2D.Double();
                    p.moveTo(at + 14, top);
                    p.lineTo(at + 14 + chevron / 2.0, top + chevron / 2.0);
                    p.lineTo(at + 14 + chevron, top);
                    g2.setColor(StudioTheme.FG);
                    g2.setStroke(StudioTheme.STROKE_2);
                    g2.draw(p);
                }
            } finally {
                g2.dispose();
            }
        }
    }

    /** Chord name with a large root and a smaller quality. */
    static RichText chordName(String symbol, int size) {
        NoteName.ChordSymbolParts parts = NoteName.formatChordParts(symbol);
        Font root = StudioTheme.FONT_DISPLAY.deriveFont((float) size);
        Font rest = StudioTheme.FONT_UI.deriveFont(Math.max(12f, size * 0.58f));
        String bass = parts.bass().isEmpty() ? "" : "/" + parts.bass();
        return new RichText()
                .add(parts.root(), root, StudioTheme.FG)
                .add(parts.quality() + bass, rest, StudioTheme.FG);
    }

    // --- Buttons ---

    /** Outlined button without fill, the secondary action of the study screens. */
    static RoundedButton outlineButton(String text, Icon icon) {
        RoundedButton b = new RoundedButton(text, icon);
        // The look and feel would widen short texts.
        b.putClientProperty("JComponent.minimumWidth", 0);
        b.putClientProperty("html.disable", Boolean.TRUE);
        b.setFont(StudioTheme.FONT_UI);
        b.setIconTextGap(8);
        b.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setChosen(b, false, false);
        b.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (b.isEnabled() && !isChosen(b)) {
                    b.setBackground(StudioTheme.ACCENT);
                    b.setFilled(true);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!isChosen(b)) {
                    b.setFilled(false);
                }
            }
        });
        return b;
    }

    static RoundedButton iconButton(Icon icon, String name, int size) {
        RoundedButton b = outlineButton("", icon);
        b.setToolTipText(name);
        b.setBorder(BorderFactory.createEmptyBorder());
        b.setPreferredSize(new Dimension(size, size));
        return b;
    }

    /** Gives a button a fixed height and side padding. */
    static <B extends javax.swing.JButton> B sized(B button, int height, int padding) {
        button.setBorder(BorderFactory.createEmptyBorder(0, padding, 0, padding));
        Dimension d = button.getPreferredSize();
        button.setPreferredSize(new Dimension(d.width, height));
        return button;
    }

    private static final String CHOSEN = "voicinglab.chosen";

    static boolean isChosen(JComponent b) {
        return Boolean.TRUE.equals(b.getClientProperty(CHOSEN));
    }

    /** Solid accent when chosen; otherwise a bare or outlined button. */
    static void setChosen(RoundedButton b, boolean chosen, boolean quiet) {
        b.putClientProperty(CHOSEN, chosen);
        b.setFilled(chosen);
        b.setBackground(chosen ? StudioTheme.PRIMARY : StudioTheme.ACCENT);
        b.setForeground(chosen ? StudioTheme.PRIMARY_FG : StudioTheme.FG);
        b.setOutlineColor(chosen ? StudioTheme.PRIMARY : quiet ? null : StudioTheme.BORDER);
        b.getAccessibleContext().setAccessibleDescription(chosen ? "selecionado" : null);
    }

    /** Row of options, one of them chosen. */
    @SuppressWarnings("serial")
    static final class Chips extends Line {
        private final boolean quiet;
        private final IntConsumer onChoose;
        private final List<RoundedButton> buttons = new ArrayList<>();
        private int chosen;

        /** @param quiet the options that are not chosen have no outline */
        Chips(List<String> labels, int chosen, boolean quiet, IntConsumer onChoose) {
            super(quiet ? 2 : 6);
            this.quiet = quiet;
            this.onChoose = onChoose;
            setLabels(labels);
            setChosen(chosen);
        }

        void setLabels(List<String> labels) {
            if (labels.size() != buttons.size()) {
                removeAll();
                buttons.clear();
                for (int i = 0; i < labels.size(); i++) {
                    final int index = i;
                    RoundedButton b = outlineButton("", null);
                    b.setFont(StudioTheme.FONT_UI_BOLD);
                    b.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
                    b.addActionListener(e -> onChoose.accept(index));
                    buttons.add(b);
                    left(b);
                }
            }
            for (int i = 0; i < labels.size(); i++) {
                buttons.get(i).setText(labels.get(i));
            }
            setChosen(chosen);
            revalidate();
        }

        void setChosen(int index) {
            chosen = index;
            for (int i = 0; i < buttons.size(); i++) {
                StudyKit.setChosen(buttons.get(i), i == index, quiet);
            }
        }

        int getChosen() {
            return chosen;
        }

        List<RoundedButton> buttons() {
            return buttons;
        }
    }

    // --- Drawing ---

    /** X of the middle of a key of the piano, in the coordinates of a drawing placed above it. */
    static int keyX(PianoDockPanel dock, JComponent drawing, int midi) {
        int x = dock.keyCenterX(midi);
        return SwingUtilities.getRoot(dock) == null || SwingUtilities.getRoot(dock) != SwingUtilities.getRoot(drawing)
                ? x : SwingUtilities.convertPoint(dock, x, 0, drawing).x;
    }

    /** Draws {@code text} centred on {@code x}. */
    static void centred(Graphics2D g2, String text, int x, int baseline) {
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text, x - fm.stringWidth(text) / 2, baseline);
    }

    /** Shortens a text with an ellipsis so that it fits. */
    static String fit(String text, FontMetrics fm, int width) {
        if (fm.stringWidth(text) <= width) {
            return text;
        }
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end).stripTrailing() + "…") > width) {
            end--;
        }
        return text.substring(0, end).stripTrailing() + "…";
    }

    /** Drops whole clauses from the end before it cuts a word. */
    static String fitClauses(String text, FontMetrics fm, int width) {
        String kept = text;
        while (fm.stringWidth(kept) > width && kept.lastIndexOf(", ") > 0) {
            kept = kept.substring(0, kept.lastIndexOf(", "));
        }
        return fit(kept, fm, width);
    }

    /** "1 semitom", "2 semitons". */
    static String count(int n, String one, String many) {
        return n + " " + (n == 1 ? one : many);
    }

    static JLabel label(String text, Font font, Color color) {
        return StudioComponents.plainLabel(text, font, color);
    }
}
