package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicingStyle;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioComponents.RoundedButton;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;

/**
 * Panel that chooses any chord: twelve roots, eighteen qualities and five openings. For a progression
 * it also shows the slots and moves or removes the chosen chord.
 */
@SuppressWarnings("serial")
final class ChordPicker extends StudyKit.Column {

    /** Receives every choice; the owner answers with {@link #show}. */
    interface Listener {
        void rootChosen(int pc);

        void qualityChosen(ChordQuality quality);

        void openingChosen(VoicingStyle style);

        void slotChosen(int index);

        void addRequested();

        void moveRequested(int delta);

        void removeRequested();

        void closed();
    }

    /**
     * What the picker shows.
     *
     * @param progression symbols of the progression, or {@code null} when a single chord is edited
     */
    record State(
            String symbol,
            int rootPc,
            ChordQuality quality,
            VoicingStyle opening,
            List<String> progression,
            int slot
    ) {
    }

    private static final int TITLE_HEIGHT = 64;

    private final JLabel title = new JLabel();
    private final ChordSlots slots;
    private final StudyKit.Chips openings;
    private final RoundedButton moveBack = StudyKit.outlineButton("Mover para trás", null);
    private final RoundedButton moveAhead = StudyKit.outlineButton("Mover para frente", null);
    private final RoundedButton remove = StudyKit.outlineButton("Remover", null);
    private final RoundedButton order = StudyKit.outlineButton("Ordenar por quintas", null);
    private final List<RoundedButton> roots = new ArrayList<>();
    private final List<RoundedButton> qualities = new ArrayList<>();
    private final List<ChordQuality> qualityOrder = new ArrayList<>();
    private boolean byFifths;
    private Runnable reorder = () -> {
    };

    ChordPicker(Listener listener) {
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, StudioTheme.BORDER),
                BorderFactory.createEmptyBorder(8, StudyKit.SIDE, 12, StudyKit.SIDE)));

        slots = new ChordSlots(listener::slotChosen, listener::addRequested);
        JButton done = StudyKit.sized(StudioComponents.primaryButton("Pronto", null), 48, 20);
        done.setToolTipText("Fechar (Esc)");
        done.addActionListener(e -> listener.closed());
        JPanel head = new JPanel(null) {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(600, TITLE_HEIGHT);
            }

            @Override
            public void doLayout() {
                int w = 100;
                done.setBounds(getWidth() - w, (getHeight() - 48) / 2, w, 48);
                title.setBounds(0, 0, getWidth() - w - 16, getHeight());
                slots.setBounds(0, 0, getWidth() - w - 16, getHeight());
            }
        };
        head.add(title);
        head.add(slots);
        head.add(done);

        List<String> labels = new ArrayList<>();
        for (VoicingStyle style : VoicingStyle.values()) {
            labels.add(style.label());
        }
        openings = new StudyKit.Chips(labels, 0, true, i -> listener.openingChosen(VoicingStyle.values()[i]));
        moveBack.addActionListener(e -> listener.moveRequested(-1));
        moveAhead.addActionListener(e -> listener.moveRequested(1));
        remove.addActionListener(e -> listener.removeRequested());
        order.addActionListener(e -> {
            byFifths = !byFifths;
            reorder.run();
        });
        for (RoundedButton b : List.of(moveBack, moveAhead, remove, order)) {
            b.setBorder(BorderFactory.createEmptyBorder(6, 11, 6, 11));
        }

        JPanel rootRow = new JPanel(new GridLayout(1, 12, 6, 0));
        rootRow.getAccessibleContext().setAccessibleName("Doze tons");
        for (int i = 0; i < 12; i++) {
            final int position = i;
            RoundedButton b = StudyKit.outlineButton("", null);
            b.setFont(StudioTheme.FONT_CHORD_MD);
            b.setBorder(BorderFactory.createEmptyBorder());
            b.setPreferredSize(new Dimension(50, 42));
            b.addActionListener(e -> listener.rootChosen(rootAt(position)));
            roots.add(b);
            rootRow.add(b);
        }

        JPanel tiers = new JPanel(new GridLayout(1, 3, 16, 0));
        for (CurriculumCatalog.TrailTier tier : CurriculumCatalog.trailTiers()) {
            JPanel grid = new JPanel(new GridLayout(0, 2, 4, 4));
            for (ChordQuality quality : tier.qualities()) {
                RoundedButton b = StudyKit.outlineButton("", null);
                b.setFont(StudioTheme.FONT_CHORD_SM);
                b.setHorizontalAlignment(JButton.LEFT);
                b.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 6));
                b.setPreferredSize(new Dimension(100, StudioTheme.CONTROL_HEIGHT));
                b.addActionListener(e -> listener.qualityChosen(quality));
                qualities.add(b);
                qualityOrder.add(quality);
                grid.add(b);
            }
            tiers.add(new StudyKit.Column()
                    .row(StudyKit.label(tier.name(), StudioTheme.FONT_UI_BOLD, StudioTheme.FG), 0)
                    .row(grid, 4));
        }

        row(head, 0);
        row(new StudyKit.Line(6).left(openings).right(moveBack, moveAhead, remove, order), 8);
        row(rootRow, 8);
        row(tiers, 8);
        onCard(this);
    }

    private static void onCard(Container root) {
        root.setBackground(StudioTheme.CARD);
        for (Component c : root.getComponents()) {
            if (c instanceof JPanel p) {
                onCard(p);
            }
        }
    }

    private int rootAt(int position) {
        return byFifths ? NoteName.COF_ORDER[position] : position;
    }

    /**
     * @param rootName  name of each of the twelve roots
     * @param qualityOn symbol of the chosen root with another quality
     */
    void show(State state, IntFunction<String> rootName, Function<ChordQuality, String> qualityOn) {
        reorder = () -> show(state, rootName, qualityOn);
        boolean single = state.progression() == null;
        title.setVisible(single);
        slots.setVisible(!single);
        title.setIcon(new StudyKit.RichText().add(state.symbol(), StudioTheme.FONT_DISPLAY.deriveFont(36f), StudioTheme.FG));
        title.getAccessibleContext().setAccessibleName(state.symbol());
        if (!single) {
            slots.show(state.progression(), state.slot());
            moveBack.setEnabled(state.slot() > 0);
            moveAhead.setEnabled(state.slot() < state.progression().size() - 1);
            remove.setEnabled(state.progression().size() > 1);
        }
        moveBack.setVisible(!single);
        moveAhead.setVisible(!single);
        remove.setVisible(!single);
        order.setText(byFifths ? "Ordenar por semitom" : "Ordenar por quintas");
        openings.setChosen(state.opening().ordinal());
        for (int i = 0; i < roots.size(); i++) {
            roots.get(i).setText(rootName.apply(rootAt(i)));
            StudyKit.setChosen(roots.get(i), rootAt(i) == state.rootPc(), false);
        }
        for (int i = 0; i < qualities.size(); i++) {
            qualities.get(i).setText(qualityOn.apply(qualityOrder.get(i)));
            StudyKit.setChosen(qualities.get(i), qualityOrder.get(i) == state.quality(), false);
        }
        revalidate();
        repaint();
    }
}
