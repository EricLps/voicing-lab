package com.ericlopes.voicinglab.theory.lessons;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalInt;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExerciseSessionTest {

    private long now;
    private TheoryProgress progress;
    private ChordMastery mastery;
    private ExerciseSession session;

    @BeforeEach
    void setUp() {
        progress = new TheoryProgress();
        mastery = new ChordMastery();
        session = new ExerciseSession(LessonCatalog.get(), progress, mastery, new SplittableRandom(9), () -> now);
    }

    private NoteResult play(int... notes) {
        NoteResult last = NoteResult.IGNORED;
        for (int note : notes) {
            last = session.playNote(note);
        }
        return last;
    }

    private void solve() {
        while (!session.isDone()) {
            now += 1000;
            session.clearPressed();
            for (LessonTone tone : session.currentStep().tones()) {
                session.playNote(tone.midi());
            }
        }
    }

    @Test
    void everyFilterCombinationCanBePlayedThroughTheSession() {
        for (ExerciseKind kind : ExerciseKind.values()) {
            for (int detail = 0; detail < Math.max(1, kind.details().size()); detail++) {
                for (int tonic = 0; tonic < 12; tonic++) {
                    session.configure(kind, detail, tonic);
                    for (int i = 0; i < 3; i++) {
                        solve();
                        assertTrue(session.message().startsWith("Certo! "), session.message());
                        session.next();
                    }
                    assertEquals("3 certas de 3", session.counterText());
                }
            }
        }
    }

    @Test
    void chordFeedbackFollowsTheHand() {
        session.configure(ExerciseKind.TRIADS, 1, 0);
        assertEquals("Com esses filtros só existe esta pergunta. Sorteie a tônica ou mude o detalhe para variar.",
                session.message());
        assertEquals(NoteResult.PENDING, play(48));
        assertEquals("Boa, continue.", session.message());
        play(49);
        assertEquals("Uma nota não faz parte.", session.message());
        play(50);
        assertEquals("2 notas não fazem parte.", session.message());
        play(49, 50);
        assertEquals(List.of(48), session.pressed());
        play(52);
        assertEquals(NoteResult.COMPLETED, play(55));
        assertEquals("Certo! C: C E G", session.message());
        assertEquals(NoteResult.IGNORED, play(60));
        assertEquals("1 certa de 1", session.counterText());
        assertEquals("Tônica C, fixa", session.tonicLabel());
    }

    @Test
    void inversionsAskForTheBass() {
        session.configure(ExerciseKind.TRAIL_CHORDS, 12, 0);
        play(48, 52, 55, 59);
        assertFalse(session.isDone());
        assertEquals("Notas certas. Falta acertar a mais grave.", session.message());
        session.clearPressed();
        play(52, 55, 59, 60);
        assertTrue(session.isDone());
    }

    @Test
    void compoundIntervalsAskForTheOctave() {
        session.configure(ExerciseKind.COMPOUND, 2, 0);
        assertEquals(OptionalInt.of(48), session.markedRoot());
        play(50);
        assertEquals("Nota certa, oitava errada. A 9 fica depois da oitava.", session.message());
        assertEquals(NoteResult.COMPLETED, play(62));
        session.configure(ExerciseKind.COMPOUND, 1, 0);
        play(62);
        assertEquals("Nota certa, oitava errada. A 2 fica antes da oitava.", session.message());
        session.showHint();
        assertEquals("Conte 2 semitons a partir de C.", session.message());
        session.configure(ExerciseKind.COMPOUND, 2, 0);
        session.showHint();
        assertEquals("Conte 14 semitons a partir de C.", session.message());
    }

    @Test
    void helpIsNotCountedAsUnaided() {
        session.configure(ExerciseKind.TRAIL_CHORDS, 0, 0);
        session.showHint();
        assertTrue(session.message().startsWith("Tônica C. Graus: "));
        solve();
        assertEquals(1, session.total());
        assertEquals(0, session.unaidedTotal());
        assertEquals(List.of(ExerciseSession.Attempt.AIDED), session.history());
        assertTrue(mastery.snapshot().isEmpty());

        session.next();
        assertFalse(session.isAided());
        play(41);
        assertEquals(session.currentStep().tones(), session.showAnswer());
        assertTrue(session.pressed().isEmpty());
        assertTrue(session.message().endsWith(". Agora toque você."));
        solve();
        assertEquals("0 certas de 2", session.counterText());

        session.next();
        ChordKey credit = session.currentStep().credit();
        solve();
        assertEquals(1, mastery.progress(credit).exercises());
        session.next();
        session.skip();
        assertEquals(3, session.total());
    }

    @Test
    void aSingleAvailableQuestionDoesNotCreditTheTrail() {
        session.configure(ExerciseKind.TRIADS, 1, 0);
        solve();
        assertTrue(mastery.snapshot().isEmpty());
        session.configure(ExerciseKind.PROGRESSIONS, 0, 0);
        solve();
        assertTrue(mastery.snapshot().size() >= 3);
    }

    @Test
    void lateNotesOfThePreviousChordDoNotLeak() {
        session.configure(ExerciseKind.PROGRESSIONS, 1, 0);
        assertEquals(NoteResult.STEP_COMPLETED, play(50, 53, 57));
        assertEquals(1, session.stepIndex());
        assertTrue(session.isStepDone(0));
        now += 599;
        assertEquals(NoteResult.IGNORED, play(62));
        assertTrue(session.pressed().isEmpty());
        assertEquals(NoteResult.PENDING, play(55));
        now += 1;
        assertEquals(NoteResult.PENDING, play(62));
        assertEquals(NoteResult.STEP_COMPLETED, play(59));
        now += 600;
        assertEquals(NoteResult.COMPLETED, play(60, 64, 67));
        assertEquals("Certo! C: C E G", session.message());
    }

    @Test
    void scalesAdvanceNoteByNote() {
        session.configure(ExerciseKind.SCALES, 1, 0);
        assertEquals(8, session.exercise().steps().size());
        play(48);
        assertEquals(NoteResult.PENDING, play(49));
        assertEquals("Uma nota não faz parte.", session.message());
        assertEquals(NoteResult.STEP_COMPLETED, play(50));
        assertEquals(NoteResult.COMPLETED, play(52, 53, 55, 57, 59, 60));
    }

    @Test
    void historyKeepsTheLastTenAndCountersReset() {
        session.configure(ExerciseKind.NOTES, 0, ExercisePicker.ANY_TONIC);
        assertEquals("Sem limite", session.counterText());
        for (int i = 0; i < 25; i++) {
            if (i == 24) {
                session.showHint();
                assertEquals("É a tecla marcada no teclado.", session.message());
                assertTrue(session.markedRoot().isPresent());
            }
            solve();
            session.next();
        }
        assertEquals("24 certas de 25", session.counterText());
        assertEquals(10, session.history().size());
        assertEquals(ExerciseSession.Attempt.AIDED, session.history().get(9));
        session.resetCounters();
        assertEquals("Sem limite", session.counterText());
    }

    @Test
    void examCountsOnlyUnaidedAnswersAndUnlocksTheNextLesson() {
        session.configure(ExerciseKind.TRIADS, 2, 5);
        assertFalse(session.startExam(1));
        assertFalse(session.isExam());
        assertTrue(session.startExam(0));
        assertEquals("Prova da lição 1: Notas e teclado", session.examTitle());
        for (int i = 0; i < 3; i++) {
            session.showHint();
            solve();
            assertTrue(session.message().startsWith("Certo, mas com ajuda não conta para a prova. "));
            session.next();
        }
        assertEquals("0 de 8", session.counterText());
        for (int i = 0; i < 8; i++) {
            assertFalse(session.isExamPassed());
            session.next();
            solve();
        }
        assertTrue(session.isExamPassed());
        assertEquals("8 de 8", session.counterText());
        assertEquals("Próxima lição", session.nextLabel());
        assertEquals(OptionalInt.of(1), session.lessonAfterExam());
        assertEquals("Prova concluída. A próxima lição está liberada.", session.message());
        assertTrue(progress.isUnlocked(LessonCatalog.get(), 1));
        session.exitExam();
        assertEquals(ExerciseKind.TRIADS, session.kind());
        assertEquals("Monte Fm", session.exercise().prompt());
        assertEquals("Sem limite", session.counterText());
    }

    @Test
    void changingAFilterLeavesTheExam() {
        session.startExam(0);
        session.setKind(ExerciseKind.TRIADS);
        assertFalse(session.isExam());
        assertTrue(session.exercise().prompt().startsWith("Monte "));
        session.setFixedTonic(2);
        assertEquals(2, session.exercise().tonicPc());
        assertThrows(IllegalArgumentException.class, () -> session.setDetail(9));
        assertThrows(IllegalArgumentException.class, () -> session.setFixedTonic(12));
        assertThrows(IllegalArgumentException.class, () -> session.playNote(128));
    }
}
