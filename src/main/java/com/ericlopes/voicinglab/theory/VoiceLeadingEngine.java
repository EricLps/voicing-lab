package com.ericlopes.voicinglab.theory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Computes smooth two-hand voice leading between chord pairs with strict 1-to-1 matching.
 */
public final class VoiceLeadingEngine {

    private static final int LH_MAX_MIDI = 63;
    private static final int RH_MAX_INVERSION_SPAN = 9;

    private VoiceLeadingEngine() {
    }

    public record VoiceLink(int indexA, int indexB, boolean anchor, boolean handSwap, int semitoneDelta) {
    }

    public record VoiceLeadingResult(
            VoicedChord chordA,
            VoicedChord chordB,
            List<VoiceLink> links,
            Set<Integer> anchorMidiA,
            Set<Integer> anchorMidiB,
            Set<Integer> swapMidiA,
            Set<Integer> swapMidiB
    ) {
        public VoiceLeadingResult {
            Objects.requireNonNull(chordA, "chordA");
            Objects.requireNonNull(chordB, "chordB");
            links = List.copyOf(links);
            anchorMidiA = Set.copyOf(anchorMidiA);
            anchorMidiB = Set.copyOf(anchorMidiB);
            swapMidiA = Set.copyOf(swapMidiA);
            swapMidiB = Set.copyOf(swapMidiB);
        }
    }

    public static VoiceLeadingResult buildPair(
            CurriculumCatalog.VlPair pair,
            int keyPc,
            AccidentalMode acc,
            NotationStyle not
    ) {
        Objects.requireNonNull(pair, "pair");
        AccidentalMode safeAcc = acc == null ? AccidentalMode.FLAT : acc;
        NotationStyle safeNot = not == null ? NotationStyle.BR : not;

        int rootA = NoteName.wrapPc(keyPc + pair.fromOffset());
        int rootB = NoteName.wrapPc(keyPc + pair.toOffset());

        VoicedChord chordA = VoicingEngine.applyVoicing(
                rootA, pair.fromQuality(), VoicingStyle.ABERTO, safeAcc, safeNot, pair.fromRoman(), null
        );
        VoicedChord chordB = buildOptimalTarget(
                chordA, NoteName.rootFromRoman(pair.toRoman(), rootB, safeAcc), pair.toQuality(), pair.toRoman(), safeNot
        );

        List<VoiceLink> links = matchVoices(chordA.tones(), chordB.tones());

        Set<Integer> anchorMidiA = new HashSet<>();
        Set<Integer> anchorMidiB = new HashSet<>();
        Set<Integer> swapMidiA = new HashSet<>();
        Set<Integer> swapMidiB = new HashSet<>();
        for (VoiceLink link : links) {
            ChordTone tA = chordA.tones().get(link.indexA());
            ChordTone tB = chordB.tones().get(link.indexB());
            if (link.anchor()) {
                anchorMidiA.add(tA.midi());
                anchorMidiB.add(tB.midi());
            }
            if (link.handSwap()) {
                swapMidiA.add(tA.midi());
                swapMidiB.add(tB.midi());
            }
        }

        return new VoiceLeadingResult(chordA, chordB, links, anchorMidiA, anchorMidiB, swapMidiA, swapMidiB);
    }

