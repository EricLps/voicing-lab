package com.ericlopes.voicinglab.theory.lessons;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExercisePickerTest {

    @Test
    void wideFiltersAvoidRecentQuestionsAndTonics() {
        for (ExerciseKind kind : List.of(ExerciseKind.MIXED, ExerciseKind.TRIADS, ExerciseKind.TRAIL_CHORDS,
                ExerciseKind.INTERVALS, ExerciseKind.SCALES)) {
            ExercisePicker picker = new ExercisePicker(new SplittableRandom(3));
            List<Exercise> asked = new ArrayList<>();
            for (int i = 0; i < 1000; i++) {
                Exercise next = picker.next(kind, 0, ExercisePicker.ANY_TONIC);
                List<Exercise> last12 = asked.subList(Math.max(0, i - 12), i);
                List<Exercise> last4 = asked.subList(Math.max(0, i - 4), i);
                assertTrue(last12.stream().noneMatch(e -> e.prompt().equals(next.prompt())), kind + " at " + i);
                assertTrue(last4.stream().noneMatch(e -> e.tonicPc() == next.tonicPc()), kind + " at " + i);
                assertFalse(next.onlyQuestion());
                asked.add(next);
            }
        }
    }

    @Test
    void neverRepeatsTwiceInARowWhenThereIsAChoice() {
        for (ExerciseKind kind : ExerciseKind.values()) {
            for (int detail = 0; detail < Math.max(1, kind.details().size()); detail++) {
                for (int tonic : new int[]{ExercisePicker.ANY_TONIC, 3}) {
                    ExercisePicker picker = new ExercisePicker(new SplittableRandom(11));
                    Exercise previous = picker.next(kind, detail, tonic);
                    for (int i = 0; i < 40; i++) {
                        Exercise next = picker.next(kind, detail, tonic);
                        if (!next.onlyQuestion()) {
                            assertNotEquals(previous.prompt(), next.prompt(), kind + "/" + detail);
                        }
                        previous = next;
                    }
                }
            }
        }
    }

    @Test
    void flagsFiltersThatLeaveASingleQuestion() {
        ExercisePicker picker = new ExercisePicker(new SplittableRandom(1));
        for (int i = 0; i < 5; i++) {
            Exercise only = picker.next(ExerciseKind.TRIADS, 1, 4);
            assertTrue(only.onlyQuestion());
            assertEquals("Monte E", only.prompt());
            assertEquals(4, only.tonicPc());
        }
        assertFalse(picker.next(ExerciseKind.TRIADS, 0, 4).onlyQuestion());
        assertTrue(picker.next(ExerciseKind.DIMINISHED, 0, 4).onlyQuestion());
        assertFalse(picker.next(ExerciseKind.DIMINISHED, 0, ExercisePicker.ANY_TONIC).onlyQuestion());
    }

    @Test
    void aFixedTonicIsRespectedForever() {
        ExercisePicker picker = new ExercisePicker(new SplittableRandom(5));
        for (int i = 0; i < 500; i++) {
            assertEquals(10, picker.next(ExerciseKind.MIXED, 0, 10).tonicPc());
        }
    }
}
