package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.lessons.DegreeSpeller;
import com.ericlopes.voicinglab.theory.lessons.Exercise;
import com.ericlopes.voicinglab.theory.lessons.ExerciseKind;
import com.ericlopes.voicinglab.theory.lessons.ExercisePicker;
import com.ericlopes.voicinglab.theory.lessons.ExerciseSession;
import com.ericlopes.voicinglab.theory.lessons.LessonTone;
import com.ericlopes.voicinglab.theory.lessons.NoteResult;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioComponents.Dropdown;
import com.ericlopes.voicinglab.ui.StudioIcons;
import com.ericlopes.voicinglab.ui.StudioTheme;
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
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;

/**
 * Exercícios: endless questions answered on the piano, with filters and a counter, and the exam of a lesson when it
 * is started from {@link TheoryPanel}.
 */
@SuppressWarnings("serial")
public final class ExercisesPanel extends StudyLayout.Page implements ModeView {

    /** Passed to the lesson callback to open the index instead of a lesson. */
    public static final int LESSON_INDEX = -1;

    private final AppController controller;
    private final PianoDockPanel dock;
    private final ExerciseSession session;
    private final IntConsumer openLesson;
    private final ChordGesture gesture = new ChordGesture();

    private final JButton leaveButton = StudioComponents.iconButton(StudioIcons.chevL(StudioTheme.FG), "Sair da prova");
    private final JLabel examTitle = StudioComponents.plainLabel("", StudioTheme.FONT_UI_BOLD, StudioTheme.FG);
    private final Dropdown<ExerciseKind> kindFilter;
    private final Dropdown<Integer> tonicFilter;
    private final Dropdown<Integer> detailFilter;
    private final StudyLayout.DashBar history = new StudyLayout.DashBar();
    private final JLabel counter = StudioComponents.plainLabel("", StudioTheme.FONT_UI_BOLD, StudioTheme.FG);
    private final JButton resetButton = StudioComponents.iconButton(StudioIcons.reset(StudioTheme.MUTED), "Zerar a contagem");

    private final TextBlock prompt = TextBlock.headline(32, 5, 64);
    private final TextBlock subtitle = new TextBlock(StudioTheme.FONT_UI.deriveFont(16f), StudioTheme.MUTED, 1.4f);
    private final StudyLayout.StepChips steps = new StudyLayout.StepChips();
    private final TextBlock message = new TextBlock(StudioTheme.FONT_UI_BOLD.deriveFont(16f), StudioTheme.FG, 1.4f)
            .minLines(1).maxChars(80);
    private final JButton nextButton = StudyLayout.tall(StudioComponents.primaryButton("Próxima", null));
    private final JButton hintButton = StudyLayout.tall(StudioComponents.studioButton("Dica", StudioIcons.bulb(StudioTheme.FG)));
    private final JButton answerButton = StudyLayout.square(
            StudioComponents.iconButton(StudioIcons.eye(StudioTheme.FG), "Mostrar a resposta"));
    private final JButton skipButton = StudyLayout.square(
            StudioComponents.iconButton(StudioIcons.skip(StudioTheme.FG), "Pular, sem contar como erro"));
    private final JButton releaseButton = StudyLayout.square(
            StudioComponents.iconButton(StudioIcons.close(StudioTheme.FG), "Soltar as notas"));

    /** @param openLesson receives the lesson to open after an exam, or {@link #LESSON_INDEX} */
    public ExercisesPanel(AppController controller, PianoDockPanel dock, IntConsumer openLesson) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.dock = Objects.requireNonNull(dock, "dock");
        this.openLesson = Objects.requireNonNull(openLesson, "openLesson");
        this.session = controller.getStudySessions().exercises();

        kindFilter = StudioComponents.dropdown(List.of(ExerciseKind.values()), 0, ExerciseKind::label, k -> {
            session.setKind(k);
            refresh();
        }).setDetail(ExerciseKind::description);
        kindFilter.getAccessibleContext().setAccessibleName("Tipo de exercício");
        tonicFilter = StudioComponents.dropdown(IntStream.range(-1, 12).boxed().toList(), 0,
                t -> t == ExercisePicker.ANY_TONIC ? "Sortear sempre" : DegreeSpeller.keyName(t), t -> {
                    session.setFixedTonic(t);
                    refresh();
                }).setMaxVisibleRows(13);
        tonicFilter.getAccessibleContext().setAccessibleName("Tônica");
        detailFilter = StudioComponents.dropdown(List.of(0), 0, this::detailLabel, d -> {
            session.setDetail(d);
            refresh();
        });
        detailFilter.getAccessibleContext().setAccessibleName("Detalhe do exercício");

