package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.VoicingStyle;
import com.ericlopes.voicinglab.theory.lessons.ChordKey;
import com.ericlopes.voicinglab.theory.lessons.ChordMastery;
import com.ericlopes.voicinglab.theory.lessons.MasteryProgress;
import com.ericlopes.voicinglab.theory.lessons.NoteResult;
import com.ericlopes.voicinglab.theory.lessons.TrailQuality;
import com.ericlopes.voicinglab.theory.lessons.TrailSession;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioComponents.RequirementRow;
import com.ericlopes.voicinglab.ui.StudioTheme;
import com.ericlopes.voicinglab.ui.views.StudyLayout.TextBlock;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Trilhas: map of the 18 chord types in the 12 keys, and the chord being practised with the three things needed to
 * master it.
 */
@SuppressWarnings("serial")
public final class TrailsPanel extends StudyLayout.Page implements ModeView {

    private final AppController controller;
    private final PianoDockPanel dock;
    private final ChordMastery mastery;
    private final TrailSession session;
    private final ChordGesture gesture = new ChordGesture();

    private final TrailMap map = new TrailMap();
    private final JLabel summary = StudioComponents.plainLabel("", StudioTheme.FONT_UI, StudioTheme.MUTED);
    private final StudyLayout.ChordLabel symbol = new StudyLayout.ChordLabel(38, 4.4f, 58);
    private final StudyLayout.StepChips chips = new StudyLayout.StepChips();
    private final TextBlock message = new TextBlock(StudioTheme.FONT_UI, StudioTheme.FG, 1.35f).minLines(2);
    private final JButton listenButton = StudyLayout.tall(StudioComponents.primaryButton("Ouvir", null));
    private final JButton notesButton = StudyLayout.tall(StudioComponents.studioButton("Ver as notas", null));
    private final JButton nextButton = StudyLayout.tall(StudioComponents.studioButton("Próximo", null));
    private final JLabel progress = StudioComponents.plainLabel("", StudioTheme.FONT_UI, StudioTheme.MUTED);
    private final RequirementRow memoryRow;
    private final RequirementRow progressionRow;
    private final RequirementRow exercisesRow;

    /** @param practiseInExercises receives the chord to look for in the exercises */
    public TrailsPanel(AppController controller, PianoDockPanel dock, Consumer<ChordKey> practiseInExercises) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.dock = Objects.requireNonNull(dock, "dock");
        Objects.requireNonNull(practiseInExercises, "practiseInExercises");
        this.mastery = controller.getChordMastery();
        this.session = controller.getStudySessions().trails();

        memoryRow = StudioComponents.requirementRow("De memória", 0, MasteryProgress.MEMORY_GOAL,
                "Monte sem ver as notas. Só conta de novo depois de tocar outro acorde.", () -> setProgressionMode(false));
        progressionRow = StudioComponents.requirementRow("Numa progressão", 0, MasteryProgress.PROGRESSION_GOAL,
                "Toque três acordes em sequência. Os vizinhos aparecem, este não.", () -> setProgressionMode(true));
        exercisesRow = StudioComponents.requirementRow("Nos exercícios", 0, MasteryProgress.EXERCISES_GOAL,
                "Acerte quando ele for sorteado, sem dica.", () -> practiseInExercises.accept(session.selected()));

        listenButton.addActionListener(e -> listen());
        notesButton.addActionListener(e -> {
            session.toggleNotes();
            refresh();
        });
        nextButton.addActionListener(e -> next());

        for (JButton b : List.of(listenButton, notesButton, nextButton)) {
            // Three in a row even in the narrowest window.
            b.setBorder(BorderFactory.createEmptyBorder(12, 13, 12, 13));
        }
        StudyLayout.Stack side = new StudyLayout.Stack();
        side.put(summary, 0);
        side.put(symbol, 8);
        side.put(chips, 10);
        side.put(message, 8);
        StudyLayout.Row actions = new StudyLayout.Row(8);
        actions.put(listenButton);
        actions.put(notesButton);
        actions.put(nextButton);
        side.put(actions, 6);
        StudyLayout.Row heading = new StudyLayout.Row(8);
        heading.put(StudioComponents.plainLabel("Para dominar", StudioTheme.FONT_UI_BOLD, StudioTheme.FG));
        heading.end(progress);
        side.put(heading, 14);
        side.fill(memoryRow, 6);
        side.fill(progressionRow, 6);
        side.fill(exercisesRow, 6);

