package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Small layout kit of the study screens: columns, stacks and rows whose height follows the width they get, wrapped
 * text, and type that scales with the window. Everything sits directly on the page, without cards.
 */
final class StudyLayout {

    static final int SIDE = 20;
    private static final String GAP = "study.gap";
    private static final String STRETCH = "study.stretch";

    private StudyLayout() {
    }

    /** Component whose height depends on its width. */
    interface FitsWidth {
        int heightFor(int width);
    }

    static int heightOf(Component c, int width) {
        return c instanceof FitsWidth f ? f.heightFor(width) : c.getPreferredSize().height;
    }

    /** Font size following the window width, like the clamp() of the design. */
    static float scaled(Component c, float min, float percent, float max) {
        Window window = SwingUtilities.getWindowAncestor(c);
        float width = window == null || window.getWidth() == 0 ? 1280 : window.getWidth();
        return Math.round(Math.max(min, Math.min(max, width * percent / 100)));
    }

    // --- Containers ---

    @SuppressWarnings("serial")
    private abstract static class FluidPanel extends JPanel implements FitsWidth {
        FluidPanel() {
            super(null);
            setBackground(StudioTheme.BG);
        }

        /** Places the children, or only measures them, and returns the height used without the insets. */
        abstract int arrange(int width, boolean apply);

        @Override
        public int heightFor(int width) {
            Insets in = getInsets();
            return arrange(width - in.left - in.right, false) + in.top + in.bottom;
        }

        @Override
        public void doLayout() {
            Insets in = getInsets();
            arrange(getWidth() - in.left - in.right, true);
        }

        @Override
        public Dimension getPreferredSize() {
            Component viewport = SwingUtilities.getAncestorOfClass(JViewport.class, this);
            int width = viewport != null && viewport.getWidth() > 0 ? viewport.getWidth()
                    : getWidth() > 0 ? getWidth() : 900;
            return new Dimension(width, heightFor(width));
        }

        void place(Component c, int x, int y, int width, int height) {
            Insets in = getInsets();
            c.setBounds(in.left + x, in.top + y, width, height);
        }
    }

    /** Children one below the other, aligned to the left. */
    @SuppressWarnings("serial")
    static class Stack extends FluidPanel {

        /** Adds a child {@code gap} pixels below the previous visible one. */
        final <T extends JComponent> T put(T child, int gap) {
            child.putClientProperty(GAP, gap);
            add(child);
            return child;
        }

        /** Same as {@link #put}, using the whole width. */
        final <T extends JComponent> T fill(T child, int gap) {
            child.putClientProperty(STRETCH, Boolean.TRUE);
            return put(child, gap);
        }

        @Override
        int arrange(int width, boolean apply) {
            int y = 0;
            boolean first = true;
            for (Component c : getComponents()) {
                if (!c.isVisible()) {
                    continue;
                }
                JComponent child = (JComponent) c;
                boolean whole = c instanceof FitsWidth || child.getClientProperty(STRETCH) != null;
                int w = whole ? width : Math.min(width, c.getPreferredSize().width);
                y += first ? 0 : (Integer) child.getClientProperty(GAP);
                first = false;
                int h = heightOf(c, w);
                if (apply) {
                    place(c, 0, y, w, h);
                }
                y += h;
            }
            return y;
        }
    }

    /** Root of a screen: page padding, and a second pass when its width changes. */
    @SuppressWarnings("serial")
    static class Page extends Stack {
        Page() {
            setBorder(BorderFactory.createEmptyBorder(10, SIDE, 10, SIDE));
        }

        @Override
        public void setBounds(int x, int y, int width, int height) {
            boolean changed = width != getWidth();
            super.setBounds(x, y, width, height);
            if (changed) {
                SwingUtilities.invokeLater(this::revalidate);
            }
        }
    }

    /** Side by side children sharing the width by weight. */
    @SuppressWarnings("serial")
    static final class Columns extends FluidPanel {
        private final int gap;
        private final double[] weights;

        Columns(int gap, double... weights) {
            this.gap = gap;
            this.weights = weights.clone();
        }