        build();
    }

    private String detailLabel(int detail) {
        List<String> details = controller.getStudySessions().exercises().kind().details();
        return detail < details.size() ? details.get(detail) : "";
    }

    private void build() {
        StudyLayout.Row top = new StudyLayout.Row(8);
        top.put(leaveButton);
        top.put(examTitle);
        top.put(kindFilter);
        top.put(tonicFilter);
        top.put(detailFilter);
        top.end(history);
        top.end(counter);
        top.end(resetButton);
        ((StudioComponents.RoundedButton) resetButton).setOutlineColor(null);
        put(top, 0);
        put(prompt, 22);
        put(subtitle, 6);
        put(steps, 12);
        put(message, 12);
        StudyLayout.Row actions = new StudyLayout.Row(8);
        actions.put(nextButton);
        actions.put(hintButton);
        actions.put(answerButton);
        actions.put(skipButton);
        actions.put(releaseButton);
        put(actions, 12);

        leaveButton.addActionListener(e -> {
            int lesson = session.examLesson().orElseThrow().index();
            session.exitExam();
            openLesson.accept(lesson);
        });
        resetButton.addActionListener(e -> {
            session.resetCounters();
            refresh();
        });
        nextButton.addActionListener(e -> next());
        hintButton.addActionListener(e -> {
            session.showHint();
            refresh();
        });
        answerButton.addActionListener(e -> showAnswer());
        skipButton.addActionListener(e -> next());
        releaseButton.addActionListener(e -> {
            session.clearPressed();
            refresh();
        });
    }

    // --- Actions ---

    /** Starts the exam of a lesson; the caller shows this screen afterwards. */
    public boolean startExam(int lesson) {
        gesture.reset();
        return session.startExam(lesson);
    }

    /** Sets the filters for a shortcut coming from another screen. */
    public void practise(ExerciseKind kind, int tonicPc) {
        gesture.reset();
        session.configure(kind, 0, tonicPc);
    }

    private void next() {
        gesture.reset();
        if (session.isExamPassed()) {
            OptionalInt following = session.lessonAfterExam();
            session.exitExam();
            openLesson.accept(following.orElse(LESSON_INDEX));
            return;
        }
        session.next();
        refresh();
    }

    private void showAnswer() {
        List<LessonTone> tones = session.showAnswer();
        controller.playChordMidis(tones.stream().mapToInt(LessonTone::midi).toArray(), 2.0, true);
        refresh();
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
        NoteResult result = session.playNote(midi);
        if (result == NoteResult.IGNORED) {
            return;
        }
        if (session.isExamPassed()) {
            controller.playSuccessChime();
        }
        refresh();
    }

    @Override
    public void onMidiNoteOff(int midi) {
        gesture.release(midi);
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        switch (keyCode) {
            case KeyEvent.VK_ENTER, KeyEvent.VK_RIGHT -> {
                if (!repeat && (session.isDone() || keyCode == KeyEvent.VK_RIGHT)) {
                    next();
                }
            }
            // The key of the app plays no part here: the tonic has its own filter.
            case KeyEvent.VK_UP, KeyEvent.VK_DOWN -> { }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public void refresh() {
        boolean exam = session.isExam();
        leaveButton.setVisible(exam);
        examTitle.setVisible(exam);
        examTitle.setText(session.examTitle());
        kindFilter.setVisible(!exam);
        tonicFilter.setVisible(!exam);
        detailFilter.setVisible(!exam && session.kind().hasDetails());
        kindFilter.setSelectedIndex(session.kind().ordinal());
        tonicFilter.setSelectedIndex(session.fixedTonic() + 1);
        tonicFilter.setText(session.tonicLabel());
        detailFilter.setItems(IntStream.range(0, Math.max(1, session.kind().details().size())).boxed().toList(),
                session.detail());
        counter.setText(session.counterText());
        history.setColors(historyColors(), session.counterText());
        resetButton.setVisible(!exam && session.total() > 0);

        Exercise exercise = session.exercise();
        prompt.setText(exercise.prompt());
        subtitle.setText(exercise.subtitle());
        steps.setVisible(exercise.sequence());
        steps.setSteps(exercise.steps().stream().map(s -> s.roman().isEmpty() ? s.name() : s.roman()).toList(),
                session.stepIndex(), session.isDone());
        message.setText(session.message());

        boolean done = session.isDone();
        nextButton.setVisible(done);
        nextButton.setText(session.nextLabel());
        hintButton.setVisible(!done);
        answerButton.setVisible(!done);
        skipButton.setVisible(!done);
        releaseButton.setVisible(!done);
        releaseButton.setEnabled(!session.pressed().isEmpty());
        revalidate();
        repaint();

        dock.setHandLabels(false);
        Set<Integer> start = session.markedRoot().isPresent() ? Set.of(session.markedRoot().getAsInt()) : Set.of();
        dock.showMarks(session.isAnswerShown() ? StudyMarks.tones(session.currentStep().tones())
                : StudyMarks.pressed(session.pressed(), session::toneFor), start);
    }

    /** Exam: one dash per answer needed. Practice: the last ten, quieter when help was used. */
    private List<Color> historyColors() {
        List<Color> colors = new ArrayList<>();
        if (session.isExam()) {
            int goal = session.examLesson().orElseThrow().exam().goal();
            for (int i = 0; i < goal; i++) {
                colors.add(i < session.examScore() ? StudioTheme.PRIMARY : StudioTheme.BORDER);
            }
            return colors;
        }
        Color[] all = new Color[ExerciseSession.HISTORY_SIZE];
        Arrays.fill(all, StudioTheme.BORDER);
        for (int i = 0; i < session.history().size(); i++) {
            all[i] = session.history().get(i) == ExerciseSession.Attempt.UNAIDED ? StudioTheme.PRIMARY : StudioTheme.MUTED;
        }
        return List.of(all);
    }
}
