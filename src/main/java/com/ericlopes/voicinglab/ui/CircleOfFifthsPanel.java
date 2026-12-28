package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.NoteName;

import javax.accessibility.AccessibleContext;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.util.List;
import java.util.Objects;

/**
 * Key picker laid out as the circle of fifths. A click picks the key and closes the popover; with
 * the keyboard, the arrows walk through the fifths and Enter closes it.
 */
@SuppressWarnings("serial")
final class CircleOfFifthsPanel extends JPanel {

    CircleOfFifthsPanel(AppController controller) {
        super(new BorderLayout(0, 8));
        Objects.requireNonNull(controller, "controller");
        setBackground(StudioTheme.CARD);
        setBorder(BorderFactory.createEmptyBorder(4, 4, 6, 4));
        WheelCanvas wheel = new WheelCanvas(controller);
        add(wheel, BorderLayout.CENTER);
        add(StudioComponents.segmentedGroup(
                List.of("Bemóis", "Sustenidos"),
                controller.getAccidentalMode() == AccidentalMode.SHARP ? 1 : 0,
                idx -> {
                    controller.setAccidentalMode(idx == 1 ? AccidentalMode.SHARP : AccidentalMode.FLAT);
                    wheel.repaint();
                }
        ), BorderLayout.SOUTH);
    }

    private static final class WheelCanvas extends JComponent {
        private static final int SIZE = 248;
        private static final double OUTER_R = 114.0;
        private static final double INNER_R = 46.0;
        private static final double LABEL_R = 81.0;

        private final AppController controller;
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

        private WheelCanvas(AppController controller) {
            this.controller = controller;
            setPreferredSize(new Dimension(SIZE, SIZE));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFocusable(true);
            nameForKey();
            bind(KeyEvent.VK_RIGHT, () -> step(1));
            bind(KeyEvent.VK_DOWN, () -> step(1));
            bind(KeyEvent.VK_LEFT, () -> step(-1));
            bind(KeyEvent.VK_UP, () -> step(-1));
            bind(KeyEvent.VK_ENTER, () -> StudioPopover.closeTop(SwingUtilities.getRootPane(this)));
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    repaint();
                }
            });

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
                public void mouseReleased(MouseEvent e) {
                    int idx = hitTestWedge(e.getPoint());
                    if (idx >= 0) {
                        controller.setKeyPc(NoteName.COF_ORDER[idx], false);
                        StudioPopover.closeTop(SwingUtilities.getRootPane(WheelCanvas.this));
                    }
                }
            };
            addMouseListener(adapter);
            addMouseMotionListener(adapter);
        }

        private void bind(int keyCode, Runnable action) {
            String name = "key" + keyCode;
            getInputMap().put(KeyStroke.getKeyStroke(keyCode, 0), name);
            getActionMap().put(name, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    action.run();
                }
            });
        }

        private void step(int direction) {
            for (int i = 0; i < 12; i++) {
                if (NoteName.COF_ORDER[i] == controller.getKeyPc()) {
                    controller.setKeyPc(NoteName.COF_ORDER[Math.floorMod(i + direction, 12)], false);
                    break;
                }
            }
            nameForKey();
            repaint();
        }

        private void nameForKey() {
            getAccessibleContext().setAccessibleName("Ciclo de quintas, tom de "
                    + NoteName.format(controller.getKeyPc(), controller.getAccidentalMode()));
        }

        @Override
        public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new AccessibleJComponent() {
                };
            }
            return accessibleContext;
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
                        fill = StudioTheme.CARD;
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

                if (isFocusOwner() && StudioComponents.isKeyboardNavigation()) {
                    g2.setColor(StudioTheme.FG);
                    g2.setStroke(StudioTheme.STROKE_2);
                    g2.draw(new Ellipse2D.Double(centerX - OUTER_R - 4, centerY - OUTER_R - 4, OUTER_R * 2 + 8, OUTER_R * 2 + 8));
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