        @Override
        int arrange(int width, boolean apply) {
            double total = 0;
            for (double w : weights) {
                total += w;
            }
            int free = width - gap * (weights.length - 1);
            int x = 0;
            int tallest = 0;
            for (int i = 0; i < getComponentCount(); i++) {
                Component c = getComponent(i);
                int w = (int) (free * weights[i] / total);
                int h = heightOf(c, w);
                if (apply) {
                    place(c, x, 0, w, h);
                }
                x += w + gap;
                tallest = Math.max(tallest, h);
            }
            return tallest;
        }
    }

    /** Children on one line, wrapping when needed. Those added with {@link #end} stick to the right edge. */
    @SuppressWarnings("serial")
    static final class Row extends FluidPanel {
        private static final String END = "study.end";
        private final int gap;

        Row(int gap) {
            this.gap = gap;
        }

        <T extends JComponent> T put(T child) {
            add(child);
            return child;
        }

        <T extends JComponent> T end(T child) {
            child.putClientProperty(END, Boolean.TRUE);
            add(child);
            return child;
        }

        @Override
        int arrange(int width, boolean apply) {
            List<Component> line = new ArrayList<>();
            int used = 0;
            int y = 0;
            for (Component c : getComponents()) {
                if (!c.isVisible()) {
                    continue;
                }
                int w = c.getPreferredSize().width;
                if (!line.isEmpty() && used + gap + w > width) {
                    y += finish(line, width, y, apply) + gap;
                    line.clear();
                    used = 0;
                }
                used += (line.isEmpty() ? 0 : gap) + w;
                line.add(c);
            }
            return line.isEmpty() ? 0 : y + finish(line, width, y, apply);
        }

        private int finish(List<Component> line, int width, int y, boolean apply) {
            int height = 0;
            int trailing = -gap;
            for (Component c : line) {
                Dimension d = c.getPreferredSize();
                height = Math.max(height, d.height);
                if (((JComponent) c).getClientProperty(END) != null) {
                    trailing += d.width + gap;
                }
            }
            if (apply) {
                int x = 0;
                int right = width - trailing;
                for (Component c : line) {
                    Dimension d = c.getPreferredSize();
                    int w = Math.min(width, d.width);
                    int top = y + (height - d.height) / 2;
                    if (((JComponent) c).getClientProperty(END) != null) {
                        place(c, Math.max(x, right), top, w, d.height);
                        right += w + gap;
                    } else {
                        place(c, x, top, w, d.height);
                        x += w + gap;
                    }
                }
            }
            return height;
        }
    }

    // --- Text ---

