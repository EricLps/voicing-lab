package com.ericlopes.voicinglab.theory;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoteSpellingTest {

    private static final String LETTERS = "CDEFGAB";
    private static final int[] MAJOR_SCALE = {0, 2, 4, 5, 7, 9, 11};

    private static VoicedChord chord(int root, ChordQuality q, AccidentalMode acc, String roman) {
        return VoicingEngine.applyVoicing(root, q, VoicingStyle.ABERTO, acc, NotationStyle.BR, roman, null);
    }

    private static String nameOf(VoicedChord chord, String degree) {
        return chord.tones().stream().filter(t -> t.label().equals(degree)).findFirst().orElseThrow().name();
    }

    @Test
    void chordTonesTakeTheLetterOfTheirDegree() {
        VoicedChord a = chord(9, ChordQuality.MAJ9, AccidentalMode.FLAT, "");
        assertEquals("A7M(9)", a.symbol());
        assertEquals("C#", nameOf(a, "3"));
        assertEquals("G#", nameOf(a, "7M"));
        assertEquals("Eb", nameOf(chord(0, ChordQuality.M7, AccidentalMode.SHARP, ""), "b3"));
        assertEquals("F#", nameOf(chord(0, ChordQuality.MAJ7_SHARP11, AccidentalMode.FLAT, ""), "#11"));
        assertEquals("Cb", nameOf(chord(1, ChordQuality.DOM7, AccidentalMode.FLAT, ""), "b7"));
        assertEquals("D#", nameOf(chord(0, ChordQuality.ALT_7SHARP9B13, AccidentalMode.FLAT, ""), "#9"));
        assertEquals("Ab", nameOf(chord(0, ChordQuality.ALT_7SHARP9B13, AccidentalMode.SHARP, ""), "b13"));
    }

    @Test
    void everyToneMatchesItsDegreeLetterAndPitchInAllStylesRootsAndModes() {
        for (AccidentalMode acc : AccidentalMode.values()) {
            for (VoicingStyle style : VoicingStyle.values()) {
                for (int root = 0; root < 12; root++) {
                    for (ChordQuality q : ChordQuality.values()) {
                        VoicedChord c = VoicingEngine.applyVoicing(root, q, style, acc, NotationStyle.BR, "", null);
                        String rootName = NoteName.format(root, acc);
                        assertTrue(c.symbol().startsWith(rootName), c.symbol());
                        for (ChordTone t : c.tones()) {
                            String ctx = c.symbol() + " " + style + " " + t.label();
                            int degree = Integer.parseInt(t.label().replaceAll("[^0-9]", ""));
                            int expected = (LETTERS.indexOf(rootName.charAt(0)) + degree - 1) % 7;
                            assertEquals(LETTERS.charAt(expected), t.name().charAt(0), ctx);
                            assertEquals(t.pc(), NoteName.parseNotePc(t.name()), ctx);
                        }
                    }
                }
            }
        }
    }

    @Test
    void modeDecidesTheRootAndTheoreticalRootsKeepDoubleAccidentals() {
        assertEquals("Ab7M", chord(8, ChordQuality.MAJ7, AccidentalMode.FLAT, "").symbol());
        VoicedChord gSharp = chord(8, ChordQuality.MAJ7, AccidentalMode.SHARP, "");
        assertEquals("G#7M", gSharp.symbol());
        assertEquals("B#", nameOf(gSharp, "3"));
        assertEquals("F##", nameOf(gSharp, "7M"));
        assertEquals("Bbb", nameOf(chord(6, ChordQuality.M7, AccidentalMode.FLAT, ""), "b3"));
        assertEquals("G#7M/B#", chord(8, ChordQuality.MAJ7_OVER_3, AccidentalMode.SHARP, "").symbol());
        assertEquals("A7M/C#", chord(9, ChordQuality.MAJ7_OVER_3, AccidentalMode.FLAT, "").symbol());
    }

    @Test
    void octaveBelongsToTheLetter() {
        assertEquals("Cb4", NoteName.withOctave("Cb", 59));
        assertEquals("B3", NoteName.withOctave("B", 59));
        assertEquals("B#3", NoteName.withOctave("B#", 60));
        assertEquals("C4", NoteName.withOctave("C", 60));
    }

    @Test
    void diatonicRootsFollowTheKeyInEveryKeyAndMode() {
        for (AccidentalMode acc : AccidentalMode.values()) {
            for (int key = 0; key < 12; key++) {
                String tonic = NoteName.format(key, acc);
                for (int degree = 0; degree < 7; degree++) {
                    int pc = NoteName.wrapPc(key + MAJOR_SCALE[degree]);
                    String name = NoteName.rootInKey(key, pc, acc);
                    int expected = (LETTERS.indexOf(tonic.charAt(0)) + degree) % 7;
                    assertEquals(LETTERS.charAt(expected), name.charAt(0), tonic + " degree " + (degree + 1));
                    assertEquals(pc, NoteName.parseNotePc(name));
                }
            }
        }
        assertEquals("F#", NoteName.rootInKey(2, 6, AccidentalMode.FLAT));
        assertEquals("Bb", NoteName.rootInKey(5, 10, AccidentalMode.SHARP));
    }

    @Test
    void chromaticRootsAreLoweredDegreesInFlatModeAndPlainSharpsInSharpMode() {
        assertEquals("Db", NoteName.rootInKey(0, 1, AccidentalMode.FLAT));
        assertEquals("Fb", NoteName.rootInKey(8, 4, AccidentalMode.FLAT));
        assertEquals("Bbb", NoteName.rootInKey(1, 9, AccidentalMode.FLAT));
        assertEquals("F#", NoteName.rootInKey(0, 6, AccidentalMode.SHARP));
        assertEquals("G", NoteName.rootInKey(9, 7, AccidentalMode.SHARP));
    }

    @Test
    void romanNumeralSpellsTheRootInItsKey() {
        assertEquals("F#m7", chord(6, ChordQuality.M7, AccidentalMode.FLAT, "iii").symbol());
        assertEquals("Db7(#11)", chord(1, ChordQuality.DOM7_SHARP11, AccidentalMode.SHARP, "bII7").symbol());
        assertEquals("Bb7M", chord(10, ChordQuality.MAJ7, AccidentalMode.SHARP, "IV").symbol());
        assertEquals("C#", NoteName.rootFromRoman("VI7alt", 1, AccidentalMode.FLAT));
        assertEquals("D", NoteName.rootFromRoman("I/3", 2, AccidentalMode.FLAT));
        assertEquals("Db", NoteName.rootFromRoman("V7/vi", 1, AccidentalMode.FLAT));
        assertEquals("Db", NoteName.rootFromRoman("", 1, AccidentalMode.FLAT));
        assertEquals("C#", NoteName.rootFromRoman(null, 1, AccidentalMode.SHARP));
    }

    @Test
    void curriculumRomansAgreeWithTheirKeyOffsets() {
        for (int key = 0; key < 12; key++) {
            int k = key;
            CurriculumCatalog.lessonModules().forEach(m -> m.chords().forEach(
                    c -> assertRomanMatchesKey(k, c.degreeOffset(), c.roman())));
            CurriculumCatalog.progressions().forEach(p -> p.chords().forEach(
                    c -> assertRomanMatchesKey(k, c.degreeOffset(), c.roman())));
            CurriculumCatalog.harmonicSections().forEach(s -> s.slots().forEach(
                    c -> assertRomanMatchesKey(k, c.degreeOffset(), c.roman())));
            CurriculumCatalog.vlPairs().forEach(p -> {
                assertRomanMatchesKey(k, p.fromOffset(), p.fromRoman());
                assertRomanMatchesKey(k, p.toOffset(), p.toRoman());
            });
        }
    }

    private static void assertRomanMatchesKey(int key, int offset, String roman) {
        int pc = NoteName.wrapPc(key + offset);
        assertEquals(NoteName.rootInKey(key, pc, AccidentalMode.FLAT),
                NoteName.rootFromRoman(roman, pc, AccidentalMode.FLAT), "key=" + key + " roman=" + roman);
    }

    @Test
    void enginesThatKnowTheKeySpellRootsByDegree() {
        VoiceLeadingEngine.VoiceLeadingResult pair = VoiceLeadingEngine.buildPair(
                CurriculumCatalog.vlPairs().get(5), 2, AccidentalMode.FLAT, NotationStyle.BR);
        assertEquals("F#m7", pair.chordA().symbol());
        assertEquals("Bm7(9)", pair.chordB().symbol());
        assertEquals("C#", nameOf(pair.chordB(), "9"));

        assertEquals("F#m7", ReharmEngine.suggestForChord(
                6, ChordQuality.M7, ReharmStyle.JAZZ, 2, AccidentalMode.FLAT, NotationStyle.BR).origSymbol());

        Random rng = new Random(7);
        for (int i = 0; i < 200; i++) {
            CurriculumCatalog.EarChallenge ear = CurriculumCatalog.generateEarChallenge(
                    i % 2 == 0 ? "notes" : "basic", 2, AccidentalMode.FLAT, NotationStyle.BR, rng);
            assertFalse(ear.chord().symbol().startsWith("Gb") || ear.chord().symbol().startsWith("Db"),
                    ear.chord().symbol());
        }
    }

    @Test
    void detectorSuggestionsAreSpelledFromTheDetectedRoot() {
        List<ChordDetector.NextSuggestion> next = ChordDetector.detect(
                List.of(45, 57, 60, 64, 67), AccidentalMode.SHARP, NotationStyle.BR).orElseThrow().suggestions();
        assertEquals("D7(13)", next.get(0).chord().symbol());
        assertEquals("C7M(9)", next.get(1).chord().symbol());
        assertEquals("G7M", next.get(2).chord().symbol());
    }

    @Test
    void detectorSpellsEverythingInsideTheGivenKey() {
        // F# A C# E, the iii of D.
        ChordDetector.DetectedChord found = ChordDetector.detectInKey(
                List.of(54, 57, 61, 64), 2, AccidentalMode.FLAT, NotationStyle.BR).orElseThrow();
        assertEquals("F#m7", found.symbol());
        assertEquals("F#", found.rootName());
        assertEquals(ChordQuality.M7, found.quality());
        assertEquals(List.of("B7(13)", "A7M(9)", "E7M"),
                found.suggestions().stream().map(s -> s.chord().symbol()).toList());
    }

    @Test
    void linkingPhrasesAreSpelledInsideTheGivenKey() {
        for (ReharmEngine.PassingFill fill : ReharmEngine.passingFillsInKey(
                9, ChordQuality.DOM7, 6, ChordQuality.M7, 2, AccidentalMode.FLAT)) {
            assertFalse(fill.labels().toString().contains("Gb"), fill.labels().toString());
            assertFalse(fill.labels().toString().contains("Db"), fill.labels().toString());
        }
    }

    @Test
    void doubleAccidentalSymbolsSplitAndParse() {
        NoteName.ChordSymbolParts parts = NoteName.formatChordParts("Bbb7(#11)");
        assertEquals("Bbb", parts.root());
        assertEquals("7(#11)", parts.quality());
        assertEquals("F##", NoteName.formatChordParts("D#7M/F##").bass());
        assertEquals(9, ChordParser.parseSingleChord("Bbb7M").orElseThrow().rootPc());
        assertThrows(IllegalArgumentException.class, () -> VoicingEngine.applyVoicing(
                "H", ChordQuality.MAJ, VoicingStyle.ABERTO, NotationStyle.BR, "", null));
    }
}
