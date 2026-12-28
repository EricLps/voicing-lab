package com.ericlopes.voicinglab.theory.lessons;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.LongSupplier;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;

/**
 * State of the exercises screen, free practice and lesson exams alike. Holds the current question, the pressed
 * notes, the help used and the counters, and produces every sentence shown. Knows nothing about Swing.
 */
public final class ExerciseSession {

    /** How a finished question was answered. */
    public enum Attempt { UNAIDED, AIDED }

    public static final int HISTORY_SIZE = 10;

    private final LessonCatalog catalog;
    private final TheoryProgress progress;
    private final ChordMastery mastery;
    private final ExercisePicker picker;
    private final EchoGuard echo;
    private final PressedNotes pressed = new PressedNotes();
    private final List<Attempt> history = new ArrayList<>();
    private final RandomGenerator random;

    private ExerciseKind kind = ExerciseKind.MIXED;
    private int detail;
    private int fixedTonic = ExercisePicker.ANY_TONIC;

    private Exercise exercise;
    private int stepIndex;
    private boolean done;
    private boolean aided;
    private boolean hintShown;
    private boolean answerShown;
    private int total;
    private int unaided;

    private Lesson examLesson;
    private int examScore;
    private boolean examPassed;

    public ExerciseSession(LessonCatalog catalog, TheoryProgress progress, ChordMastery mastery) {
        this(catalog, progress, mastery, RandomGenerator.getDefault(), EchoGuard::systemMillis);
    }