    /** Greedy word wrap. Always returns at least one line. */
    static List<String> wrap(String text, FontMetrics fm, int width) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.trim().split("\\s+")) {
            if (!line.isEmpty() && fm.stringWidth(line + " " + word) > width) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.isEmpty() ? "" : " ").append(word);
        }
        lines.add(line.toString());
        return lines;
    }

    /** Cuts {@code text} with an ellipsis when it is wider than {@code width}. */
    static String clip(String text, FontMetrics fm, int width) {
        if (fm.stringWidth(text) <= width) {
            return text;
        }
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end).stripTrailing() + "\u2026") > width) {
            end--;
        }
        return text.substring(0, end).stripTrailing() + "\u2026";
    }

    /** Wrapped plain text. */
    @SuppressWarnings("serial")
    static final class TextBlock extends JComponent implements FitsWidth {
        private final float lineHeight;
        private String text = "";
        private int minLines;
        private int maxChars = Integer.MAX_VALUE;
        private boolean balanced;
        private float[] scale;

        TextBlock(Font font, Color color, float lineHeight) {
            this.lineHeight = lineHeight;
            setFont(font);
            setForeground(color);
        }

        /** Headline that follows the window width and breaks into lines of similar length. */
        static TextBlock headline(float min, float percent, float max) {
            TextBlock block = new TextBlock(StudioTheme.FONT_DISPLAY, StudioTheme.FG, 1.12f);
            block.scale = new float[]{min, percent, max};
            block.balanced = true;
            return block;
        }

        TextBlock minLines(int lines) {
            minLines = lines;
            return this;
        }

        /** Longest comfortable line, in characters. */
        TextBlock maxChars(int chars) {
            maxChars = chars;
            return this;
        }

        void setText(String value) {
            String next = value == null ? "" : value;
            if (!next.equals(text)) {
                text = next;
                getAccessibleContext().setAccessibleName(text);
                revalidate();
                repaint();
            }
        }

        String getText() {
            return text;
        }

        private Font sized() {
            return scale == null ? getFont() : getFont().deriveFont(scaled(this, scale[0], scale[1], scale[2]));
        }

        private List<String> lines(FontMetrics fm, int width) {
            int limit = maxChars == Integer.MAX_VALUE ? width : Math.min(width, maxChars * fm.stringWidth("0"));
            List<String> lines = wrap(text, fm, limit);
            if (!balanced || lines.size() == 1) {
                return lines;
            }
            int low = limit / 2;
            int high = limit;
            while (high - low > 4) {
                int middle = (low + high) / 2;
                if (wrap(text, fm, middle).size() > lines.size()) {
                    low = middle;
                } else {
                    high = middle;
                }
            }
            return wrap(text, fm, high);
        }

        private int step(Font font) {
            return Math.round(font.getSize2D() * lineHeight);
        }

        @Override
        public int heightFor(int width) {
            Font font = sized();
            int count = text.isEmpty() ? 0 : lines(getFontMetrics(font), width).size();
            return Math.max(minLines, count) * step(font);
        }

        @Override
        public Dimension getPreferredSize() {
            Font font = sized();
            return new Dimension(getFontMetrics(font).stringWidth(text) + 1, Math.max(1, minLines) * step(font));
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (text.isEmpty()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                Font font = sized();
                g2.setFont(font);
                g2.setColor(getForeground());
                FontMetrics fm = g2.getFontMetrics();
                int step = step(font);
                int y = (step - fm.getAscent() - fm.getDescent()) / 2 + fm.getAscent();
                for (String line : lines(getFontMetrics(font), getWidth())) {
                    g2.drawString(line, 0, y);
                    y += step;
                }
            } finally {
                g2.dispose();
            }
        }

        @Override
        public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new AccessibleJComponent() {
                    @Override
                    public AccessibleRole getAccessibleRole() {
                        return AccessibleRole.LABEL;
                    }
                };
            }
            return accessibleContext;
        }
    }

    /** Chord symbol with a large root and a smaller suffix on the same baseline. */
    @SuppressWarnings("serial")
    static final class ChordLabel extends JComponent {
        private final float min;
        private final float percent;
        private final float max;
        private String root = "";
        private String suffix = "";

        ChordLabel(float min, float percent, float max) {
            this.min = min;
            this.percent = percent;
            this.max = max;
            setForeground(StudioTheme.FG);
        }

        void setSymbol(String symbol) {
            NoteName.ChordSymbolParts parts = NoteName.formatChordParts(symbol);
            root = parts.root();
            suffix = parts.quality() + (parts.bass().isEmpty() ? "" : "/" + parts.bass());
            getAccessibleContext().setAccessibleName(symbol);
            revalidate();
            repaint();
        }

        private Font big() {
            return StudioTheme.FONT_DISPLAY.deriveFont(scaled(this, min, percent, max));
        }

        private Font small() {
            return StudioTheme.FONT_UI.deriveFont(big().getSize2D() * 0.58f);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(getFontMetrics(big()).stringWidth(root) + getFontMetrics(small()).stringWidth(suffix) + 4,
                    Math.round(big().getSize2D() * 1.08f));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                g2.setColor(getForeground());
                Font big = big();
                int baseline = Math.round(big.getSize2D() * 0.85f);
                g2.setFont(big);
                g2.drawString(root, 0, baseline);
                int x = g2.getFontMetrics().stringWidth(root) + 1;
                g2.setFont(small());
                g2.drawString(suffix, x, baseline);
            } finally {
                g2.dispose();
            }
        }

        @Override
        public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new AccessibleJComponent() {
                    @Override
                    public AccessibleRole getAccessibleRole() {
                        return AccessibleRole.LABEL;
                    }
                };
            }
            return accessibleContext;
        }
    }

    // --- Buttons ---

    /** Gives a text button the height of the main actions of a screen. */
    static JButton tall(JButton button) {
        button.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));
        return button;
    }

    /** Same height as {@link #tall}, only an icon. */
    static JButton square(JButton button) {
        button.setBackground(StudioTheme.CARD);
        button.setPreferredSize(new Dimension(42, 42));
        return button;
    }

    /** Text action without a box, underlined. */
    static JButton link(String text) {
        JButton b = new StudioComponents.RoundedButton(text);
        ((StudioComponents.RoundedButton) b).setFilled(false);
        b.setFont(StudioTheme.FONT_UI.deriveFont(Map.of(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON)));
        b.setForeground(StudioTheme.FG);
        b.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    /**
     * Flat list row under a hairline: optional number, title, wrapped subtitle and something quiet at the right.
     */
    @SuppressWarnings("serial")
    static final class ListRow extends StudioComponents.RoundedButton implements FitsWidth {
        private static final int PAD = 8;
        private final Font titleFont;
        private String number = "";
        private String title = "";
        private String subtitle = "";
        private String note = "";
        private Icon mark;
        private boolean quiet;
        private boolean subtitleShown = true;
        private boolean hover;

        ListRow(Font titleFont, Runnable onClick) {
            this.titleFont = titleFont;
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

        void setTexts(String number, String title, String subtitle, String note) {
            this.number = number;
            this.title = title;
            this.subtitle = subtitle;
            this.note = note;
            nameForAccessibility();
            revalidate();
            repaint();
        }

        private void nameForAccessibility() {
            getAccessibleContext().setAccessibleName(
                    (number.isEmpty() ? "" : number + ". ") + title + (note.isEmpty() ? "" : ", " + note));
        }

        /** The row already has a name, so the tooltip must not replace it. */
        @Override
        public void setToolTipText(String text) {
            super.setToolTipText(text);
            nameForAccessibility();
        }

        /** Icon at the right, and whether the row is dimmed. */
        void setMark(Icon mark, boolean quiet) {
            this.mark = mark;
            this.quiet = quiet;
            repaint();
        }

        void setSubtitleShown(boolean shown) {
            subtitleShown = shown;
        }

        String title() {
            return title;
        }

        String subtitle() {
            return subtitle;
        }

        private int left() {
            return number.isEmpty() ? 0 : 27;
        }

        private int right() {
            return note.isEmpty() ? mark == null ? 0 : 24 : getFontMetrics(StudioTheme.FONT_UI_SM).stringWidth(note) + 20;
        }

        private List<String> subtitleLines(int width) {
            return subtitleShown && !subtitle.isEmpty()
                    ? wrap(subtitle, getFontMetrics(StudioTheme.FONT_UI_SM), width - left() - right())
                    : List.of();
        }

        private static int step(Font font) {
            return Math.round(font.getSize2D() * 1.3f);
        }

        @Override
        public int heightFor(int width) {
            int text = step(titleFont) + subtitleLines(width).size() * step(StudioTheme.FONT_UI_SM);
            return Math.max(StudioTheme.CONTROL_HEIGHT + 4, text + 2 * PAD);
        }

        @Override
        public Dimension getPreferredSize() {
            int width = Math.max(200, getWidth());
            return new Dimension(width, heightFor(width));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int w = getWidth();
                int h = getHeight();
                if (hover) {
                    g2.setColor(StudioTheme.SEGMENT_TRACK);
                    g2.fillRect(0, 1, w, h - 1);
                }
                g2.setColor(StudioTheme.BORDER);
                g2.fillRect(0, 0, w, 1);

                List<String> lines = subtitleLines(w);
                int small = step(StudioTheme.FONT_UI_SM);
                int y = (h - step(titleFont) - lines.size() * small) / 2;
                int room = w - left() - right();
                Font font = titleFont;
                while (font.getSize() > 12 && g2.getFontMetrics(font).stringWidth(title) > room) {
                    font = font.deriveFont(font.getSize2D() - 1);
                }
                g2.setFont(font);
                FontMetrics fm = g2.getFontMetrics();
                int baseline = y + (step(titleFont) - fm.getAscent() - fm.getDescent()) / 2 + fm.getAscent();
                g2.setColor(StudioTheme.MUTED);
                g2.drawString(number, 0, baseline);
                g2.setColor(quiet ? StudioTheme.MUTED : StudioTheme.FG);
                g2.drawString(clip(title, fm, room), left(), baseline);

                g2.setFont(StudioTheme.FONT_UI_SM);
                g2.setColor(StudioTheme.MUTED);
                FontMetrics sm = g2.getFontMetrics();
                if (!note.isEmpty()) {
                    g2.drawString(note, w - sm.stringWidth(note) - 2, baseline);
                }
                y += step(titleFont);
                for (String line : lines) {
                    g2.drawString(line, left(), y + (small - sm.getAscent() - sm.getDescent()) / 2 + sm.getAscent());
                    y += small;
                }
                if (mark != null) {
                    mark.paintIcon(this, g2, w - mark.getIconWidth() - 2, (h - mark.getIconHeight()) / 2);
                }
                StudioComponents.paintFocusRing(g2, this, Math.min(StudioTheme.CONTROL_ARC, h));
            } finally {
                g2.dispose();
            }
        }
    }

    /** Row of short dashes: strong, quiet or empty. */
    @SuppressWarnings("serial")
    static final class DashBar extends JComponent {
        private List<Color> colors = List.of();

        void setColors(List<Color> colors, String description) {
            this.colors = List.copyOf(colors);
            getAccessibleContext().setAccessibleName(description);
            revalidate();
            repaint();
        }

        List<Color> colors() {
            return colors;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(Math.max(0, colors.size() * 16 - 3), 6);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                for (int i = 0; i < colors.size(); i++) {
                    g2.setColor(colors.get(i));
                    g2.fillRoundRect(i * 16, 0, 13, 6, 6, 6);
                }
            } finally {
                g2.dispose();
            }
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
    }

    /** Steps of a sequence: done ones filled, the current one outlined. */
    @SuppressWarnings("serial")
    static final class StepChips extends JComponent implements FitsWidth {
        private static final int GAP_X = 6;
        private static final int HEIGHT = 34;
        private List<String> labels = List.of();
        private int current;
        private boolean finished;

        void setSteps(List<String> labels, int current, boolean finished) {
            this.labels = List.copyOf(labels);
            this.current = current;
            this.finished = finished;
            getAccessibleContext().setAccessibleName(String.join(", ", labels));
            getAccessibleContext().setAccessibleDescription(
                    finished ? "completo" : "passo " + (current + 1) + " de " + labels.size());
            revalidate();
            repaint();
        }

        List<String> labels() {
            return labels;
        }

        private int arrange(int width, Graphics2D g2) {
            Font font = StudioTheme.FONT_UI_BOLD.deriveFont(15f);
            FontMetrics fm = getFontMetrics(font);
            int x = 0;
            int y = 0;
            for (int i = 0; i < labels.size(); i++) {
                int w = Math.max(40, fm.stringWidth(labels.get(i)) + 24);
                if (x > 0 && x + w > width) {
                    x = 0;
                    y += HEIGHT + GAP_X;
                }
                if (g2 != null) {
                    boolean done = finished || i < current;
                    int arc = Math.min(StudioTheme.CONTROL_ARC, HEIGHT);
                    if (done) {
                        g2.setColor(StudioTheme.PRIMARY);
                        g2.fillRoundRect(x, y, w, HEIGHT, arc, arc);
                    } else {
                        g2.setColor(i == current ? StudioTheme.FG : StudioTheme.BORDER);
                        g2.setStroke(StudioTheme.STROKE_2);
                        g2.drawRoundRect(x + 1, y + 1, w - 2, HEIGHT - 2, arc, arc);
                    }
                    g2.setFont(font);
                    g2.setColor(done ? StudioTheme.PRIMARY_FG : StudioTheme.FG);
                    g2.drawString(labels.get(i), x + (w - fm.stringWidth(labels.get(i))) / 2,
                            y + (HEIGHT - fm.getAscent() - fm.getDescent()) / 2 + fm.getAscent());
                }
                x += w + GAP_X;
            }
            return y + HEIGHT;
        }

        @Override
        public int heightFor(int width) {
            return arrange(width, null);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                arrange(getWidth(), g2);
            } finally {
                g2.dispose();
            }
        }

        @Override
        public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new AccessibleJComponent() {
                    @Override
                    public AccessibleRole getAccessibleRole() {
                        return AccessibleRole.LIST;
                    }
                };
            }
            return accessibleContext;
        }
    }
}
