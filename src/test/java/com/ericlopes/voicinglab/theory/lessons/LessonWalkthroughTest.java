package com.ericlopes.voicinglab.theory.lessons;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.OptionalInt;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LessonWalkthroughTest {

    private final LessonCatalog catalog = LessonCatalog.get();
    private long now;
    private TheoryProgress progress;
    private LessonSession lessons;
    private ExerciseSession exercises;

    @BeforeEach
    void setUp() {
        progress = new TheoryProgress();
        lessons = new LessonSession(catalog, progress);
        exercises = new ExerciseSession(catalog, progress, new ChordMastery(), new SplittableRandom(21), () -> now);
    }

    private void solveChallenge() {
        NoteResult last = NoteResult.IGNORED;
        for (LessonTone tone : lessons.card().challenge().tones()) {
            assertFalse(lessons.isChallengeSolved());
            assertEquals(LessonSession.Advance.BLOCKED, lessons.advance());
            assertEquals("", lessons.advanceLabel());
            last = lessons.playNote(tone.midi());
        }
        assertEquals(NoteResult.COMPLETED, last);
        assertTrue(lessons.message().startsWith("Certo! "));
    }

    private void passExam() {
        while (!exercises.isExamPassed()) {
            for (LessonTone tone : exercises.currentStep().tones()) {
                exercises.playNote(tone.midi());
            }
            now += 1000;
            if (exercises.isDone()) {
                exercises.next();
            }
        }
    }

    @Test
    void theWholeCourseGoesFromLockedToFinished() {
        int challenges = 0;
        for (int i = 0; i < catalog.size(); i++) {
            for (int later = i + 1; later < catalog.size(); later++) {
                assertFalse(lessons.isUnlocked(later));
                assertFalse(lessons.open(later));
                assertFalse(exercises.startExam(later));
            }
            assertEquals(i + " de 24 lições concluídas", lessons.summary());
            assertTrue(lessons.open(i));
            lessons.setKey(i * 5);
            LessonSession.Advance step = null;
            int cards = 1;
            while (step != LessonSession.Advance.START_EXAM) {
                if (!lessons.isChallengeSolved()) {
                    assertEquals("Sua vez", lessons.advanceLabel());
                    assertEquals(LessonSession.Advance.CHALLENGE_STARTED, lessons.advance());
                    solveChallenge();
                    challenges++;
                }
                step = lessons.advance();
                if (step == LessonSession.Advance.CARD_CHANGED) {
                    cards++;
                }
            }
            assertEquals("Fazer a prova", lessons.advanceLabel());
            assertEquals(catalog.lesson(i).cards().size(), cards);
            assertFalse(lessons.isCompleted(i));
            assertTrue(exercises.startExam(lessons.lessonIndex()));
            passExam();
            assertTrue(lessons.isCompleted(i));
            assertEquals("Refazer a prova", lessons.advanceLabel());
            assertEquals(i < 23 ? OptionalInt.of(i + 1) : OptionalInt.empty(), exercises.lessonAfterExam());
            assertEquals(i < 23 ? "Próxima lição" : "Ver as lições", exercises.nextLabel());
            exercises.exitExam();
        }
        assertEquals("24 de 24 lições concluídas", lessons.summary());
        assertEquals(61, challenges);
        assertEquals(61, progress.solvedChallenges().size());
    }

    @Test
    void challengesAreSolvableInEveryKeyAndRejectWrongNotes() {
        for (Lesson lesson : catalog.lessons()) {
            for (int c = 0; c < lesson.cards().size(); c++) {
                if (lesson.cards().get(c).challenge() == null) {
                    continue;
                }
                for (int key = 0; key < 12; key++) {
                    LessonSession session = new LessonSession(catalog, new TheoryProgress());
                    session.setFreeMode(true);
                    session.setKey(key);
                    session.open(lesson.index());
                    while (session.cardIndex() < c || !session.isChallengeActive()) {
                        if (session.advance() == LessonSession.Advance.CHALLENGE_STARTED && session.cardIndex() < c) {
                            session.card().challenge().tones().forEach(t -> session.playNote(t.midi()));
                        }
                    }
                    int wrong = 41;
                    while (session.toneFor(wrong).isPresent()) {
                        wrong++;
                    }
                    session.playNote(wrong);
                    session.card().challenge().tones().forEach(t -> session.playNote(t.midi()));
                    assertFalse(session.isChallengeSolved());
                    assertEquals("Uma nota não faz parte.", session.message());
                    assertEquals(NoteResult.COMPLETED, session.playNote(wrong), lesson.id() + "/" + c);
                }
            }
        }
    }

    @Test
    void theBassIsCheckedWhenTheChallengeAsks() {
        lessons.setFreeMode(true);
        lessons.open(7);
        lessons.advance();
        lessons.advance();
        lessons.playNote(48);
        lessons.playNote(52);
        lessons.playNote(55);
        assertEquals("Notas certas. Falta acertar a mais grave.", lessons.message());
        lessons.playNote(48);
        assertEquals(NoteResult.COMPLETED, lessons.playNote(60));
    }

    @Test
    void solvedChallengesStaySolvedAndTheExampleViewIsReachable() {
        lessons.open(0);
        lessons.advance();
        lessons.playNote(41);
        lessons.leaveChallenge();
        assertTrue(lessons.pressed().isEmpty());
        assertEquals("Sua vez", lessons.advanceLabel());
        lessons.advance();
        lessons.card().challenge().tones().forEach(t -> lessons.playNote(t.midi()));
        assertEquals(LessonSession.Advance.CARD_CHANGED, lessons.advance());
        lessons.previousCard();
        assertEquals("Continuar", lessons.advanceLabel());
        assertEquals(LessonSession.Advance.CARD_CHANGED, lessons.advance());
        lessons.close();
        assertFalse(lessons.isOpen());
        assertEquals(LessonSession.Advance.BLOCKED, lessons.advance());
    }

    @Test
    void changingTheKeyRestartsTheChallenge() {
        lessons.setFreeMode(true);
        lessons.open(6);
        lessons.advance();
        lessons.playNote(48);
        lessons.setKey(2);
        assertTrue(lessons.isChallengeActive());
        assertTrue(lessons.pressed().isEmpty());
        assertEquals("Monte D maior", lessons.card().challenge().prompt());
        lessons.open(0);
        assertTrue(lessons.card().keyFixed());
        assertEquals(0, lessons.card().keyPc());
    }

    @Test
    void freeModeOpensEverythingAndCanBeTurnedOff() {
        assertFalse(lessons.open(20));
        lessons.setFreeMode(true);
        assertTrue(lessons.open(20));
        assertTrue(lessons.canSkipToExam());
        assertTrue(exercises.startExam(20));
        passExam();
        lessons.setFreeMode(false);
        assertTrue(lessons.isUnlocked(20));
        assertTrue(lessons.isUnlocked(21));
        assertFalse(lessons.isUnlocked(19));
        assertEquals("Conclua a lição 19 para abrir esta", lessons.lockMessage(19));
    }

    @Test
    void skippingStraightToTheExamUnlocksTheNextLesson() {
        lessons.open(0);
        assertTrue(lessons.canSkipToExam());
        assertTrue(exercises.startExam(0));
        passExam();
        assertTrue(lessons.open(1));
        assertTrue(progress.solvedChallenges().isEmpty());
    }
}