        StudyLayout.Columns columns = new StudyLayout.Columns(40, 1.9, 1);
        columns.add(map);
        columns.add(side);
        put(columns, 0);
    }

    // --- Actions ---

    /** Selects a square of the map; the caller shows this screen afterwards. */
    public void select(ChordKey key) {
        gesture.reset();
        session.select(key);
    }

    private void setProgressionMode(boolean progression) {
        gesture.reset();
        session.setProgressionMode(progression);
        refresh();
    }

    private void next() {
        gesture.reset();
        session.next();
        refresh();
    }

    private void listen() {
        controller.playChord(voicing(session.currentChord()));
    }

    private void step(int roots, int types) {
        ChordKey key = session.selected();
        TrailQuality[] all = TrailQuality.values();
        select(new ChordKey(Math.floorMod(key.rootPc() + roots, 12),
                all[Math.floorMod(key.quality().ordinal() + types, all.length)]));
        refresh();
    }

    private VoicedChord voicing(ChordKey key) {
        return VoicingEngine.applyVoicing(key.rootPc(), key.quality().chordQuality(), VoicingStyle.ABERTO,
                controller.getAccidentalMode(), controller.getNotationStyle(), "", null);
    }

    /** Symbol in the notation chosen by the user; the session always speaks the Brazilian one. */
    private String symbolOf(ChordKey key) {
        return key.quality().chordQuality().formatSymbol(key.rootPc(), controller.getAccidentalMode(), controller.getNotationStyle());
    }

    // --- ModeView ---

    @Override
    public JComponent getHeaderSubComponent() {
        return null;
    }

    @Override
    public boolean showsKeyInPageBar() {
        return false;
    }

    @Override
    public void onModeShown() {
        refresh();
    }

    @Override
    public void onModeHidden() {
        gesture.reset();
    }

    @Override
    public void onMidiNoteOn(int midi, int velocity) {
        if (gesture.press(midi, session.pressed(), m -> session.toneFor(m).isEmpty())) {
            session.clearPressed();
        }
        if (session.playNote(midi) != NoteResult.IGNORED) {
            refresh();
        }
    }

    @Override
    public void onMidiNoteOff(int midi) {
        gesture.release(midi);
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        switch (keyCode) {
            case KeyEvent.VK_LEFT -> step(0, -1);
            case KeyEvent.VK_RIGHT -> step(0, 1);
            case KeyEvent.VK_UP -> step(-1, 0);
            case KeyEvent.VK_DOWN -> step(1, 0);
            case KeyEvent.VK_SPACE -> {
                if (!repeat) {
                    listen();
                }
            }
            case KeyEvent.VK_ENTER -> {
                if (!repeat) {
                    next();
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public void refresh() {
        summary.setText(mastery.masteredCount() + " de " + 12 * TrailQuality.values().length + " dominados");
        symbol.setSymbol(symbolOf(session.currentChord()));
        chips.setVisible(session.isProgressionMode());
        chips.setSteps(session.chords().stream().map(this::symbolOf).toList(), session.stepIndex(), session.isDone());
        message.setText(session.message().replace(session.currentChord().symbol(), symbolOf(session.currentChord())));
        notesButton.setText(session.isNotesShown() ? "Esconder notas" : "Ver as notas");
        nextButton.setText(session.nextLabel());

        MasteryProgress value = session.progress();
        progress.setText(session.progressText());
        memoryRow.setProgress(value.memory(), MasteryProgress.MEMORY_GOAL);
        progressionRow.setProgress(value.progression(), MasteryProgress.PROGRESSION_GOAL);
        exercisesRow.setProgress(value.exercises(), MasteryProgress.EXERCISES_GOAL);
        memoryRow.setRowSelected(!session.isProgressionMode());
        progressionRow.setRowSelected(session.isProgressionMode());
        map.describe();
        revalidate();
        repaint();

        Map<Integer, Mark> marks = new LinkedHashMap<>();
        if (session.areNotesVisible() && !session.isDone()) {
            voicing(session.currentChord()).tones().forEach(t -> marks.put(t.midi(), Mark.of(t)));
        }
        StudyMarks.pressedByHand(session.pressed(), session::toneFor, controller.getAccidentalMode())
                .forEach(m -> marks.putIfAbsent(m.midi(), m));
        dock.showMarks(marks.values(), Set.of());
    }

    // --- Map ---

    /** One square per chord, filled as it is learnt. The arrow keys move the selection. */
    private final class TrailMap extends JComponent implements StudyLayout.FitsWidth {
        private static final int LABEL_WIDTH = 34;
        private static final int GAP = 3;
        private final TrailQuality[] types = TrailQuality.values();

        private TrailMap() {
            setFocusable(true);
            setToolTipText("");
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    ChordKey key = keyAt(e.getX(), e.getY());
                    if (key != null) {
                        requestFocusInWindow();
                        select(key);
                        TrailsPanel.this.refresh();
                    }
                }

                @Override
                public void mouseMoved(MouseEvent e) {
                    setCursor(Cursor.getPredefinedCursor(
                            keyAt(e.getX(), e.getY()) == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        private Font labels() {
            return StudioTheme.FONT_UI_SM.deriveFont(12f);
        }

        private String typeLabel(TrailQuality type) {
            String suffix = type.chordQuality().suffix(controller.getNotationStyle());
            if (type.bassRequired() && !suffix.endsWith("/3")) {
                return suffix + "/3";
            }
            return suffix.isEmpty() ? type.label() : suffix;
        }

        private int headHeight() {
            FontMetrics fm = getFontMetrics(labels());
            int longest = 0;
            for (TrailQuality type : types) {
                longest = Math.max(longest, fm.stringWidth(typeLabel(type)));
            }
            return longest + 10;
        }

        private int rowHeight() {
            return (int) StudyLayout.scaled(this, 22, 2.05f, 27);
        }

        private double columnWidth() {
            return (getWidth() - LABEL_WIDTH) / (double) types.length;
        }

        @Override
        public int heightFor(int width) {
            return headHeight() + 12 * rowHeight();
        }

        private ChordKey keyAt(int x, int y) {
            int row = Math.floorDiv(y - headHeight(), rowHeight());
            int column = (int) Math.floor((x - LABEL_WIDTH) / columnWidth());
            return row < 0 || row > 11 || column < 0 || column >= types.length ? null : new ChordKey(row, types[column]);
        }

        private String describe(ChordKey key) {
            int points = mastery.progress(key).points();
            return symbolOf(key) + (mastery.isMastered(key) ? ", dominado"
                    : points > 0 ? ", " + points + " de " + MasteryProgress.TOTAL + " etapas" : ", a treinar");
        }

        private void describe() {
            getAccessibleContext().setAccessibleName("Mapa de acordes");
            getAccessibleContext().setAccessibleDescription(describe(session.selected()));
        }

        @Override
        public String getToolTipText(MouseEvent e) {
            ChordKey key = keyAt(e.getX(), e.getY());
            return key == null ? null : describe(key);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(480, heightFor(480));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int head = headHeight();
                int rowHeight = rowHeight();
                double columnWidth = columnWidth();
                ChordKey selected = session.selected();
                FontMetrics fm = g2.getFontMetrics(labels());

                AffineTransform upright = g2.getTransform();
                for (int c = 0; c < types.length; c++) {
                    boolean here = types[c] == selected.quality();
                    g2.setColor(here ? StudioTheme.FG : StudioTheme.MUTED);
                    g2.setFont(here ? labels().deriveFont(Font.BOLD) : labels());
                    double center = LABEL_WIDTH + (c + 0.5) * columnWidth;
                    g2.rotate(-Math.PI / 2, center, head - 6.0);
                    g2.drawString(typeLabel(types[c]), (float) center, head - 6f + (fm.getAscent() - fm.getDescent()) / 2f);
                    g2.setTransform(upright);
                }

                g2.setFont(StudioTheme.FONT_UI_BOLD);
                FontMetrics bold = g2.getFontMetrics();
                for (int r = 0; r < 12; r++) {
                    int y = head + r * rowHeight;
                    g2.setColor(r == selected.rootPc() ? StudioTheme.FG : StudioTheme.MUTED);
                    g2.drawString(NoteName.format(r, controller.getAccidentalMode()), 0,
                            y + (rowHeight - bold.getAscent() - bold.getDescent()) / 2 + bold.getAscent());
                    for (int c = 0; c < types.length; c++) {
                        int x = (int) Math.round(LABEL_WIDTH + c * columnWidth);
                        int right = (int) Math.round(LABEL_WIDTH + (c + 1) * columnWidth);
                        paintSquare(g2, new ChordKey(r, types[c]), x, y, right - x, rowHeight);
                    }
                }
            } finally {
                g2.dispose();
            }
        }

        private void paintSquare(Graphics2D g2, ChordKey key, int cellX, int cellY, int cellW, int cellH) {
            boolean selected = key.equals(session.selected());
            int arc = Math.min(8, StudioTheme.CONTROL_ARC);
            if (selected) {
                g2.setColor(StudioTheme.FG);
                g2.setStroke(StudioTheme.STROKE_2);
                g2.drawRoundRect(cellX + 1, cellY + 1, cellW - 2, cellH - 2, arc + 2, arc + 2);
            }
            int inset = selected ? 4 : GAP - 1;
            int x = cellX + inset;
            int y = cellY + inset;
            int w = cellW - 2 * inset;
            int h = cellH - 2 * inset;
            MasteryProgress value = mastery.progress(key);
            g2.setColor(value.mastered() ? StudioTheme.FG : StudioTheme.CARD);
            g2.fillRoundRect(x, y, w, h, arc, arc);
            if (value.points() > 0 && !value.mastered()) {
                Graphics2D part = (Graphics2D) g2.create();
                part.clipRect(x, y, Math.max(3, w * value.points() / MasteryProgress.TOTAL), h);
                part.setColor(StudioTheme.blend(StudioTheme.CARD, StudioTheme.FG, 0.36f));
                part.fillRoundRect(x, y, w, h, arc, arc);
                part.dispose();
            }
            if (!value.mastered()) {
                g2.setColor(StudioTheme.BORDER);
                g2.setStroke(StudioTheme.STROKE_1);
                g2.drawRoundRect(x, y, w - 1, h - 1, arc, arc);
            }
        }

        @Override
        public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new AccessibleJComponent() {
                    @Override
                    public AccessibleRole getAccessibleRole() {
                        return AccessibleRole.TABLE;
                    }
                };
            }
            return accessibleContext;
        }
    }
}
