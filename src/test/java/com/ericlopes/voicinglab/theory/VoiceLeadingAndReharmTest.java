package com.ericlopes.voicinglab.theory;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VoiceLeadingAndReharmTest {

    @Test
    void allEightVoiceLeadingPairsProduceStrictOneToOneLinksInRange() {
        List<CurriculumCatalog.VlPair> pairs = CurriculumCatalog.vlPairs();
        assertEquals(8, pairs.size());

        for (CurriculumCatalog.VlPair pair : pairs) {
            VoiceLeadingEngine.VoiceLeadingResult result =
                    VoiceLeadingEngine.buildPair(pair, 0, AccidentalMode.FLAT, NotationStyle.BR);
            String ctx = pair.id();

            assertEquals(5, result.chordA().tones().size(), ctx + " chordA size");
            assertEquals(5, result.chordB().tones().size(), ctx + " chordB size");
            assertEquals(5, result.links().size(), ctx + " link count");

            Set<Integer> usedA = new HashSet<>();
            Set<Integer> usedB = new HashSet<>();
            for (VoiceLeadingEngine.VoiceLink link : result.links()) {
                assertTrue(usedA.add(link.indexA()), ctx + " duplicate indexA");
                assertTrue(usedB.add(link.indexB()), ctx + " duplicate indexB");
            }

            for (int midi : result.chordB().midiNotes()) {
                assertTrue(midi >= NoteName.PIANO_MIN && midi <= NoteName.PIANO_MAX,
                        ctx + " target MIDI out of range: " + midi);
            }

            // Ensure anchors match exact equal MIDI pitches.
            for (Integer aMidi : result.anchorMidiA()) {
                assertTrue(result.anchorMidiB().contains(aMidi), ctx + " anchor missing in B");
            }

            if ("i-i3".equals(pair.id())) {
                assertEquals(52, result.chordB().bassMidi(), "I7M/3 in C must have bass E3 (52)");
                assertTrue(result.anchorMidiA().size() >= 2, "I7M -> I7M/3 should keep common anchor notes");
            }
        }
    }

    @Test
    void chordParserSupportsBrUsAndJazzNotations() {
        assertEquals(ChordQuality.MAJ9, ChordParser.normalizeQuality("7M(9)").orElseThrow());
        assertEquals(ChordQuality.MAJ9, ChordParser.normalizeQuality("maj9").orElseThrow());
        assertEquals(ChordQuality.MAJ9, ChordParser.normalizeQuality("Δ9").orElseThrow());
        assertEquals(ChordQuality.MAJ7_SHARP11, ChordParser.normalizeQuality("7M(#11)").orElseThrow());
        assertEquals(ChordQuality.M11, ChordParser.normalizeQuality("-11").orElseThrow());
        assertEquals(ChordQuality.M9, ChordParser.normalizeQuality("m7(9)").orElseThrow());
        assertEquals(ChordQuality.SUS9, ChordParser.normalizeQuality("7(4/9)").orElseThrow());
        assertEquals(ChordQuality.DOM13, ChordParser.normalizeQuality("7(13)").orElseThrow());
        assertEquals(ChordQuality.SIX_NINE, ChordParser.normalizeQuality("6(9)").orElseThrow());
        assertEquals(ChordQuality.ALT_7SHARP9B13, ChordParser.normalizeQuality("7(#9/b13)").orElseThrow());
        assertEquals(ChordQuality.ALT_7SHARP9B13, ChordParser.normalizeQuality("7alt").orElseThrow());
        assertEquals(ChordQuality.MIN_MAJ9, ChordParser.normalizeQuality("m7M(9)").orElseThrow());
        assertEquals(ChordQuality.ADD9, ChordParser.normalizeQuality("(add9)").orElseThrow());

        List<ChordParser.ParsedChord> prog = ChordParser.parseProgression("Dm7(9) | G7(13) -> C7M(9), C7M/E");
        assertEquals(4, prog.size());
        assertEquals(ChordQuality.M9, prog.get(0).quality());
        assertEquals(ChordQuality.DOM13, prog.get(1).quality());
        assertEquals(ChordQuality.MAJ9, prog.get(2).quality());
        assertEquals(ChordQuality.MAJ7_OVER_3, prog.get(3).quality());

        assertTrue(ChordParser.matchesTypedAnswer("Db7M(9)", 1, ChordQuality.MAJ9));
        assertTrue(ChordParser.matchesTypedAnswer("C#maj9", 1, ChordQuality.MAJ9));
        assertTrue(ChordParser.matchesTypedAnswer("Eb", 3, null));
        assertFalse(ChordParser.matchesTypedAnswer("Eb7", 3, ChordQuality.MAJ7));
    }

    @Test
    void chordParserGuardsBoundsNullsControlCharsAndGarbage() {
        assertTrue(ChordParser.parseProgression(null).isEmpty());
        assertTrue(ChordParser.parseProgression("   ").isEmpty());
        assertTrue(ChordParser.parseProgression("C\u00007M").isEmpty());

        String oversized = "C ".repeat(ChordParser.MAX_INPUT_LENGTH);
        assertTrue(ChordParser.parseProgression(oversized).isEmpty());

        List<ChordParser.ParsedChord> capped = ChordParser.parseProgression(
                "C Dm Em F G Am B C Dm Em"
        );
        assertEquals(ChordParser.MAX_CHORDS, capped.size());

        assertTrue(ChordParser.parseProgression("xyz 123 ??? !!!").isEmpty());
        assertFalse(ChordParser.matchesTypedAnswer("notachord", 0, ChordQuality.MAJ));
    }

    @Test
    void reharmReapplyPreservesInsertedPassingChordsAndFillsStayInRange() {
        CurriculumCatalog.ReharmTemplate tmpl = CurriculumCatalog.reharmTemplates().get(0);
        List<ReharmEngine.ReharmBar> base = ReharmEngine.fromTemplate(
                tmpl, 0, ReharmStyle.ORIG, AccidentalMode.FLAT, NotationStyle.BR
        );
        assertEquals(4, base.size());

        ReharmEngine.ReharmBar passing = new ReharmEngine.ReharmBar(
                1, ChordQuality.DOM7_SHARP11, "Db7(#11)",
                1, ChordQuality.DOM7_SHARP11, "Passagem cromática", true
        );
        List<ReharmEngine.ReharmBar> withPassing = new java.util.ArrayList<>(base);
        withPassing.add(2, passing);

        List<ReharmEngine.ReharmBar> jazzed = ReharmEngine.reapplyStyle(
                withPassing, 0, ReharmStyle.JAZZ, AccidentalMode.FLAT, NotationStyle.BR
        );
        assertEquals(5, jazzed.size());
        assertTrue(jazzed.get(2).passing());
        assertEquals(ChordQuality.DOM7_SHARP11, jazzed.get(2).quality());
        assertEquals(1, jazzed.get(2).rootPc());

        assertFalse(ReharmEngine.substitutionOptions(7, ChordQuality.DOM7, 0).isEmpty());
        assertFalse(ReharmEngine.passingChordsBetween(2, ChordQuality.M9, 7, ChordQuality.DOM13).isEmpty());

        List<ReharmEngine.PassingFill> fills = ReharmEngine.passingFillsBetween(
                2, ChordQuality.M9, 0, ChordQuality.MAJ9, AccidentalMode.FLAT
        );
        assertEquals(2, fills.size());
        for (ReharmEngine.PassingFill fill : fills) {
            assertEquals(fill.midis().length, fill.labels().size());
            for (int midi : fill.midis()) {
                assertTrue(midi >= NoteName.PIANO_MIN && midi <= NoteName.PIANO_MAX,
                        "Fill MIDI out of range: " + midi);
            }
        }
    }

    @Test
    void reharmFromCifraHandlesValidAndInvalidInput() {
        List<ReharmEngine.ReharmBar> bars = ReharmEngine.fromCifra(
                "Dm7 G7 C7M Am7", 0, ReharmStyle.NEOSOUL, AccidentalMode.FLAT, NotationStyle.BR
        );
        assertEquals(4, bars.size());
        assertEquals(ChordQuality.M11, bars.get(0).quality());
        assertEquals(ChordQuality.SUS9, bars.get(1).quality());
        assertEquals(ChordQuality.MAJ9, bars.get(2).quality());
        assertEquals(ChordQuality.M9, bars.get(3).quality());

        assertTrue(ReharmEngine.fromCifra("garbage", 0, ReharmStyle.JAZZ, AccidentalMode.FLAT, NotationStyle.BR).isEmpty());
    }
}
