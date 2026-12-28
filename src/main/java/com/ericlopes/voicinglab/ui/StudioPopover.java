package com.ericlopes.voicinglab.ui;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.LayoutFocusTraversalPolicy;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Lightweight rounded popover living in the layered pane of its window. It closes on Esc, on a
 * press outside, when the window is resized and when its anchor leaves the screen. Popovers can be
 * nested (a dropdown inside a settings panel), the focus stays inside while open and goes back to
 * the anchor afterwards. Content taller than the window scrolls.
 */
public final class StudioPopover {

    /** Which edge of the anchor the popover lines up with. */
    public enum Align {
        LEFT, RIGHT
    }

    private static final String STACK_KEY = "voicinglab.popovers";
    private static final int GAP = 6;
    private static final int MARGIN = 8;

    private final JRootPane root;
    private final JComponent anchor;
    private final StudioComponents.RoundedPanel panel;
    private final Runnable onClose;
    private final AWTEventListener outsideListener = this::onAwtEvent;
    private final ComponentAdapter resizeListener = new ComponentAdapter() {
        @Override
        public void componentResized(ComponentEvent e) {
            close();
        }
    };
    private final HierarchyListener anchorListener;
    private boolean open;

    private StudioPopover(JRootPane root, JComponent anchor, JComponent content, Runnable onClose) {
        this.root = root;
        this.anchor = anchor;
        this.onClose = onClose;
        this.anchorListener = e -> {
            if (!anchor.isShowing()) {
                close();
            }
        };

        panel = new StudioComponents.RoundedPanel(new BorderLayout(), StudioTheme.CARD_ARC);
        panel.setBorderColor(StudioTheme.BORDER_STRONG);
        panel.setFocusCycleRoot(true);
        panel.setFocusTraversalPolicy(new LayoutFocusTraversalPolicy());
        // Presses on empty areas must not reach whatever is painted underneath.
        panel.addMouseListener(new MouseAdapter() {
        });

        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getViewport().setBackground(StudioTheme.CARD);
        scroll.setBackground(StudioTheme.CARD);
        StudioComponents.onCard(scroll);
        int inset = Math.max(4, Math.min(10, StudioTheme.CARD_ARC / 4));
        panel.setBorder(BorderFactory.createEmptyBorder(inset, inset, inset, inset));
        panel.add(scroll, BorderLayout.CENTER);

        panel.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
        panel.getActionMap().put("close", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                close();
            }
        });
    }

    /** Opens {@code content} under {@code anchor}, or closes it when it is already open there. */
    public static StudioPopover toggle(JComponent anchor, JComponent content, Align align, Runnable onClose) {
        JRootPane root = SwingUtilities.getRootPane(anchor);
        if (root == null) {
            return null;
        }
        for (StudioPopover p : stack(root)) {
            if (p.anchor == anchor) {
                p.close();
                return null;
            }
        }
        return show(anchor, content, align, onClose);
    }

    public static StudioPopover show(JComponent anchor, JComponent content, Align align, Runnable onClose) {
        JRootPane root = SwingUtilities.getRootPane(anchor);
        if (root == null) {
            return null;
        }
        Deque<StudioPopover> stack = stack(root);
        while (!stack.isEmpty() && !SwingUtilities.isDescendingFrom(anchor, stack.peek().panel)) {
            stack.peek().close();
        }
        StudioPopover popover = new StudioPopover(root, anchor, content, onClose);
        popover.open(align);
        return popover;
    }

    /** Popover currently on top in this window, or {@code null}. */
    public static StudioPopover topOf(JRootPane root) {
        return root == null ? null : stack(root).peek();
    }

    /** Closes the top popover and reports whether there was one. */
    public static boolean closeTop(JRootPane root) {
        StudioPopover top = topOf(root);
        if (top == null) {
            return false;
        }
        top.close();
        return true;
    }

    public static void closeAll(JRootPane root) {
        while (closeTop(root)) {
            // Keep closing until the stack is empty.
        }
    }

    public boolean isOpen() {
        return open;
    }

    public JComponent anchor() {
        return anchor;
    }

    boolean contains(Component c) {
        return c != null && SwingUtilities.isDescendingFrom(c, panel);
    }

    private void open(Align align) {
        JLayeredPane layer = root.getLayeredPane();
        Point at = SwingUtilities.convertPoint(anchor, 0, 0, layer);
        Dimension pref = panel.getPreferredSize();

        int below = layer.getHeight() - (at.y + anchor.getHeight() + GAP) - MARGIN;
        int above = at.y - GAP - MARGIN;
        boolean down = pref.height <= below || below >= above;
        int height = Math.min(pref.height, Math.max(80, down ? below : above));
        int width = pref.width;
        if (height < pref.height) {
            width += Math.max(12, UIManager.getInt("ScrollBar.width") + 2);
        }
        width = Math.min(width, layer.getWidth() - 2 * MARGIN);

        int x = align == Align.RIGHT ? at.x + anchor.getWidth() - width : at.x;
        x = Math.max(MARGIN, Math.min(x, layer.getWidth() - width - MARGIN));
        int y = down ? at.y + anchor.getHeight() + GAP : at.y - GAP - height;

        panel.setBounds(x, y, width, height);
        layer.add(panel, JLayeredPane.MODAL_LAYER);
        layer.moveToFront(panel);
        panel.validate();
        panel.repaint();
        stack(root).push(this);
        open = true;

        Toolkit.getDefaultToolkit().addAWTEventListener(outsideListener, AWTEvent.MOUSE_EVENT_MASK);
        layer.addComponentListener(resizeListener);
        anchor.addHierarchyListener(anchorListener);

        Component first = panel.getFocusTraversalPolicy().getDefaultComponent(panel);
        if (first != null) {
            first.requestFocusInWindow();
        }
    }

    public void close() {
        if (!open) {
            return;
        }
        open = false;
        Deque<StudioPopover> stack = stack(root);
        while (!stack.isEmpty() && stack.peek() != this) {
            stack.peek().close();
        }
        stack.remove(this);
        Toolkit.getDefaultToolkit().removeAWTEventListener(outsideListener);
        JLayeredPane layer = root.getLayeredPane();
        layer.removeComponentListener(resizeListener);
        anchor.removeHierarchyListener(anchorListener);
        boolean hadFocus = contains(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner());
        Rectangle area = panel.getBounds();
        layer.remove(panel);
        layer.repaint(area);
        if (hadFocus && anchor.isShowing()) {
            anchor.requestFocusInWindow();
        }
        if (onClose != null) {
            onClose.run();
        }
    }

    private void onAwtEvent(AWTEvent event) {
        if (!(event instanceof MouseEvent me) || me.getID() != MouseEvent.MOUSE_PRESSED) {
            return;
        }
        Component source = me.getComponent();
        // A press inside a nested popover belongs to this one as well; its own listener handles the rest.
        for (StudioPopover p : stack(root)) {
            if (p.contains(source) || p == this && SwingUtilities.isDescendingFrom(source, anchor)) {
                return;
            }
            if (p == this) {
                break;
            }
        }
        close();
    }

    @SuppressWarnings("unchecked")
    private static Deque<StudioPopover> stack(JRootPane root) {
        Object existing = root.getClientProperty(STACK_KEY);
        if (existing instanceof Deque<?>) {
            return (Deque<StudioPopover>) existing;
        }
        Deque<StudioPopover> created = new ArrayDeque<>();
        root.putClientProperty(STACK_KEY, created);
        return created;
    }
}