    /** Constructor with injectable randomness and monotonic clock in milliseconds. */
    public ExerciseSession(LessonCatalog catalog, TheoryProgress progress, ChordMastery mastery,
                           RandomGenerator random, LongSupplier clockMs) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.progress = Objects.requireNonNull(progress, "progress");
        this.mastery = Objects.requireNonNull(mastery, "mastery");
        this.random = Objects.requireNonNull(random, "random");
        this.picker = new ExercisePicker(random);
        this.echo = new EchoGuard(Objects.requireNonNull(clockMs, "clockMs"));
        draw();
    }

    // --- Filters. Changing one draws a new question and leaves a running exam. ---

    /** Sets the three filters at once, for shortcuts from other screens, and clears the counters. */
    public void configure(ExerciseKind newKind, int newDetail, int newTonicPc) {
        Objects.requireNonNull(newKind, "kind");
        if (!newKind.acceptsDetail(newDetail)) {
            throw new IllegalArgumentException("Invalid detail " + newDetail + " for " + newKind);
        }
        requireTonic(newTonicPc);
        kind = newKind;
        detail = newDetail;
        fixedTonic = newTonicPc;
        examLesson = null;
        examPassed = false;
        resetCounters();
        draw();
    }

    public void setKind(ExerciseKind newKind) {
        kind = Objects.requireNonNull(newKind, "kind");
        detail = 0;
        leaveExamAndDraw();
    }

    public void setDetail(int newDetail) {
        if (!kind.acceptsDetail(newDetail)) {
            throw new IllegalArgumentException("Invalid detail " + newDetail + " for " + kind);
        }
        detail = newDetail;
        leaveExamAndDraw();
    }

    /** Fixes the tonic, 0 to 11, or draws one per question with {@link ExercisePicker#ANY_TONIC}. */
    public void setFixedTonic(int tonicPc) {
        requireTonic(tonicPc);
        fixedTonic = tonicPc;
        leaveExamAndDraw();
    }

    private static void requireTonic(int tonicPc) {
        if (tonicPc < ExercisePicker.ANY_TONIC || tonicPc > 11) {
            throw new IllegalArgumentException("Invalid tonic: " + tonicPc);
        }
    }

    public ExerciseKind kind() {
        return kind;
    }

    public int detail() {
        return detail;
    }

    public int fixedTonic() {
        return fixedTonic;
    }

    // --- Current question ---

    public Exercise exercise() {
        return exercise;
    }

    public int stepIndex() {
        return stepIndex;
    }

    public ExerciseStep currentStep() {
        return exercise.steps().get(stepIndex);
    }

    /** True for steps already answered, to fill the row of a sequence. */
    public boolean isStepDone(int index) {
        return done || index < stepIndex;
    }

    public boolean isDone() {
        return done;
    }

    public boolean isAided() {
        return aided;
    }

    public boolean isHintShown() {
        return hintShown;
    }

    public boolean isAnswerShown() {
        return answerShown;
    }

    /** Pressed MIDI notes in the order they were played. */
    public List<Integer> pressed() {
        return pressed.view();
    }

    /** Tone of the current step that {@code midi} plays, in any octave; empty when it does not belong. */
    public Optional<LessonTone> toneFor(int midi) {
        return currentStep().toneFor(midi);
    }

    /** Key to outline on the piano as the starting point, if any. */
    public OptionalInt markedRoot() {
        ExerciseStep step = currentStep();
        return step.rootMarked() || hintShown
                ? OptionalInt.of(DegreeSpeller.rootMidi(step.rootPc()))
                : OptionalInt.empty();
    }

    /** Label such as {@code Tônica Eb, sorteada}. */
    public String tonicLabel() {
        boolean drawn = examLesson != null || fixedTonic == ExercisePicker.ANY_TONIC;
        return "Tônica " + DegreeSpeller.keyName(exercise.tonicPc()) + (drawn ? ", sorteada" : ", fixa");
    }

    // --- Playing ---

    /**
     * Handles a key press from MIDI, computer keyboard or mouse. In chords, pressing a held key again releases
     * it; in single-note questions the new key replaces the previous one. Key releases are not needed.
     */
    public NoteResult playNote(int midi) {
        PressedNotes.requireMidi(midi);
        if (done || echo.isEcho(midi, toneFor(midi).isPresent())) {
            return NoteResult.IGNORED;
        }
        answerShown = false;
        if (exercise.singleNote()) {
            pressed.replace(midi);
        } else {
            pressed.toggle(midi);
        }
        if (!currentStep().isSolvedBy(pressed.view())) {
            return NoteResult.PENDING;
        }
        if (stepIndex < exercise.steps().size() - 1) {
            if (!exercise.singleNote()) {
                echo.arm(pressed.view());
                pressed.clear();
            }
            stepIndex++;
            hintShown = false;
            return NoteResult.STEP_COMPLETED;
        }
        finish();
        return NoteResult.COMPLETED;
    }

    private void finish() {
        done = true;
        total++;
        history.add(aided ? Attempt.AIDED : Attempt.UNAIDED);
        if (history.size() > HISTORY_SIZE) {
            history.remove(0);
        }
        if (aided) {
            return;
        }
        unaided++;
        if (!exercise.onlyQuestion()) {
            mastery.recordExercise(exercise.steps().stream().map(ExerciseStep::credit)
                    .filter(Objects::nonNull).toList());
        }
        if (examLesson != null && ++examScore >= examLesson.exam().goal()) {
            examPassed = true;
            progress.completeLesson(examLesson);
        }
    }

    /** Releases every pressed note. */
    public void clearPressed() {
        if (!done) {
            pressed.clear();
        }
    }

    /** Shows the degrees to play. The answer no longer counts as unaided. */
    public void showHint() {
        if (!done) {
            hintShown = true;
            aided = true;
        }
    }

    /** Shows the answer and returns its tones, so the caller can play them. The user still has to play it. */
    public List<LessonTone> showAnswer() {
        if (!done) {
            answerShown = true;
            aided = true;
            pressed.clear();
        }
        return currentStep().tones();
    }

    /** Draws another question. Before an answer this skips the current one, which is not counted. */
    public void next() {
        if (!examPassed) {
            draw();
        }
    }

    /** Same as {@link #next()}, named after the button that skips an unanswered question. */
    public void skip() {
        next();
    }

    private void leaveExamAndDraw() {
        if (examLesson != null) {
            exitExam();
        } else {
            draw();
        }
    }

    private void draw() {
        if (examLesson != null) {
            List<ExamSpec.Topic> topics = examLesson.exam().topics();
            ExamSpec.Topic topic = topics.get(random.nextInt(topics.size()));
            exercise = picker.next(topic.kind(), topic.detail(), ExercisePicker.ANY_TONIC);
        } else {
            exercise = picker.next(kind, detail, fixedTonic);
        }
        stepIndex = 0;
        done = false;
        aided = false;
        hintShown = false;
        answerShown = false;
        pressed.clear();
        echo.disarm();
    }

    // --- Counters ---

    public int total() {
        return total;
    }

    public int unaidedTotal() {
        return unaided;
    }

    /** Last results, oldest first, at most {@value #HISTORY_SIZE}. */
    public List<Attempt> history() {
        return List.copyOf(history);
    }

    public void resetCounters() {
        total = 0;
        unaided = 0;
        history.clear();
    }

    /** Counter text: {@code 3 de 8} in an exam, {@code 5 certas de 7} or {@code Sem limite} in free practice. */
    public String counterText() {
        if (examLesson != null) {
            return examScore + " de " + examLesson.exam().goal();
        }
        return total == 0 ? "Sem limite" : unaided + (unaided == 1 ? " certa de " : " certas de ") + total;
    }

    // --- Exam ---

    /** Starts the exam of a lesson. Returns false, changing nothing, when the lesson is locked. */
    public boolean startExam(int lessonIndex) {
        if (!progress.isUnlocked(catalog, lessonIndex)) {
            return false;
        }
        examLesson = catalog.lesson(lessonIndex);
        examScore = 0;
        examPassed = false;
        resetCounters();
        draw();
        return true;
    }

    /** Leaves the exam, passed or not, and returns to free practice with the filters chosen before it. */
    public void exitExam() {
        if (examLesson != null) {
            examLesson = null;
            examPassed = false;
            resetCounters();
            draw();
        }
    }

    public boolean isExam() {
        return examLesson != null;
    }

    /** Lesson being examined, if any. */
    public Optional<Lesson> examLesson() {
        return Optional.ofNullable(examLesson);
    }

    public int examScore() {
        return examScore;
    }

    /** True once the goal was reached; the only step left is {@link #exitExam()}. */
    public boolean isExamPassed() {
        return examPassed;
    }

    /** Index of the lesson after the examined one; empty outside exams and at the last lesson. */
    public OptionalInt lessonAfterExam() {
        return examLesson != null && examLesson.index() < catalog.size() - 1
                ? OptionalInt.of(examLesson.index() + 1)
                : OptionalInt.empty();
    }

    /** Heading of the exam, or empty in free practice. */
    public String examTitle() {
        return examLesson == null ? "" : "Prova da lição " + examLesson.number() + ": " + examLesson.title();
    }

    /** Label of the button shown after an answer. */
    public String nextLabel() {
        if (!examPassed) {
            return "Próxima";
        }
        return lessonAfterExam().isPresent() ? "Próxima lição" : "Ver as lições";
    }

    // --- Feedback ---

    /** Sentence for the current state; empty when there is nothing to say yet. */
    public String message() {
        ExerciseStep step = currentStep();
        if (examPassed) {
            return lessonAfterExam().isPresent()
                    ? "Prova concluída. A próxima lição está liberada."
                    : "Prova concluída. Você terminou todas as lições.";
        }
        if (done) {
            return (examLesson != null && aided ? "Certo, mas com ajuda não conta para a prova. " : "Certo! ")
                    + answerText(step);
        }
        if (answerShown) {
            return (exercise.singleNote() ? "É a nota " : "") + answerText(step) + ". Agora toque você.";
        }
        if (hintShown) {
            return hintText(step);
        }
        if (pressed.isEmpty()) {
            return exercise.onlyQuestion()
                    ? "Com esses filtros só existe esta pergunta. Sorteie a tônica ou mude o detalhe para variar."
                    : "";
        }
        return pressedText(step);
    }

    private String answerText(ExerciseStep step) {
        List<LessonTone> tones = step.tones();
        return exercise.singleNote()
                ? tones.get(0).name()
                : step.name() + ": " + tones.stream().map(LessonTone::name).collect(Collectors.joining(" "));
    }

    private String hintText(ExerciseStep step) {
        if (!exercise.singleNote()) {
            return "Tônica " + step.rootName() + ". Graus: " + step.degrees().replace(" ", ", ") + ".";
        }
        int distance = step.tones().get(0).midi() - DegreeSpeller.rootMidi(step.rootPc());
        if (distance == 0) {
            return "É a tecla marcada no teclado.";
        }
        return "Conte " + distance + (distance == 1 ? " semitom" : " semitons")
                + " a partir de " + step.rootName() + ".";
    }

    private String pressedText(ExerciseStep step) {
        List<Integer> notes = pressed.view();
        int wrong = (int) notes.stream().filter(m -> step.toneFor(m).isEmpty()).count();
        if (wrong > 0) {
            return PressedNotes.wrongNotes(wrong);
        }
        if (step.exactOctave()) {
            return "Nota certa, oitava errada. A " + step.degrees() + " fica "
                    + (DegreeSpeller.isCompound(step.degrees()) ? "depois" : "antes") + " da oitava.";
        }
        return step.coversAll(notes) ? "Notas certas. Falta acertar a mais grave." : "Boa, continue.";
    }
}