    private static VoicedChord buildOptimalTarget(
            VoicedChord chordA,
            String rootNameB,
            ChordQuality qB,
            String romanB,
            NotationStyle not
    ) {
        int rootB = NoteName.parseNotePc(rootNameB);
        int[] lhOffB = qB.lhOffsetsRaw();
        int[] rhOffB = qB.rhOffsetsRaw();

        // Build all 3 close RH inversions represented as pitch-class offsets packed tightly (span <= 9).
        int[] rhPcs = new int[rhOffB.length];
        for (int i = 0; i < rhOffB.length; i++) {
            rhPcs[i] = NoteName.wrapPc(rhOffB[i]);
        }

        int[][] rhShapes = new int[3][3];
        int shapeCount = 0;
        for (int rot = 0; rot < 3; rot++) {
            int s0 = rhPcs[rot];
            int s1 = rhPcs[(rot + 1) % 3];
            while (s1 <= s0) {
                s1 += 12;
            }
            int s2 = rhPcs[(rot + 2) % 3];
            while (s2 <= s1) {
                s2 += 12;
            }
            if (s2 - s0 <= RH_MAX_INVERSION_SPAN) {
                rhShapes[shapeCount][0] = s0;
                rhShapes[shapeCount][1] = s1;
                rhShapes[shapeCount][2] = s2;
                shapeCount++;
            }
        }

        // Gather chordA LH and RH MIDIs into primitive arrays for zero-box distance scoring.
        List<ChordTone> tonesA = chordA.tones();
        int totalA = tonesA.size();
        int[] aMidis = new int[totalA];
        int[] aLh = new int[totalA];
        int[] aRh = new int[totalA];
        int aLhLen = 0;
        int aRhLen = 0;
        for (int i = 0; i < totalA; i++) {
            ChordTone t = tonesA.get(i);
            int m = t.midi();
            aMidis[i] = m;
            if (t.hand() == Hand.LH) {
                aLh[aLhLen++] = m;
            } else {
                aRh[aRhLen++] = m;
            }
        }

        double bestScore = Double.NEGATIVE_INFINITY;
        boolean found = false;
        int bestLh0 = 0;
        int bestLh1 = 0;
        int bestRh0 = 0;
        int bestRh1 = 0;
        int bestRh2 = 0;

        for (int lhOct = 0; lhOct < 3; lhOct++) {
            int base = 36 + lhOct * 12 + rootB;
            int lh0 = base + lhOffB[0];
            int lh1 = base + lhOffB[1];
            if (lh0 < NoteName.PIANO_MIN || lh1 > LH_MAX_MIDI) {
                continue;
            }

            // Keep slash-third bass clear and distinct from muddy bottom range.
            if (qB == ChordQuality.MAJ7_OVER_3 && lh0 < 48) {
                continue;
            }

            double lhDist = (aLhLen == 2)
                    ? Math.abs(lh0 - aLh[0]) + Math.abs(lh1 - aLh[1])
                    : (totalA > 0 ? Math.abs(lh0 - aMidis[0]) : 0.0);

            for (int si = 0; si < shapeCount; si++) {
                int[] shape = rhShapes[si];
                for (int rhOct = 2; rhOct <= 5; rhOct++) {
                    int rhBase = rhOct * 12 + rootB;
                    int rh0 = rhBase + shape[0];
                    int rh1 = rhBase + shape[1];
                    int rh2 = rhBase + shape[2];

                    if (rh0 < NoteName.PIANO_MIN || rh2 > NoteName.PIANO_MAX) {
                        continue;
                    }
                    if (rh0 <= lh1) {
                        continue;
                    }

                    int span = rh2 - rh0;
                    int anchors = countCommonMidis(aMidis, lh0, lh1, rh0, rh1, rh2);
                    double distSum = lhDist + minimalSortedDistance(aRh, aRhLen, rh0, rh1, rh2);

                    double score = anchors * 100.0
                            - distSum
                            - lhDist * 0.35
                            - span * 0.5
                            - Math.abs(lh0 - 48.0) * 0.15;

                    if (score > bestScore) {
                        bestScore = score;
                        found = true;
                        bestLh0 = lh0;
                        bestLh1 = lh1;
                        bestRh0 = rh0;
                        bestRh1 = rh1;
                        bestRh2 = rh2;
                    }
                }
            }
        }

        if (!found) {
            return VoicingEngine.applyVoicing(rootNameB, qB, VoicingStyle.ABERTO, not, romanB, null);
        }

        List<ChordTone> tones = new ArrayList<>(5);
        int offLh0 = NoteName.wrapPc(bestLh0 - rootB);
        int offLh1 = NoteName.wrapPc(bestLh1 - rootB);
        tones.add(VoicingEngine.makeTone(bestLh0, rootB, resolvePreferredOffset(qB, offLh0, lhOffB[0]), qB, rootNameB, Hand.LH));
        tones.add(VoicingEngine.makeTone(bestLh1, rootB, resolvePreferredOffset(qB, offLh1, lhOffB[1]), qB, rootNameB, Hand.LH));

        int offRh0 = NoteName.wrapPc(bestRh0 - rootB);
        int offRh1 = NoteName.wrapPc(bestRh1 - rootB);
        int offRh2 = NoteName.wrapPc(bestRh2 - rootB);
        tones.add(VoicingEngine.makeTone(bestRh0, rootB, resolvePreferredOffset(qB, offRh0, offRh0), qB, rootNameB, Hand.RH));
        tones.add(VoicingEngine.makeTone(bestRh1, rootB, resolvePreferredOffset(qB, offRh1, offRh1), qB, rootNameB, Hand.RH));
        tones.add(VoicingEngine.makeTone(bestRh2, rootB, resolvePreferredOffset(qB, offRh2, offRh2), qB, rootNameB, Hand.RH));
        tones.sort(Comparator.comparingInt(ChordTone::midi));

        int[] midiNotes = new int[tones.size()];
        List<String> noteNames = new ArrayList<>(tones.size());
        int pcMask = 0;
        for (int i = 0; i < tones.size(); i++) {
            ChordTone t = tones.get(i);
            midiNotes[i] = t.midi();
            noteNames.add(t.name());
            pcMask |= (1 << t.pc());
        }
        int[] pitchClasses = new int[Integer.bitCount(pcMask)];
        int idx = 0;
        for (int pc = 0; pc < 12; pc++) {
            if ((pcMask & (1 << pc)) != 0) {
                pitchClasses[idx++] = pc;
            }
        }

        return new VoicedChord(
                rootB,
                qB,
                VoicingStyle.ABERTO,
                qB.formatSymbol(rootNameB, not),
                qB.formula(),
                qB.vibe(),
                qB.styles(),
                qB.handTrick(),
                qB.tip(),
                romanB == null ? "" : romanB,
                tones,
                midiNotes,
                pitchClasses,
                noteNames
        );
    }

