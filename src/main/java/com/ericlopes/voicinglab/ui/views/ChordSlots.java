package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioComponents.RoundedButton;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.function.IntConsumer;

/** Progression of up to eight chords in eight places that never move, whatever the number of chords. */
@SuppressWarnings("serial")
final class ChordSlots extends JPanel {

    static final int COUNT = AppState.MAX_CUSTOM_METRO_CHORDS;

    private final Slot[] slots = new Slot[COUNT];

    ChordSlots(IntConsumer onChord, Runnable onAdd) {
        super(new GridLayout(1, COUNT, 5, 0));
        setBackground(StudioTheme.BG);
        getAccessibleContext().setAccessibleName("Progressão, até " + COUNT + " acordes");
        for (int i = 0; i < COUNT; i++) {
            final int index = i;
            slots[i] = new Slot();
            slots[i].addActionListener(e -> {
                if (slots[index].symbol != null) {
                    onChord.accept(index);
                } else {
                    onAdd.run();
                }
            });
            add(slots[i]);
        }
    }

    void show(List<String> symbols, int chosen) {
        for (int i = 0; i < COUNT; i++) {
            slots[i].show(i, i < symbols.size() ? symbols.get(i) : null, i == symbols.size(), i == chosen);
        }
    }

    private static final class Slot extends RoundedButton {
        private static final BasicStroke DASHED = new BasicStroke(
                1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[]{4f, 4f}, 0f);
        private String symbol;
        private boolean addsChord;
        private boolean chosen;

        private Slot() {
            putClientProperty("JComponent.minimumWidth", 0);
            setFilled(false);
            setPreferredSize(new Dimension(56, 72));
        }

        private void show(int index, String symbol, boolean addsChord, boolean chosen) {
            this.symbol = symbol;
            this.addsChord = addsChord;
            this.chosen = chosen;
            boolean active = symbol != null || addsChord;
            setEnabled(active);
            setFocusable(active);
            setCursor(Cursor.getPredefinedCursor(active ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            String name = symbol != null ? "Acorde " + (index + 1) + ", " + symbol
                    : addsChord ? "Adicionar acorde" : "Lugar vazio";
            setToolTipText(active ? name : null);
            getAccessibleContext().setAccessibleName(name);
            getAccessibleContext().setAccessibleDescription(chosen ? "selecionado" : null);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int w = getWidth();
                int h = getHeight();
                int arc = StudioTheme.CONTROL_ARC;
                RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, arc, arc);
                boolean hover = isEnabled() && getModel().isRollover();
                if (chosen || hover) {
                    g2.setColor(chosen ? StudioTheme.PRIMARY : StudioTheme.ACCENT);
                    g2.fill(shape);
                }
                g2.setColor(chosen ? StudioTheme.PRIMARY : addsChord ? StudioTheme.MUTED : StudioTheme.BORDER);
                g2.setStroke(symbol == null ? DASHED : StudioTheme.STROKE_1);
                g2.draw(shape);
                Color ink = chosen ? StudioTheme.PRIMARY_FG : StudioTheme.FG;
                g2.setColor(ink);
                if (symbol != null) {
                    NoteName.ChordSymbolParts parts = NoteName.formatChordParts(symbol);
                    String rest = parts.quality() + (parts.bass().isEmpty() ? "" : "/" + parts.bass());
                    g2.setFont(StudioTheme.FONT_CHORD_MD);
                    StudyKit.centred(g2, parts.root(), w / 2, h / 2 + (rest.isEmpty() ? 7 : -1));
                    Font small = StudioTheme.FONT_UI_SM;
                    float size = 13f;
                    while (size > 11f && g2.getFontMetrics(small.deriveFont(size)).stringWidth(rest) > w - 6) {
                        size -= 0.5f;
                    }
                    g2.setFont(small.deriveFont(size));
                    StudyKit.centred(g2, StudyKit.fit(rest, g2.getFontMetrics(), w - 4), w / 2, h / 2 + 17);
                } else if (addsChord) {
                    g2.setFont(StudioTheme.FONT_UI.deriveFont(22f));
                    StudyKit.centred(g2, "+", w / 2, h / 2 + 7);
                }
                StudioComponents.paintFocusRing(g2, this, arc);
            } finally {
                g2.dispose();
            }
        }
    }
}
