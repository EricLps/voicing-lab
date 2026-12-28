package com.ericlopes.voicinglab.theory;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VoiceLeadingOptimalityTest {

    /** Five notes ordered left to right: two for the left hand, three for the right. */
    private record Candidate(int common, int movement) {
    }

    @Test
    void all96CasesKeepCommonTonesThenMoveTheLeastPossible() {
        List<String> failures = new ArrayList<>();
        int cases = 0;
        for (CurriculumCatalog.VlPair pair : CurriculumCatalog.vlPairs()) {
            for (int key = 0; key < 12; key++) {
                VoiceLeadingEngine.VoiceLeadingResult r =
                        VoiceLeadingEngine.buildPair(pair, key, AccidentalMode.FLAT, NotationStyle.BR);
                String ctx = pair.id() + " " + r.chordA().symbol() + " -> " + r.chordB().symbol();
                int[] a = r.chordA().midiNotes();

                assertHandsInOrderAndRange(r.chordB(), ctx);
                Candidate best = bruteForce(a, r.chordB().rootPc(), pair.toQuality());
                int shown = r.links().stream().mapToInt(l -> Math.abs(l.semitoneDelta())).sum();
                if (r.anchorMidiA().size() != best.common() || shown != best.movement()) {
                    failures.add(ctx + ": " + r.anchorMidiA().size() + " common, " + shown
                            + " semitones; possible " + best);
                }
                cases++;
            }
        }
        assertEquals(96, cases);
        assertTrue(failures.isEmpty(), failures.size() + " suboptimal: " + String.join("\n", failures));
    }

    @Test
    void minorNinthToThirteenthMovesTwentySemitonesWithTwoCommonTones() {
        VoiceLeadingEngine.VoiceLeadingResult r = VoiceLeadingEngine.buildPair(
                CurriculumCatalog.vlPairs().get(0), 0, AccidentalMode.FLAT, NotationStyle.BR);
        assertEquals("Dm7(9)", r.chordA().symbol());
        assertEquals("G7(13)", r.chordB().symbol());
        assertEquals(2, r.anchorMidiA().size());
        assertEquals(20, r.links().stream().mapToInt(l -> Math.abs(l.semitoneDelta())).sum());
    }

    @Test
    void bassWalksUpAThirdInEveryKeyWhenTheChordInverts() {
        for (int key = 0; key < 12; key++) {
            VoiceLeadingEngine.VoiceLeadingResult r = VoiceLeadingEngine.buildPair(
                    CurriculumCatalog.vlPairs().get(3), key, AccidentalMode.FLAT, NotationStyle.BR);
            assertEquals(4, r.chordB().bassMidi() - r.chordA().bassMidi(), r.chordB().symbol());
        }
    }

    private static void assertHandsInOrderAndRange(VoicedChord chord, String ctx) {
        List<ChordTone> tones = chord.tones();
        assertEquals(List.of(Hand.LH, Hand.LH, Hand.RH, Hand.RH, Hand.RH),
                tones.stream().map(ChordTone::hand).toList(), ctx);
        for (int i = 0; i < tones.size(); i++) {
            int midi = tones.get(i).midi();
            assertTrue(midi >= NoteName.PIANO_MIN && midi <= NoteName.PIANO_MAX, ctx + " midi " + midi);
            assertTrue(i == 0 || midi > tones.get(i - 1).midi(), ctx + " order");
        }
        assertTrue(tones.get(4).midi() - tones.get(2).midi() <= 9, ctx + " right hand reach");
    }

    /** Tries every placement of the template's left hand and every close right-hand shape on the keyboard. */
    private static Candidate bruteForce(int[] from, int root, ChordQuality q) {
        int[] lh = q.lhOffsets();
        int rhMask = Arrays.stream(q.rhOffsets()).map(o -> 1 << ((root + o) % 12)).sum();
        Candidate best = null;
        for (int low = NoteName.PIANO_MIN; low <= 63; low++) {
            int high = low + lh[1] - lh[0];
            if (Math.floorMod(low - root - lh[0], 12) != 0 || high > 63) {
                continue;
            }
            for (int x = high + 1; x <= NoteName.PIANO_MAX; x++) {
                for (int y = x + 1; y <= NoteName.PIANO_MAX; y++) {
                    for (int z = y + 1; z <= Math.min(NoteName.PIANO_MAX, x + 9); z++) {
                        if (((1 << x % 12) | (1 << y % 12) | (1 << z % 12)) != rhMask) {
                            continue;
                        }
                        int[] to = {low, high, x, y, z};
                        int common = (int) Arrays.stream(to)
                                .filter(m -> Arrays.stream(from).anyMatch(n -> n == m)).count();
                        int movement = cheapestPairing(from, to, new int[]{0, 1, 2, 3, 4}, 0);
                        if (best == null || common > best.common()
                                || common == best.common() && movement < best.movement()) {
                            best = new Candidate(common, movement);
                        }
                    }
                }
            }
        }
        return best;
    }

    private static int cheapestPairing(int[] from, int[] to, int[] order, int fixed) {
        if (fixed == order.length) {
            return IntStream.range(0, order.length).map(i -> Math.abs(to[order[i]] - from[i])).sum();
        }
        int best = Integer.MAX_VALUE;
        for (int i = fixed; i < order.length; i++) {
            swap(order, fixed, i);
            best = Math.min(best, cheapestPairing(from, to, order, fixed + 1));
            swap(order, fixed, i);
        }
        return best;
    }

    private static void swap(int[] a, int i, int j) {
        int t = a[i];
        a[i] = a[j];
        a[j] = t;
    }
}
