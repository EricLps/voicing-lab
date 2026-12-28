package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.lessons.Lesson;
import com.ericlopes.voicinglab.theory.lessons.LessonLevel;
import com.ericlopes.voicinglab.theory.lessons.LessonSession;
import com.ericlopes.voicinglab.theory.lessons.LessonTone;
import com.ericlopes.voicinglab.theory.lessons.NoteResult;
import com.ericlopes.voicinglab.theory.lessons.RenderedCard;
import com.ericlopes.voicinglab.theory.lessons.RenderedExample;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioIcons;
import com.ericlopes.voicinglab.ui.StudioTheme;
import com.ericlopes.voicinglab.ui.views.StudyLayout.ListRow;
import com.ericlopes.voicinglab.ui.views.StudyLayout.TextBlock;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import java.awt.Color;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntConsumer;

/**
 * Lições: the index of the 24 theory lessons and, inside a lesson, its cards with playable examples and the
 * challenge answered on the piano. The exam runs in {@link ExercisesPanel}.
 */
@SuppressWarnings("serial")
public final class TheoryPanel extends StudyLayout.Page implements ModeView {

    /** Below this column width the subtitles of the index move to the tooltips. */
    private static final int SUBTITLE_MIN_WIDTH = 240;
    private static final int COLUMN_GAP = 24;

    private final AppController controller;
    private final PianoDockPanel dock;
    private final LessonSession session;
    private final IntConsumer openExam;
    private final ExamplePlayer player;
    private final ChordGesture gesture = new ChordGesture();

    // Index
    private final StudyLayout.Stack index = new StudyLayout.Stack();
    private final JLabel summary = StudioComponents.plainLabel("", StudioTheme.FONT_UI, StudioTheme.MUTED);
    private final JButton freeButton = StudyLayout.link("");
    private final List<ListRow> lessonRows = new ArrayList<>();

    // Open lesson
    private final StudyLayout.Stack reader = new StudyLayout.Stack();
    private final JLabel lessonName = StudioComponents.plainLabel("", StudioTheme.FONT_UI_BOLD, StudioTheme.FG);
    private final StudyLayout.DashBar cardBar = new StudyLayout.DashBar();
    private final JLabel cardPosition = StudioComponents.plainLabel("", StudioTheme.FONT_UI, StudioTheme.MUTED);
    private final JButton keyButton;
    private final JButton examButton = StudyLayout.link("Já sei, ir para a prova");
    private final TextBlock title = TextBlock.headline(26, 2.6f, 40);
    private final TextBlock ask = new TextBlock(StudioTheme.FONT_TITLE, StudioTheme.FG, 1.35f);
    private final TextBlock text = new TextBlock(StudioTheme.FONT_UI.deriveFont(16f), StudioTheme.FG, 1.45f).maxChars(62);
    private final JLabel tipIcon = new JLabel(StudioIcons.bulb(StudioTheme.MUTED));
    private final TextBlock tip = new TextBlock(StudioTheme.FONT_UI, StudioTheme.MUTED, 1.4f).maxChars(66);
    private final StudyLayout.Stack tipRow = new TipRow();
    private final TextBlock message = new TextBlock(StudioTheme.FONT_UI_BOLD.deriveFont(16f), StudioTheme.FG, 1.4f).minLines(1);
    private final JButton advanceButton = StudyLayout.tall(StudioComponents.primaryButton("Continuar", null));
    private final JButton reviewButton = StudyLayout.tall(StudioComponents.studioButton("Rever o exemplo", null));
    private final JButton previousButton = StudyLayout.tall(StudioComponents.studioButton("Voltar", null));
    private final StudyLayout.Stack examples = new StudyLayout.Stack();
    private final List<StudioComponents.ExampleRow> exampleRows = new ArrayList<>();

    private RenderedCard shownCard;
    private int example;
    private int chord;
    private int tones = Integer.MAX_VALUE;

