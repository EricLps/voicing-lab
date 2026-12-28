package com.ericlopes.voicinglab.theory.lessons;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DegreeSpellerTest {

    private static List<String> names(int root, String degrees) {
        return DegreeSpeller.tones(root, DegreeSpeller.keyName(root), degrees).stream()
                .map(LessonTone::name).toList();
    }

    private static List<Integer> midi(int root, String degrees) {
        return DegreeSpeller.tones(root, DegreeSpeller.keyName(root), degrees).stream()
                .map(LessonTone::midi).toList();
    }

    @Test
    void spellsByLetterInsteadOfByPitchClass() {
        assertEquals("F", DegreeSpeller.nameOf(1, "3"));
        assertEquals("Fb", DegreeSpeller.nameOf(1, "b3"));
        assertEquals("Bb", DegreeSpeller.nameOf(0, "b7"));
        assertEquals("D#", DegreeSpeller.nameOf(0, "#9"));
        assertEquals("Eb", DegreeSpeller.nameOf(0, "b3"));
        assertEquals("Cb", DegreeSpeller.nameOf(6, "4"));
        assertEquals("F#", DegreeSpeller.nameOf(11, "5"));
        assertEquals("A#", DegreeSpeller.nameOf(0, "#6"));
    }

    @Test
    void everyMajorScaleUsesEachLetterOnce() {
        for (int root = 0; root < 12; root++) {
            assertEquals(7, names(root, "1 2 3 4 5 6 7M").stream().map(n -> n.charAt(0)).distinct().count());
        }
        assertEquals(List.of("F", "G", "A", "Bb", "C", "D", "E", "F"), names(5, "1 2 3 4 5 6 7M 8"));
        assertEquals(List.of("Gb", "Ab", "Bb", "Cb", "Db", "Eb", "F"), names(6, "1 2 3 4 5 6 7M"));
    }

    @Test
    void tonesAlwaysAscendAndCompoundDegreesSoundAboveTheOctave() {
        assertEquals(List.of(48, 52, 55, 59, 62), midi(0, "1 3 5 7M 9"));
        assertEquals(List.of(50), midi(0, "2"));
        assertEquals(List.of(62), midi(0, "9"));
        assertEquals(List.of(62, 66, 69), midi(0, "9 #11 13"));
        assertEquals(List.of(52, 55, 60), midi(0, "3 5 1"));
        assertEquals(List.of(48, 60), midi(0, "1 8"));
    }

    @Test
    void sequencesMoveTogetherWhenOneChordWouldLeaveThePiano() {
        List<List<LessonTone>> chords = DegreeSpeller.sequence(7, "G", List.of("8 3 #11 b7", "7M #2 #4 #6"));
        assertEquals(55, chords.get(0).get(0).midi());
        assertEquals(54, chords.get(1).get(0).midi());
    }

    @Test
    void rejectsUnknownDegrees() {
        assertThrows(IllegalArgumentException.class, () -> DegreeSpeller.semitones("b4x"));
        assertThrows(IllegalArgumentException.class, () -> DegreeSpeller.tones(0, "C", "1 10"));
        assertTrue(DegreeSpeller.isDegree("b13"));
    }
}
