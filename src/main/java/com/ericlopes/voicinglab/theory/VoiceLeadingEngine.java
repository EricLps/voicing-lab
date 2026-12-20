package com.ericlopes.voicinglab.theory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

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
        VoicedChord chordB = buildOptimalTarget(chordA, rootB, pair.toQuality(), pair.toRoman(), safeAcc, safeNot);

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
            int rootB,
            ChordQuality qB,
            String romanB,
            AccidentalMode acc,
            NotationStyle not
    ) {
        int[] lhOffB = qB.lhOffsets();
        int[] rhOffB = qB.rhOffsets();

        // Build all 3 close RH inversions represented as pitch-class offsets packed tightly (span <= 9).
        int[] rhPcs = new int[rhOffB.length];
        for (int i = 0; i < rhOffB.length; i++) {
            rhPcs[i] = NoteName.wrapPc(rhOffB[i]);
        }

        List<int[]> rhShapes = new ArrayList<>(3);
        for (int rot = 0; rot < 3; rot++) {
            int[] shape = new int[3];
            shape[0] = rhPcs[rot];
            for (int k = 1; k < 3; k++) {
                int candidate = rhPcs[(rot + k) % 3];
                while (candidate <= shape[k - 1]) {
                    candidate += 12;
                }
                shape[k] = candidate;
            }
            if (shape[2] - shape[0] <= RH_MAX_INVERSION_SPAN) {
                rhShapes.add(shape);
            }
        }

        // Gather chordA LH and RH MIDIs for distance scoring.
        int[] aMidis = chordA.midiNotes();
        int[] aLh = chordA.tones().stream().filter(t -> t.hand() == Hand.LH).mapToInt(ChordTone::midi).toArray();
        int[] aRh = chordA.tones().stream().filter(t -> t.hand() == Hand.RH).mapToInt(ChordTone::midi).toArray();

        double bestScore = Double.NEGATIVE_INFINITY;
        int[] bestLh = null;
        int[] bestRh = null;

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

            int[] candLh = {lh0, lh1};
            double lhDist = (aLh.length == 2)
                    ? Math.abs(candLh[0] - aLh[0]) + Math.abs(candLh[1] - aLh[1])
                    : Math.abs(candLh[0] - aMidis[0]);

            for (int[] shape : rhShapes) {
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

                    int[] candRh = {rh0, rh1, rh2};
                    int span = rh2 - rh0;
                    int anchors = countCommonMidis(aMidis, candLh, candRh);
                    double distSum = lhDist + minimalSortedDistance(aRh, candRh);

                    double score = anchors * 100.0
                            - distSum
                            - lhDist * 0.35
                            - span * 0.5
                            - Math.abs(lh0 - 48.0) * 0.15;

                    if (score > bestScore) {
                        bestScore = score;
                        bestLh = candLh;
                        bestRh = candRh;
                    }
                }
            }
        }

        if (bestLh == null || bestRh == null) {
            return VoicingEngine.applyVoicing(rootB, qB, VoicingStyle.ABERTO, acc, not, romanB, null);
        }

        List<ChordTone> tones = new ArrayList<>(5);
        for (int i = 0; i < bestLh.length; i++) {
            int off = NoteName.wrapPc(bestLh[i] - rootB);
            tones.add(VoicingEngine.makeTone(bestLh[i], rootB, resolvePreferredOffset(qB, off, lhOffB[i]), qB, acc, Hand.LH));
        }
        for (int i = 0; i < bestRh.length; i++) {
            int off = NoteName.wrapPc(bestRh[i] - rootB);
            tones.add(VoicingEngine.makeTone(bestRh[i], rootB, resolvePreferredOffset(qB, off, off), qB, acc, Hand.RH));
        }
        tones.sort(Comparator.comparingInt(ChordTone::midi));

        int[] midiNotes = new int[tones.size()];
        List<String> noteNames = new ArrayList<>(tones.size());
        TreeSet<Integer> pcs = new TreeSet<>();
        for (int i = 0; i < tones.size(); i++) {
            ChordTone t = tones.get(i);
            midiNotes[i] = t.midi();
            noteNames.add(t.name());
            pcs.add(t.pc());
        }
        int[] pitchClasses = new int[pcs.size()];
        int idx = 0;
        for (Integer pc : pcs) {
            pitchClasses[idx++] = pc;
        }

        return new VoicedChord(
                rootB,
                qB,
                VoicingStyle.ABERTO,
                qB.formatSymbol(rootB, acc, not),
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
        for (int off : q.offsets()) {
            if (Math.floorMod(off, 12) == modOff) {
                return off;
            }
        }
        return fallback;
    }

    private static int countCommonMidis(int[] aMidis, int[] lhB, int[] rhB) {
        int count = 0;
        for (int a : aMidis) {
            if (contains(lhB, a) || contains(rhB, a)) {
                count++;
            }
        }
        return count;
    }

    private static boolean contains(int[] arr, int val) {
        for (int x : arr) {
            if (x == val) {
                return true;
            }
        }
        return false;
    }

    private static double minimalSortedDistance(int[] a, int[] b) {
        int n = Math.min(a.length, b.length);
        double sum = 0.0;
        for (int i = 0; i < n; i++) {
            sum += Math.abs(b[i] - a[i]);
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