    /** @param openExam receives the index of the lesson whose exam the user asked for */
    public TheoryPanel(AppController controller, PianoDockPanel dock, IntConsumer openExam) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.dock = Objects.requireNonNull(dock, "dock");
        this.openExam = Objects.requireNonNull(openExam, "openExam");
        this.session = controller.getStudySessions().lessons();
        this.keyButton = StudioComponents.keyButton(controller);
        this.player = new ExamplePlayer(controller, (step, started) -> {
            chord = step;
            tones = started;
            showOnPiano();
        });
        buildIndex();
        buildReader();
        put(index, 0);
        put(reader, 0);
    }

    private void buildIndex() {
        StudyLayout.Row top = new StudyLayout.Row(14);
        top.put(summary);
        top.put(freeButton);
        freeButton.addActionListener(e -> {
            session.setFreeMode(!session.isFreeMode());
            refresh();
        });
        index.put(top, 0);

        List<LessonLevel> levels = session.catalog().levels();
        double[] weights = new double[levels.size()];
        Arrays.fill(weights, 1);
        StudyLayout.Columns columns = new StudyLayout.Columns(COLUMN_GAP, weights);
        for (LessonLevel level : levels) {
            StudyLayout.Stack column = new StudyLayout.Stack();
            column.put(StudioComponents.plainLabel(level.name(), StudioTheme.FONT_TITLE, StudioTheme.FG), 0);
            for (Lesson lesson : level.lessons()) {
                ListRow row = new ListRow(StudioTheme.FONT_UI_BOLD, () -> choose(lesson.index()));
                row.setTexts(String.valueOf(lesson.number()), lesson.title(), lesson.subtitle(), "");
                lessonRows.add(row);
                column.fill(row, lesson == level.lessons().get(0) ? 8 : 0);
            }
            columns.add(column);
        }
        index.put(columns, 6);
    }

    private void buildReader() {
        JButton back = StudioComponents.iconButton(StudioIcons.chevL(StudioTheme.FG), "Todas as lições");
        back.addActionListener(e -> {
            player.stop();
            session.close();
            refresh();
        });
        StudyLayout.Row top = new StudyLayout.Row(12);
        top.put(back);
        top.put(lessonName);
        top.put(cardBar);
        top.put(cardPosition);
        top.put(keyButton);
        top.end(examButton);
        examButton.addActionListener(e -> goToExam());
        reader.put(top, 0);

        StudyLayout.Stack left = new StudyLayout.Stack();
        left.put(title, 0);
        left.put(ask, 12);
        left.put(text, 12);
        tipRow.put(tipIcon, 0);
        tipRow.put(tip, 0);
        left.put(tipRow, 12);
        left.put(message, 12);
        StudyLayout.Row actions = new StudyLayout.Row(8);
        actions.put(advanceButton);
        actions.put(reviewButton);
        actions.put(previousButton);
        left.put(actions, 12);
        advanceButton.addActionListener(e -> advance());
        reviewButton.addActionListener(e -> {
            session.leaveChallenge();
            refresh();
        });
        previousButton.addActionListener(e -> {
            player.stop();
            session.previousCard();
            refresh();
        });

        examples.getAccessibleContext().setAccessibleName("Exemplos");
        StudyLayout.Columns columns = new StudyLayout.Columns(36, 1, 1.25);
        columns.add(left);
        columns.add(examples);
        reader.put(columns, 16);
    }

    /** Icon at the left of the tip text. */
    private final class TipRow extends StudyLayout.Stack {
        private static final int INDENT = 28;

        @Override
        int arrange(int width, boolean apply) {
            int h = tip.heightFor(width - INDENT);
            if (apply) {
                place(tipIcon, 0, 1, 18, 18);
                place(tip, INDENT, 0, width - INDENT, h);
            }
            return h;
        }
    }

    // --- Actions ---

    private void choose(int lesson) {
        if (!openLesson(lesson)) {
            controller.showToast(session.lockMessage(lesson));
        }
    }

    /** Opens a lesson where it was left. Returns false when it is still locked. */
    public boolean openLesson(int lesson) {
        player.stop();
        if (!session.resume(lesson)) {
            return false;
        }
        if (controller.getCurrentMode() == ModeId.THEORY) {
            refresh();
        }
        return true;
    }

    /** Goes back to the index. */
    public void showIndex() {
        player.stop();
        session.close();
    }

    private void advance() {
        player.stop();
        gesture.reset();
        if (session.advance() == LessonSession.Advance.START_EXAM) {
            goToExam();
        } else {
            refresh();
        }
    }

    private void goToExam() {
        player.stop();
        session.leaveChallenge();
        openExam.accept(session.lessonIndex());
    }

    private void playExample(int i) {
        session.leaveChallenge();
        example = i;
        refresh();
        player.play(session.card().examples().get(i));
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
        player.stop();
        gesture.reset();
    }

    /** True while an example is playing. */
    boolean isPlaying() {
        return player.isRunning();
    }

    @Override
    public void onMidiNoteOn(int midi, int velocity) {
        if (!session.isOpen() || !session.isChallengeActive()) {
            return;
        }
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
        if (repeat || !session.isOpen()) {
            return false;
        }
        switch (keyCode) {
            case KeyEvent.VK_SPACE -> playExample(example);
            case KeyEvent.VK_ENTER, KeyEvent.VK_RIGHT -> {
                if (advanceButton.isVisible()) {
                    advance();
                }
            }
            case KeyEvent.VK_LEFT -> previousButton.doClick(0);
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public void refresh() {
        int before = session.keyPc();
        session.setKey(controller.getKeyPc());
        if (before != session.keyPc()) {
            player.stop();
        }
        index.setVisible(!session.isOpen());
        reader.setVisible(session.isOpen());
        if (session.isOpen()) {
            refreshReader();
        } else {
            shownCard = null;
            refreshIndex();
        }
        revalidate();
        repaint();
        dock.setHandLabels(false);
        showOnPiano();
    }

    private void refreshIndex() {
        summary.setText(session.summary());
        freeButton.setText(session.isFreeMode() ? "Voltar a travar" : "Liberar todas");
        for (Lesson lesson : session.catalog().lessons()) {
            ListRow row = lessonRows.get(lesson.index());
            boolean open = session.isUnlocked(lesson.index());
            boolean done = session.isCompleted(lesson.index());
            row.setMark(done ? StudioIcons.check(StudioTheme.MUTED) : open ? null : StudioIcons.lock(StudioTheme.MUTED), !open);
            row.setToolTipText(open ? lesson.subtitle() : session.lockMessage(lesson.index()));
            row.getAccessibleContext().setAccessibleDescription(done ? "Concluída" : open ? "Aberta" : "Bloqueada");
        }
    }

    private void refreshReader() {
        Lesson lesson = session.lesson().orElseThrow();
        RenderedCard card = session.card();
        if (card != shownCard) {
            shownCard = card;
            example = 0;
            chord = 0;
            tones = Integer.MAX_VALUE;
            rebuildExamples(card);
        }
        lessonName.setText(lesson.number() + ". " + lesson.title());
        List<Color> bar = new ArrayList<>();
        for (int i = 0; i < session.cardCount(); i++) {
            bar.add(i <= session.cardIndex() ? StudioTheme.PRIMARY : StudioTheme.BORDER);
        }
        String position = (session.cardIndex() + 1) + " de " + session.cardCount();
        cardBar.setColors(bar, position);
        cardPosition.setText(position);
        keyButton.setVisible(!card.keyFixed());
        examButton.setVisible(session.canSkipToExam());

        boolean trying = session.isChallengeActive();
        title.setText(card.title());
        ask.setVisible(trying && !session.isChallengeSolved());
        ask.setText(card.hasChallenge() ? card.challenge().prompt() + "." : "");
        text.setText(card.text());
        tipRow.setVisible(card.tip() != null && !card.tip().isBlank());
        tip.setText(card.tip());
        message.setText(trying ? session.message() : "");
        String label = session.advanceLabel();
        advanceButton.setVisible(!label.isEmpty());
        advanceButton.setText(label);
        reviewButton.setVisible(trying && !session.isChallengeSolved());
        previousButton.setVisible(session.canGoBack());
        for (int i = 0; i < exampleRows.size(); i++) {
            exampleRows.get(i).setRowSelected(!trying && i == example);
        }
    }

    private void rebuildExamples(RenderedCard card) {
        examples.removeAll();
        exampleRows.clear();
        for (int i = 0; i < card.examples().size(); i++) {
            int position = i;
            RenderedExample e = card.examples().get(i);
            StudioComponents.ExampleRow row = StudioComponents.exampleRow(e.label(), e.caption(), () -> playExample(position));
            exampleRows.add(row);
            examples.fill(row, 6);
        }
    }

    private void showOnPiano() {
        if (!session.isOpen()) {
            dock.clearMarks();
        } else if (session.isChallengeActive()) {
            dock.showMarks(StudyMarks.pressed(session.pressed(), session::toneFor), Set.of());
        } else if (!session.card().examples().isEmpty()) {
            List<List<LessonTone>> chords = session.card().examples().get(example).chords();
            List<LessonTone> lit = chords.get(Math.min(chord, chords.size() - 1));
            dock.showMarks(StudyMarks.tones(lit.subList(0, Math.min(tones, lit.size()))), Set.of());
        }
    }

    @Override
    int arrange(int width, boolean apply) {
        boolean wide = (width - 3 * COLUMN_GAP) / 4 >= SUBTITLE_MIN_WIDTH;
        lessonRows.forEach(row -> row.setSubtitleShown(wide));
        return super.arrange(width, apply);
    }
}