    private static int resolvePreferredOffset(ChordQuality q, int modOff, int fallback) {
        for (int off : q.offsetsRaw()) {
            if (Math.floorMod(off, 12) == modOff) {
                return off;
            }
        }
        return fallback;
    }

    private static int countCommonMidis(int[] aMidis, int lh0, int lh1, int rh0, int rh1, int rh2) {
        int count = 0;
        for (int a : aMidis) {
            if (a == lh0 || a == lh1 || a == rh0 || a == rh1 || a == rh2) {
                count++;
            }
        }
        return count;
    }

    private static double minimalSortedDistance(int[] aRh, int aRhLen, int rh0, int rh1, int rh2) {
        double sum = 0.0;
        if (aRhLen > 0) {
            sum += Math.abs(rh0 - aRh[0]);
        }
        if (aRhLen > 1) {
            sum += Math.abs(rh1 - aRh[1]);
        }
        if (aRhLen > 2) {
            sum += Math.abs(rh2 - aRh[2]);
        }
        return sum;
    }

    /**
     * Strict 1-to-1 matching:
     * Pass 1 exact MIDI anchors, Pass 2 nearest same-hand pairs, Pass 3 fallback nearest pairs.
     */
    private static List<VoiceLink> matchVoices(List<ChordTone> tonesA, List<ChordTone> tonesB) {
        int nA = tonesA.size();
        int nB = tonesB.size();
        boolean[] usedA = new boolean[nA];
        boolean[] usedB = new boolean[nB];
        List<VoiceLink> links = new ArrayList<>(Math.min(nA, nB));

        // Pass 1: exact MIDI anchors (prefer same hand if ever tied).
        for (int i = 0; i < nA; i++) {
            ChordTone a = tonesA.get(i);
            int matchIdx = -1;
            for (int j = 0; j < nB; j++) {
                if (usedB[j]) {
                    continue;
                }
                ChordTone b = tonesB.get(j);
                if (a.midi() == b.midi()) {
                    matchIdx = j;
                    if (a.hand() == b.hand()) {
                        break;
                    }
                }
            }
            if (matchIdx >= 0) {
                usedA[i] = true;
                usedB[matchIdx] = true;
                boolean swap = a.hand() != tonesB.get(matchIdx).hand();
                links.add(new VoiceLink(i, matchIdx, true, swap, 0));
            }
        }

        // Pass 2: nearest same-hand unmatched pairs.
        while (true) {
            int bestI = -1;
            int bestJ = -1;
            int bestDist = Integer.MAX_VALUE;
            for (int i = 0; i < nA; i++) {
                if (usedA[i]) {
                    continue;
                }
                ChordTone a = tonesA.get(i);
                for (int j = 0; j < nB; j++) {
                    if (usedB[j]) {
                        continue;
                    }
                    ChordTone b = tonesB.get(j);
                    if (a.hand() != b.hand()) {
                        continue;
                    }
                    int dist = Math.abs(b.midi() - a.midi());
                    if (dist < bestDist) {
                        bestDist = dist;
                        bestI = i;
                        bestJ = j;
                    }
                }
            }
            if (bestI < 0) {
                break;
            }
            usedA[bestI] = true;
            usedB[bestJ] = true;
            int delta = tonesB.get(bestJ).midi() - tonesA.get(bestI).midi();
            links.add(new VoiceLink(bestI, bestJ, false, false, delta));
        }

        // Pass 3: fallback nearest unmatched pairs across hands.
        while (true) {
            int bestI = -1;
            int bestJ = -1;
            int bestDist = Integer.MAX_VALUE;
            for (int i = 0; i < nA; i++) {
                if (usedA[i]) {
                    continue;
                }
                ChordTone a = tonesA.get(i);
                for (int j = 0; j < nB; j++) {
                    if (usedB[j]) {
                        continue;
                    }
                    ChordTone b = tonesB.get(j);
                    int dist = Math.abs(b.midi() - a.midi());
                    if (dist < bestDist) {
                        bestDist = dist;
                        bestI = i;
                        bestJ = j;
                    }
                }
            }
            if (bestI < 0) {
                break;
            }
            usedA[bestI] = true;
            usedB[bestJ] = true;
            ChordTone a = tonesA.get(bestI);
            ChordTone b = tonesB.get(bestJ);
            links.add(new VoiceLink(bestI, bestJ, false, a.hand() != b.hand(), b.midi() - a.midi()));
        }

        links.sort(Comparator.comparingInt(VoiceLink::indexA));
        return links;
    }
}
