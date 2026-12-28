package com.ericlopes.voicinglab.theory.lessons;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExerciseGeneratorTest {

    private static final int DRAWS = 10;

    private final ExerciseGenerator generator = new ExerciseGenerator(new SplittableRandom(7));

    private static List<Integer> midi(ExerciseStep step) {
        return step.tones().stream().map(LessonTone::midi).toList();
    }

    @Test
    void everyKindDetailAndTonicIsSolvableAndRejectsWrongNotes() {
        for (ExerciseKind kind : ExerciseKind.values()) {
            for (int detail = 0; detail < Math.max(1, kind.details().size()); detail++) {
                for (int tonic = 0; tonic < 12; tonic++) {
                    for (int draw = 0; draw < DRAWS; draw++) {
                        Exercise exercise = generator.generate(kind, detail, tonic);
                        String where = kind + "/" + detail + "/" + tonic + ": " + exercise.prompt();
                        assertEquals(tonic, exercise.tonicPc(), where);
                        assertFalse(exercise.prompt().isBlank() || exercise.subtitle().isBlank(), where);
                        for (ExerciseStep step : exercise.steps()) {
                            checkStep(where, exercise, step);
                        }
                    }
                }
            }
        }
    }

    private static void checkStep(String where, Exercise exercise, ExerciseStep step) {
        List<Integer> answer = midi(step);
        assertTrue(step.isSolvedBy(answer), where);
        assertTrue(answer.stream().allMatch(m -> m >= 41 && m <= 76), where + answer);
        assertFalse(step.isSolvedBy(List.of()), where);
        if (exercise.singleNote()) {
            assertEquals(1, answer.size(), where);
            for (int m = answer.get(0) - 6; m <= answer.get(0) + 6; m++) {
                assertEquals(Math.floorMod(m - answer.get(0), 12) == 0 && (!step.exactOctave() || m == answer.get(0)),
                        step.isSolvedBy(List.of(m)), where + " with " + m);
            }
            assertEquals(!step.exactOctave(), step.isSolvedBy(List.of(answer.get(0) + 12)), where);
            return;
        }
        for (int skip = 0; skip < answer.size(); skip++) {
            List<Integer> partial = new java.util.ArrayList<>(answer);
            partial.remove(skip);
            assertFalse(step.isSolvedBy(partial), where + " without " + answer.get(skip));
        }
        for (int extra = 41; extra <= 76; extra++) {
            if (step.toneFor(extra).isEmpty()) {
                List<Integer> withWrong = new java.util.ArrayList<>(answer);
                withWrong.add(extra);
                assertFalse(step.isSolvedBy(withWrong), where + " plus " + extra);
            }
        }
        if (step.bassRequired()) {
            List<Integer> inverted = new java.util.ArrayList<>(answer.subList(1, answer.size()));
            inverted.add(answer.get(0) + 24);
            assertFalse(step.isSolvedBy(inverted), where + " with another bass");
        }
        if (step.credit() != null) {
            List<Integer> credited = step.credit().tones().stream().map(LessonTone::pc).sorted().toList();
            List<Integer> played = new java.util.ArrayList<>(answer.stream().map(m -> m % 12).toList());
            step.optionalTones().forEach(t -> played.add(t.pc()));
            assertTrue(played.containsAll(credited), where + " credits " + step.credit().id());
        }
    }

    @Test
    void aSemitoneIsNamedLikeTheKeyBeginnersSee() {
        for (int tonic = 0; tonic < 12; tonic++) {
            Exercise exercise = generator.generate(ExerciseKind.STEPS, 1, tonic);
            LessonTone answer = exercise.steps().get(0).tones().get(0);
            assertEquals(DegreeSpeller.keyName(tonic + 1 == 12 ? 0 : tonic + 1), answer.name());
            assertEquals((tonic + 1) % 12, answer.pc());
        }
    }

    @Test
    void detailsChooseWhatTheirLabelSays() {
        for (int tonic = 0; tonic < 12; tonic++) {
            String key = DegreeSpeller.keyName(tonic);
            assertEquals("Um semitom acima de " + key, generator.generate(ExerciseKind.STEPS, 1, tonic).prompt());
            assertEquals("Um tom acima de " + key, generator.generate(ExerciseKind.STEPS, 2, tonic).prompt());
            assertEquals("Sétima maior acima de " + key,
                    generator.generate(ExerciseKind.INTERVALS, 10, tonic).prompt());
            assertEquals("Escala de " + key + " de blues", generator.generate(ExerciseKind.SCALES, 9, tonic).prompt());
            assertEquals("Monte " + key + "7M/3", generator.generate(ExerciseKind.TRAIL_CHORDS, 12, tonic).prompt());
            assertEquals("Toque o bIII de " + key, generator.generate(ExerciseKind.BORROWED, 4, tonic).prompt());
            assertEquals("V7/vi em " + key + " maior",
                    generator.generate(ExerciseKind.SECONDARY_DOMINANTS, 5, tonic).prompt());
            assertEquals("iii vi ii V em " + key, generator.generate(ExerciseKind.PROGRESSIONS, 5, tonic).prompt());
        }
    }

    @Test
    void theSecondAndTheNinthAreDifferentKeys() {
        for (int tonic = 0; tonic < 12; tonic++) {
            ExerciseStep second = generator.generate(ExerciseKind.COMPOUND, 1, tonic).steps().get(0);
            ExerciseStep ninth = generator.generate(ExerciseKind.COMPOUND, 2, tonic).steps().get(0);
            int root = DegreeSpeller.rootMidi(tonic);
            assertEquals(List.of(root + 2), midi(second));
            assertEquals(List.of(root + 14), midi(ninth));
            assertFalse(second.isSolvedBy(midi(ninth)));
            assertFalse(ninth.isSolvedBy(midi(second)));
        }
    }

    @Test
    void creditsOnlyTrailChords() {
        Exercise secondary = generator.generate(ExerciseKind.SECONDARY_DOMINANTS, 1, 0);
        assertEquals(new ChordKey(9, TrailQuality.DOM7), secondary.steps().get(0).credit());
        assertEquals(new ChordKey(2, TrailQuality.MIN), secondary.steps().get(1).credit());
        assertNull(generator.generate(ExerciseKind.TRIADS, 3, 0).steps().get(0).credit());
        assertNull(generator.generate(ExerciseKind.INVERSIONS, 1, 0).steps().get(0).credit());
        assertNull(generator.generate(ExerciseKind.TENSIONS, 4, 0).steps().get(0).credit());
        for (int detail = 1; detail <= 18; detail++) {
            ChordKey credit = generator.generate(ExerciseKind.TRAIL_CHORDS, detail, 4).steps().get(0).credit();
            assertNotNull(credit);
            assertEquals(TrailQuality.values()[detail - 1], credit.quality());
        }
    }

    @Test
    void rejectsInvalidRequests() {
        assertThrows(IllegalArgumentException.class, () -> generator.generate(ExerciseKind.NOTES, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(ExerciseKind.TRIADS, 5, 0));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(ExerciseKind.TRIADS, 0, 12));
    }
}
