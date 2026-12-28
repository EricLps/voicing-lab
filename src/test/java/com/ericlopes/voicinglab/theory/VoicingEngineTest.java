package com.ericlopes.voicinglab.theory;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VoicingEngineTest {

    @Test
    void all216AbertoCombinationsSatisfyTeacherInvariants() {
        int count = 0;
        for (int rootPc = 0; rootPc < 12; rootPc++) {
            for (ChordQuality quality : ChordQuality.values()) {
                VoicedChord chord = VoicingEngine.applyVoicing(
                        rootPc,
                        quality,
                        VoicingStyle.ABERTO,
                        AccidentalMode.FLAT,
                        NotationStyle.BR,
                        "",
                        null
                );
                List<ChordTone> tones = chord.tones();
                List<ChordTone> lh = tones.stream().filter(t -> t.hand() == Hand.LH).toList();
                List<ChordTone> rh = tones.stream().filter(t -> t.hand() == Hand.RH).toList();
                String ctx = "root=" + rootPc + " quality=" + quality.key() + " symbol=" + chord.symbol();

                assertEquals(2, lh.size(), "Expected exactly 2 LH tones for " + ctx);
                assertEquals(3, rh.size(), "Expected exactly 3 RH tones for " + ctx);
                assertEquals(5, tones.size(), "Expected 5 total tones for " + ctx);

                assertTrue(lh.get(1).midi() < rh.get(0).midi(), "Hands must not overlap for " + ctx);

                int lhSpan = lh.get(1).midi() - lh.get(0).midi();
                int rhSpan = rh.get(2).midi() - rh.get(0).midi();
                assertTrue(lhSpan <= 10, "LH span " + lhSpan + " > 10 for " + ctx);
                assertTrue(rhSpan <= 7, "RH span " + rhSpan + " > 7 for " + ctx);

                Set<Integer> seen = new HashSet<>();
                for (ChordTone tone : tones) {
                    assertTrue(tone.midi() >= NoteName.PIANO_MIN && tone.midi() <= NoteName.PIANO_MAX,
                            "Tone out of piano range: " + tone.midi() + " for " + ctx);
                    assertTrue(seen.add(tone.midi()), "Duplicate MIDI " + tone.midi() + " for " + ctx);
                }
                count++;
            }
        }
        assertEquals(216, count);
    }

    @Test
    void maj7Over3InCPutsBassOnE3() {
        VoicedChord chord = VoicingEngine.applyVoicing(
                0,
                ChordQuality.MAJ7_OVER_3,
                VoicingStyle.ABERTO,
                AccidentalMode.FLAT,
                NotationStyle.BR,
                "I/3",
                null
        );
        assertEquals("C7M/E", chord.symbol());
        assertEquals(52, chord.bassMidi(), "Bass of C7M/E should be E3 (MIDI 52)");
        assertEquals("E3", chord.tones().get(0).fullName());
    }

    @Test
    void allOtherVoicingStylesStayInRangeWithoutDuplicates() {
        List<VoicingStyle> otherStyles = List.of(
                VoicingStyle.FECHADO,
                VoicingStyle.DROP2,
                VoicingStyle.ROOTLESS,
                VoicingStyle.INVERSAO
        );

        for (VoicingStyle style : otherStyles) {
            for (int rootPc = 0; rootPc < 12; rootPc++) {
                for (ChordQuality quality : ChordQuality.values()) {
                    VoicedChord chord = VoicingEngine.applyVoicing(
                            rootPc, quality, style, AccidentalMode.SHARP, NotationStyle.BR, "", "Dica customizada"
                    );
                    String ctx = "style=" + style + " root=" + rootPc + " q=" + quality.key();
                    assertEquals("Dica customizada", chord.tip());
                    assertFalse(chord.tones().isEmpty(), "Empty tones for " + ctx);

                    int[] midis = chord.midiNotes();
                    assertEquals(chord.tones().size(), midis.length);
                    Set<Integer> seen = new HashSet<>();
                    int prev = Integer.MIN_VALUE;
                    for (int midi : midis) {
                        assertTrue(midi >= NoteName.PIANO_MIN && midi <= NoteName.PIANO_MAX,
                                "Out of range MIDI " + midi + " for " + ctx);
                        assertTrue(seen.add(midi), "Duplicate MIDI " + midi + " for " + ctx);
                        assertTrue(midi > prev, "MIDIs must be strictly ascending for " + ctx);
                        prev = midi;
                    }
                }
            }
        }
    }

    @Test
    void voicedChordDefensivelyCopiesArraysAndLists() {
        VoicedChord chord = VoicingEngine.applyVoicing(
                0, ChordQuality.MAJ9, VoicingStyle.ABERTO, AccidentalMode.FLAT, NotationStyle.BR, "I", null
        );
        int[] midis = chord.midiNotes();
        int orig = midis[0];
        midis[0] = 99;
        assertEquals(orig, chord.midiNotes()[0]);
        assertNotEquals(99, chord.bassMidi());
    }

    @Test
    void everyStyleSoundsTheChordItNames() {
        for (VoicingStyle style : VoicingStyle.values()) {
            for (int root = 0; root < 12; root++) {
                for (ChordQuality q : ChordQuality.values()) {
                    VoicedChord chord = VoicingEngine.applyVoicing(
                            root, q, style, AccidentalMode.FLAT, NotationStyle.BR, "", null);
                    String ctx = style + " " + chord.symbol();
                    Set<Integer> allowed = new HashSet<>();
                    for (int off : q.offsets()) {
                        allowed.add((root + off) % 12);
                    }
                    Set<Integer> sounding = new HashSet<>();
                    for (ChordTone tone : chord.tones()) {
                        assertNotEquals("?", tone.label(), ctx);
                        sounding.add(tone.pc());
                    }
                    assertTrue(allowed.containsAll(sounding), ctx + " sounds " + sounding);
                    if (style == VoicingStyle.ROOTLESS) {
                        assertFalse(sounding.contains(root), ctx + " must leave the root out");
                        allowed.remove(root);
                    }
                    if (style != VoicingStyle.ABERTO) {
                        assertEquals(allowed, sounding, ctx);
                    }
                }
            }
        }
        VoicedChord c = VoicingEngine.applyVoicing(
                0, ChordQuality.MAJ, VoicingStyle.FECHADO, AccidentalMode.FLAT, NotationStyle.BR, "", null);
        assertEquals(List.of("C4", "E4", "G4"), c.tones().stream().map(ChordTone::fullName).toList());
    }
}
