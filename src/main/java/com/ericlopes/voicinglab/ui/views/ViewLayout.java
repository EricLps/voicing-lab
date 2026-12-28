package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Two small containers whose height follows their width, so that a view wraps instead of being cut
 * when the window gets narrow.
 */
final class ViewLayout {

    private static final String GAP_BEFORE = "voicinglab.gapBefore";
    private static final String PUSHED = "voicinglab.pushed";

    private ViewLayout() {
    }

    /** Something that can tell how tall it is for a given width. */
    interface HeightForWidth {
        int heightFor(int width);
    }

    /** Rebuilds the content of a row and leaves the keyboard focus on the same position. */
    static void rebuild(Container row, Runnable fill) {
        Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        int focused = -1;
        for (int i = 0; i < row.getComponentCount(); i++) {
            if (row.getComponent(i) == owner) {
                focused = i;
            }
        }
        row.removeAll();
        fill.run();
        row.revalidate();
        row.repaint();
        if (focused >= 0 && row.getComponentCount() > 0) {
            row.getComponent(Math.min(focused, row.getComponentCount() - 1)).requestFocusInWindow();
        }
    }

    static int heightOf(Component c, int width) {
        return c instanceof HeightForWidth h ? h.heightFor(width) : c.getPreferredSize().height;
    }

    @SuppressWarnings({"serial", "this-escape"})
    private abstract static class Fluid extends JPanel implements HeightForWidth {
        private int lastWidth = -1;

        private Fluid(Color background) {
            super(null);
            setBackground(background);
            addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    if (getWidth() != lastWidth) {
                        lastWidth = getWidth();
                        revalidate();
                    }
                }
            });
        }

        /** Width to measure with: our own, or the one of the closest container that already has one. */
        private int knownWidth() {
            for (Container c = this; c != null; c = c.getParent()) {
                if (c.getWidth() > 0) {
                    return c.getWidth();
                }
            }
            return 1240;
        }

        @Override
        public final Dimension getPreferredSize() {
            return isPreferredSizeSet() ? super.getPreferredSize() : new Dimension(naturalWidth(), heightFor(knownWidth()));
        }

        abstract int naturalWidth();
    }

    /** One line of children that share the width to the last pixel, unlike a grid layout. */
    @SuppressWarnings("serial")
    static final class EqualRow extends JPanel {
        private final int gap;
        private final int height;

        EqualRow(int gap, int height) {
            super(null);
            this.gap = gap;
            this.height = height;
            setBackground(StudioTheme.BG);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(getComponentCount() * 40, height);
        }

        @Override
        public void doLayout() {
            int n = getComponentCount();
            for (int i = 0; i < n; i++) {
                int from = i * (getWidth() + gap) / n;
                int to = (i + 1) * (getWidth() + gap) / n - gap;
                getComponent(i).setBounds(from, 0, to - from, getHeight());
            }
        }
    }

    /** Children one below the other, each as wide as the column. */
    @SuppressWarnings("serial")
    static final class Column extends Fluid {
        Column(Color background) {
            super(background);
        }

        Column add(JComponent child, int gapBefore) {
            child.putClientProperty(GAP_BEFORE, gapBefore);
            add(child);
            return this;
        }

        @Override
        int naturalWidth() {
            int w = 0;
            for (Component c : getComponents()) {
                w = Math.max(w, c.getPreferredSize().width);
            }
            Insets in = getInsets();
            return w + in.left + in.right;
        }

        @Override
        public int heightFor(int width) {
            return place(width, false);
        }

        @Override
        public void doLayout() {
            place(getWidth(), true);
        }

        private int place(int width, boolean apply) {
            Insets in = getInsets();
            int inner = Math.max(0, width - in.left - in.right);
            int y = in.top;
            boolean first = true;
            for (Component c : getComponents()) {
                if (!c.isVisible()) {
                    continue;
                }
                if (!first && c instanceof JComponent jc && jc.getClientProperty(GAP_BEFORE) instanceof Integer gap) {
                    y += gap;
                }
                first = false;
                int h = heightOf(c, inner);
                if (apply) {
                    c.setBounds(in.left, y, inner, h);
                }
                y += h;
            }
            return y + in.bottom;
        }
    }

    /** Children side by side at their natural size. They move to another line when they do not fit. */
    @SuppressWarnings("serial")
    static final class WrapRow extends Fluid {
        private final int gap;
        private final int lineGap;
        private final boolean bottomAligned;

        WrapRow(int gap, int lineGap) {
            this(StudioTheme.BG, gap, lineGap, false);
        }

        WrapRow(Color background, int gap, int lineGap, boolean bottomAligned) {
            super(background);
            this.gap = gap;
            this.lineGap = lineGap;
            this.bottomAligned = bottomAligned;
        }

        /** Adds a child that goes, with everything after it, to the right end of its line. */
        WrapRow push(JComponent child) {
            child.putClientProperty(PUSHED, Boolean.TRUE);
            add(child);
            return this;
        }

        @Override
        int naturalWidth() {
            int w = -gap;
            for (Component c : getComponents()) {
                if (c.isVisible()) {
                    w += c.getPreferredSize().width + gap;
                }
            }
            return Math.max(0, w);
        }

        @Override
        public int heightFor(int width) {
            return place(width, false);
        }

        @Override
        public void doLayout() {
            place(getWidth(), true);
        }

        private int place(int width, boolean apply) {
            int y = 0;
            List<Component> line = new ArrayList<>();
            int used = 0;
            for (Component c : getComponents()) {
                if (!c.isVisible()) {
                    continue;
                }
                int w = Math.min(width, c.getPreferredSize().width);
                if (!line.isEmpty() && used + gap + w > width) {
                    y += placeLine(line, y, width, used, apply) + lineGap;
                    line.clear();
                    used = 0;
                }
                used += (line.isEmpty() ? 0 : gap) + w;
                line.add(c);
            }
            return line.isEmpty() ? Math.max(0, y - lineGap) : y + placeLine(line, y, width, used, apply);
        }

        private int placeLine(List<Component> line, int y, int width, int used, boolean apply) {
            int height = 0;
            for (Component c : line) {
                height = Math.max(height, c.getPreferredSize().height);
            }
            if (apply) {
                int x = 0;
                boolean pushed = false;
                for (Component c : line) {
                    Dimension d = c.getPreferredSize();
                    if (!pushed && c instanceof JComponent jc && Boolean.TRUE.equals(jc.getClientProperty(PUSHED))) {
                        x += width - used;
                        pushed = true;
                    }
                    int w = Math.min(width, d.width);
                    int top = bottomAligned ? height - d.height : (height - d.height) / 2;
                    c.setBounds(x, y + top, w, d.height);
                    x += w + gap;
                }
            }
            return height;
        }
    }
}
