package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.ShellHarness;
import com.ericlopes.voicinglab.persistence.StateRepository;
import com.ericlopes.voicinglab.theory.Area;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.lessons.ChordKey;
import com.ericlopes.voicinglab.theory.lessons.ExerciseKind;
import com.ericlopes.voicinglab.theory.lessons.ExerciseSession;
import com.ericlopes.voicinglab.theory.lessons.LessonSession;
import com.ericlopes.voicinglab.theory.lessons.LessonTone;
import com.ericlopes.voicinglab.theory.lessons.MasteryProgress;
import com.ericlopes.voicinglab.theory.lessons.TrailQuality;
import com.ericlopes.voicinglab.theory.lessons.TrailSession;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.PianoDockPanel.MarkState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Hoje, Lições, Exercícios and Trilhas used the way a person does: MIDI, computer keys and clicks. */
class StudyViewsTest {

    /** Longer than the window in which late notes of the previous chord are ignored. */
    private static final int AFTER_ECHO_MS = 650;

    @TempDir
    Path tempDir;

    private final ShellHarness.SilentAudio audio = new ShellHarness.SilentAudio();
    private AppController controller;
    private MainFrame frame;

    @BeforeEach
    void start() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");
        open();
    }

    @AfterEach
    void stop() throws Exception {
        if (frame != null) {
            close();
        }
        StudioTheme.setFontChoice(FontChoice.INSTRUMENT);
        StudioTheme.setButtonShape(ButtonShape.SUAVE);
        StudioTheme.apply(ThemePreset.DEFAULT);
    }

    private void open() throws Exception {
        controller = new AppController(new StateRepository(tempDir.resolve("state.json")), audio);
        onEdt(() -> {
            controller.restoreAppearance();
            frame = ShellHarness.build(controller);
            frame.setSize(1280, 800);
            frame.setVisible(true);
            frame.validate();
        });
    }

    private void close() throws Exception {
        onEdt(() -> frame.detachForRebuild());
        controller.close();
        frame = null;
    }

    private void reopen() throws Exception {
        close();
        open();
    }

    // --- Lessons and exams ---

    @Test
    void aLessonIsStudiedExaminedAndOpensTheNextOne() throws Exception {
        LessonSession lessons = controller.getStudySessions().lessons();
        ExerciseSession exercises = controller.getStudySessions().exercises();
        onEdt(() -> {
            click("Teoria");
            assertEquals(ModeId.THEORY, controller.getCurrentMode());
            click("2. Tom e semitom");
            assertFalse(lessons.isOpen(), "the second lesson starts locked");
            click("1. Notas e teclado");
            assertTrue(lessons.isOpen());

            int challenges = 0;
            while (controller.getCurrentMode() == ModeId.THEORY) {
                if (!lessons.isChallengeSolved()) {
                    click("Sua vez");
                    assertTrue(marks().isEmpty(), "the answer is not given away");
                    assertNull(find("Continuar"), "the challenge has to be solved");
                    int wrong = 41;
                    while (lessons.toneFor(wrong).isPresent()) {
                        wrong++;
                    }
                    midi(wrong);
                    assertEquals(List.of(MarkState.WRONG), marks().stream().map(Mark::state).toList());
                    midi(wrong);
                    lessons.card().challenge().tones().forEach(t -> midi(t.midi()));
                    assertTrue(lessons.isChallengeSolved());
                    challenges++;
                }
                click(lessons.advanceLabel());
            }
            assertTrue(challenges > 0);

            assertEquals(ModeId.EXERCISES, controller.getCurrentMode());
            assertTrue(exercises.isExam());
            assertNull(find("Tipo de exercício"), "an exam has no filters");
            click("Dica");
            answer();
            assertEquals(0, exercises.examScore(), "help does not count");
            click("Próxima");
            passExam();
            assertTrue(lessons.isCompleted(0));
            click("Próxima lição");
            assertEquals(ModeId.THEORY, controller.getCurrentMode());
            assertEquals(1, lessons.lessonIndex());
            assertFalse(exercises.isExam());
        });

        reopen();
        onEdt(() -> {
            LessonSession reloaded = controller.getStudySessions().lessons();
            assertTrue(reloaded.isCompleted(0));
            assertTrue(reloaded.isUnlocked(1));
            assertFalse(reloaded.isUnlocked(2));
            assertEquals("Lição 2: Tom e semitom, 4 min", accessibleName(homeRow(0)));
            homeRow(0).doClick();
            assertEquals(1, reloaded.lessonIndex());
        });
    }

    @Test
    void aLessonResumesAfterTheLastSolvedChallenge() throws Exception {
        onEdt(() -> {
            LessonSession lessons = controller.getStudySessions().lessons();
            click("Teoria");
            click("1. Notas e teclado");
            while (lessons.isChallengeSolved()) {
                click(lessons.advanceLabel());
            }
            click("Sua vez");
            lessons.card().challenge().tones().forEach(t -> midi(t.midi()));
        });
        int solved = controller.getStudySessions().lessons().cardIndex();
        reopen();
        onEdt(() -> {
            click("Teoria");
            click("1. Notas e teclado");
            assertEquals(solved + 1, controller.getStudySessions().lessons().cardIndex());
        });
    }

    @Test
    void anUnfinishedExamSurvivesAnAppearanceChange() throws Exception {
        onEdt(() -> {
            click("Teoria");
            click("1. Notas e teclado");
            click("Já sei, ir para a prova");
            answer();
            click("Próxima");
            frame.detachForRebuild();
            controller.setThemePreset(ThemePreset.NOITE);
            frame = ShellHarness.build(controller);
            frame.setVisible(true);
            frame.validate();
            assertEquals(ModeId.EXERCISES, controller.getCurrentMode());
            assertEquals(1, controller.getStudySessions().exercises().examScore());
            click("Sair da prova");
            assertEquals(ModeId.THEORY, controller.getCurrentMode());
        });
    }

    @Test
    void unlockingEverythingOpensAnyLesson() throws Exception {
        onEdt(() -> {
            click("Teoria");
            click("Liberar todas");
            click("24. Rearmonizar");
            assertEquals(23, controller.getStudySessions().lessons().lessonIndex());
            click("Todas as lições");
            click("Voltar a travar");
            click("24. Rearmonizar");
            assertFalse(controller.getStudySessions().lessons().isOpen());
        });
    }

    @Test
    void examplesLightThePianoStepByStepAndStopWhenTheScreenIsHidden() throws Exception {
        onEdt(() -> {
            click("Teoria");
            click("Liberar todas");
            click("3. Escala maior");
            audio.notes.clear();
            key(KeyEvent.VK_SPACE);
            assertEquals(1, marks().size(), "a scale lights one key at a time");
        });
        waitFor(() -> marks().size() >= 3);
        onEdt(() -> click("Voicings"));
        int played = audio.notes.size();
        assertTrue(played >= 3 && played < 7, "played " + played);
        Thread.sleep(700);
        onEdt(() -> assertEquals(played, audio.notes.size(), "nothing plays after leaving"));
    }

    // --- Exercises ---

    @Test
    void exercisesNeverEndAndAcceptKeysMouseAndMidi() throws Exception {
        ExerciseSession session = controller.getStudySessions().exercises();
        onEdt(() -> {
            frame.selectMode(ModeId.EXERCISES);
            session.configure(ExerciseKind.NOTES, 0, -1);
            frame.getView(ModeId.EXERCISES).refresh();
            for (int i = 0; i < 25; i++) {
                int target = session.currentStep().tones().get(0).midi();
                if (i % 3 == 0) {
                    midi(target);
                } else if (i % 3 == 1) {
                    int inLetters = 48 + target % 12;
                    AppController.QWERTY_KEY_TO_MIDI.forEach((code, note) -> {
                        if (note == inLetters) {
                            key(code);
                        }
                    });
                } else {
                    clickPiano(target);
                }
                assertTrue(session.isDone(), "question " + i + " answered");
                key(KeyEvent.VK_ENTER);
                assertFalse(session.isDone());
            }
            assertEquals(25, session.total());
            assertEquals(ExerciseSession.HISTORY_SIZE, session.history().size());
            click("Zerar a contagem");
            assertEquals("Sem limite", session.counterText());
        });
    }

    @Test
    void playingALiftedChordAgainStartsOver() throws Exception {
        onEdt(() -> {
            ExerciseSession session = controller.getStudySessions().exercises();
            frame.selectMode(ModeId.EXERCISES);
            session.configure(ExerciseKind.TRIADS, 1, 0);
            frame.getView(ModeId.EXERCISES).refresh();
            chord(48, 52, 57);
            assertFalse(session.isDone());
            chord(48, 52, 55);
            assertTrue(session.isDone(), "the second try does not switch C and E off");
        });
    }

    @Test
    void theAnswerCanBeSeenAndNotesReleased() throws Exception {
        onEdt(() -> {
            ExerciseSession session = controller.getStudySessions().exercises();
            frame.selectMode(ModeId.EXERCISES);
            session.configure(ExerciseKind.TRIADS, 1, 5);
            frame.getView(ModeId.EXERCISES).refresh();
            midi(50);
            assertEquals(1, marks().size());
            click("Soltar as notas");
            assertTrue(marks().isEmpty());
            click("Mostrar a resposta");
            assertEquals(List.of("1", "3", "5"), marks().stream().map(Mark::degree).toList());
            answer();
            assertEquals("0 certas de 1", session.counterText());
            click("Próxima");
            click("Pular, sem contar como erro");
            assertEquals(1, session.total());
        });
    }

    // --- Trails ---

    @Test
    void aTrailChordNeedsMemoryProgressionAndExercises() throws Exception {
        ChordKey key = new ChordKey(0, TrailQuality.MAJ7);
        onEdt(() -> {
            frame.selectMode(ModeId.WORKOUT);
            TrailSession trail = controller.getStudySessions().trails();
            for (int i = 0; i < MasteryProgress.MEMORY_GOAL; i++) {
                select(trail, key);
                playAll(key);
                assertTrue(trail.isDone());
                select(trail, new ChordKey(3 + i, TrailQuality.MIN));
                playAll(trail.selected());
            }
            assertEquals(new MasteryProgress(3, 0, 0), progress(key));
            select(trail, key);
            click("Ver as notas");
            assertFalse(marks().isEmpty());
            click("Numa progressão, 0 de 2");
        });
        for (int pass = 0; pass < MasteryProgress.PROGRESSION_GOAL; pass++) {
            for (int i = 0; i < 3; i++) {
                onEdt(() -> playAll(controller.getStudySessions().trails().currentChord()));
                Thread.sleep(AFTER_ECHO_MS);
            }
            assertEquals(pass + 1, progress(key).progression());
            if (pass == 0) {
                onEdt(() -> click("Tocar de novo"));
            }
        }
        onEdt(() -> {
            click("Nos exercícios, 0 de 1");
            assertEquals(ModeId.EXERCISES, controller.getCurrentMode());
            ExerciseSession exercises = controller.getStudySessions().exercises();
            assertEquals(ExerciseKind.TRAIL_CHORDS, exercises.kind());
            assertEquals(0, exercises.fixedTonic());
            for (int i = 0; i < 400 && !controller.getChordMastery().isMastered(key); i++) {
                answer();
                key(KeyEvent.VK_ENTER);
            }
            assertTrue(controller.getChordMastery().isMastered(key));
        });
        reopen();
        assertTrue(controller.getChordMastery().isMastered(key));
    }

    @Test
    void theMapFollowsClicksAndArrows() throws Exception {
        onEdt(() -> {
            frame.selectMode(ModeId.WORKOUT);
            frame.validate();
            TrailSession trail = controller.getStudySessions().trails();
            Component map = named(frame.getContentPane(), "Mapa de acordes");
            assertNotNull(map);
            int w = map.getWidth();
            mouse(map, MouseEvent.MOUSE_PRESSED, w - 5, map.getHeight() - 5);
            assertEquals(new ChordKey(11, TrailQuality.MM9), trail.selected());
            key(KeyEvent.VK_RIGHT);
            assertEquals(new ChordKey(11, TrailQuality.MAJ), trail.selected());
            key(KeyEvent.VK_DOWN);
            assertEquals(new ChordKey(0, TrailQuality.MAJ), trail.selected());
            assertEquals(0, controller.getKeyPc(), "the arrows do not transpose here");
        });
    }

    // --- Home and what is remembered ---

    @Test
    void theAppStartsAtHomeWithoutInventedProgress() throws Exception {
        onEdt(() -> {
            assertEquals(ModeId.HOME, controller.getCurrentMode());
            assertEquals("Lição 1: Notas e teclado, 4 min", accessibleName(homeRow(0)));
            assertEquals("Começar a aula Espaço e Respiro, 5 min", accessibleName(homeRow(1)));
            assertEquals("Montar os primeiros acordes da trilha, 3 min", accessibleName(homeRow(2)));
            assertNotNull(find("Abrir aula"));
            assertTrue(controller.getChordMastery().snapshot().isEmpty());

            homeRow(2).doClick();
            assertEquals(ModeId.WORKOUT, controller.getCurrentMode());
            click("Hoje");
            homeRow(3).doClick();
            assertEquals(ModeId.EAR, controller.getCurrentMode());
            click("Hoje");
            homeRow(1).doClick();
            assertEquals(ModeId.LESSONS, controller.getCurrentMode());
            click("Hoje");
            assertNotNull(find("Continuar aula"));
            assertEquals("m1-space", controller.getVoicingLesson());
        });
    }

    @Test
    void lastScreensFontAndShapeComeBackAtTheNextStart() throws Exception {
        onEdt(() -> {
            frame.selectMode(ModeId.EXERCISES);
            frame.selectMode(ModeId.METRONOME);
            frame.selectMode(ModeId.HOME);
            frame.openAppearance();
            click("Reta");
            FontChoice other = FontChoice.available().get(FontChoice.available().size() - 1);
            findIn(frame.getRootPane(), "Fonte " + other.label()).doClick();
        });
        FontChoice chosen = StudioTheme.fontChoice();
        StudioTheme.setFontChoice(FontChoice.INSTRUMENT);
        StudioTheme.setButtonShape(ButtonShape.SUAVE);
        reopen();
        assertEquals(ButtonShape.RETA, StudioTheme.buttonShape());
        assertEquals(chosen, StudioTheme.fontChoice());
        onEdt(() -> {
            assertEquals(ModeId.HOME, controller.getCurrentMode());
            frame.selectArea(Area.TEORIA);
            assertEquals(ModeId.EXERCISES, controller.getCurrentMode());
            frame.selectArea(Area.PRATICAR);
            assertEquals(ModeId.METRONOME, controller.getCurrentMode());
            frame.selectArea(Area.VOICINGS);
            assertEquals(ModeId.LESSONS, controller.getCurrentMode());
        });
    }

    @Test
    void nothingLeavesThePageAtTheMinimumSize() throws Exception {
        onEdt(() -> {
            controller.getTheoryProgress().setFreeMode(true);
            frame.setSize(frame.getMinimumSize());
            frame.validate();
        });
        for (int lesson = -1; lesson < 24; lesson++) {
            int index = lesson;
            onEdt(() -> {
                LessonSession lessons = controller.getStudySessions().lessons();
                if (index >= 0) {
                    lessons.open(index);
                }
                frame.selectMode(ModeId.THEORY);
                do {
                    frame.getView(ModeId.THEORY).refresh();
                    frame.validate();
                    assertChildrenFit((Container) frame.getView(ModeId.THEORY), "lesson " + index);
                } while (index >= 0 && nextCard(lessons));
            });
        }
        for (ModeId mode : List.of(ModeId.HOME, ModeId.EXERCISES, ModeId.WORKOUT)) {
            onEdt(() -> {
                frame.selectMode(mode);
                frame.validate();
            });
            onEdt(() -> {
                frame.validate();
                assertChildrenFit((Container) frame.getView(mode), mode.name());
            });
        }
    }

    private static boolean nextCard(LessonSession lessons) {
        if (!lessons.isChallengeSolved()) {
            lessons.advance();
            lessons.card().challenge().tones().forEach(t -> lessons.playNote(t.midi()));
        }
        return lessons.advance() == LessonSession.Advance.CARD_CHANGED;
    }

    private static void assertChildrenFit(Container root, String where) {
        for (Component c : root.getComponents()) {
            if (c.isVisible()) {
                assertTrue(c.getX() >= 0 && c.getX() + c.getWidth() <= root.getWidth()
                                && c.getY() + c.getHeight() <= root.getHeight(),
                        where + ": " + c.getClass().getSimpleName() + " " + c.getBounds() + " leaves " + root.getSize());
                if (c instanceof AbstractButton b && b.getText() != null && !b.getText().isEmpty()) {
                    assertTrue(b.getWidth() >= b.getPreferredSize().width, where + ": " + b.getText() + " is cut");
                } else if (c instanceof AbstractButton b && b.getComponentCount() > 0) {
                    int content = 0;
                    for (Component part : b.getComponents()) {
                        content += part.getPreferredSize().width;
                    }
                    assertTrue(content + 18 <= b.getWidth(), where + ": " + accessibleName(b) + " is cut");
                }
                if (c instanceof Container inner && !(c instanceof AbstractButton)) {
                    assertChildrenFit(inner, where);
                }
            }
        }
    }

    // --- Actions ---

    private void midi(int note) {
        controller.dispatchNoteOn(note, 90);
        controller.dispatchNoteOff(note);
    }

    private void chord(int... notes) {
        for (int n : notes) {
            controller.dispatchNoteOn(n, 90);
        }
        for (int n : notes) {
            controller.dispatchNoteOff(n);
        }
    }

    private void key(int code) {
        frame.handleKey(event(KeyEvent.KEY_PRESSED, code), null);
        frame.handleKey(event(KeyEvent.KEY_RELEASED, code), null);
    }

    private KeyEvent event(int id, int code) {
        return new KeyEvent(frame, id, System.currentTimeMillis(), 0, code, KeyEvent.CHAR_UNDEFINED);
    }

    private void clickPiano(int note) {
        PianoDockPanel dock = frame.getPianoDock();
        Component canvas = dock.getComponent(0);
        // Near the top of the keys, where black keys are, and in the middle of white ones.
        boolean black = NoteName.isBlack(note);
        int y = canvas.getHeight() - (black ? 100 : 12);
        mouse(canvas, MouseEvent.MOUSE_PRESSED, dock.keyCenterX(note), y);
        mouse(canvas, MouseEvent.MOUSE_RELEASED, dock.keyCenterX(note), y);
    }

    private static void mouse(Component c, int id, int x, int y) {
        c.dispatchEvent(new MouseEvent(c, id, System.currentTimeMillis(), 0, x, y, 1, false, MouseEvent.BUTTON1));
    }

    private void answer() {
        controller.getStudySessions().exercises().currentStep().tones().forEach(t -> midi(t.midi()));
    }

    private void passExam() {
        ExerciseSession exercises = controller.getStudySessions().exercises();
        while (!exercises.isExamPassed()) {
            answer();
            assertTrue(exercises.isDone(), exercises.exercise().prompt());
            if (!exercises.isExamPassed()) {
                click("Próxima");
            }
        }
    }

    private void playAll(ChordKey chord) {
        for (LessonTone tone : chord.tones()) {
            midi(tone.midi());
        }
    }

    private void select(TrailSession trail, ChordKey key) {
        trail.select(key);
        frame.getView(ModeId.WORKOUT).refresh();
    }

    private MasteryProgress progress(ChordKey key) {
        return controller.getChordMastery().progress(key);
    }

    private List<Mark> marks() {
        return frame.getPianoDock().getMarks();
    }

    private AbstractButton homeRow(int index) {
        for (Map.Entry<String, Integer> prefix : Map.of("Lição", 0, "aula", 1, "trilha", 2, "ouvido", 3).entrySet()) {
            if (prefix.getValue() == index) {
                return containing((Container) frame.getView(ModeId.HOME), prefix.getKey());
            }
        }
        throw new IllegalArgumentException();
    }

    private static AbstractButton containing(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof AbstractButton b && accessibleName(b).endsWith(" min") && accessibleName(b).contains(text)) {
                return b;
            }
            if (c instanceof Container inner) {
                AbstractButton found = containing(inner, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static Component named(Container root, String name) {
        for (Component c : root.getComponents()) {
            if (c.isShowing() && name.equals(c.getAccessibleContext() == null ? null : c.getAccessibleContext().getAccessibleName())) {
                return c;
            }
            Component found = c instanceof Container inner ? named(inner, name) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static String accessibleName(AbstractButton b) {
        return b.getAccessibleContext().getAccessibleName();
    }

    private AbstractButton find(String name) {
        return findIn(frame.getContentPane(), name);
    }

    private static AbstractButton findIn(Container root, String name) {
        AbstractButton b = ShellHarness.findButton(root, name);
        return b != null && b.isShowing() ? b : null;
    }

    private void click(String name) {
        AbstractButton b = findIn(frame.getRootPane(), name);
        assertNotNull(b, "button " + name);
        b.doClick(0);
    }

    private static void waitFor(BooleanSupplier condition) throws Exception {
        boolean[] met = new boolean[1];
        for (int i = 0; i < 100 && !met[0]; i++) {
            Thread.sleep(20);
            onEdt(() -> met[0] = condition.getAsBoolean());
        }
        assertTrue(met[0], "condition not met in time");
    }

    private static void onEdt(Runnable task) throws Exception {
        try {
            SwingUtilities.invokeAndWait(task);
        } catch (java.lang.reflect.InvocationTargetException ex) {
            if (ex.getCause() instanceof Error error) {
                throw error;
            }
            throw ex;
        }
    }
}
