package com.ericlopes.voicinglab.theory;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Identifies chords from arbitrary MIDI note collections and suggests natural harmonic continuations.
 */
public final class ChordDetector {

    private ChordDetector() {
    }

    public record NextSuggestion(String why, VoicedChord chord) {
    }

    public record DetectedChord(
            String symbol,
            String formula,
            String vibe,
            boolean exact,
            List<NextSuggestion> suggestions
    ) {
        public DetectedChord {
            suggestions = List.copyOf(suggestions);
        }
    }

    public static Optional<DetectedChord> detect(
            Collection<Integer> midiNotes,
            AccidentalMode acc,
            NotationStyle not
    ) {
        if (midiNotes == null || midiNotes.size() < 2) {
            return Optional.empty();
        }
        AccidentalMode safeAcc = acc == null ? AccidentalMode.FLAT : acc;
        NotationStyle safeNot = not == null ? NotationStyle.BR : not;

        TreeSet<Integer> pcs = new TreeSet<>();
        int bassMidi = Integer.MAX_VALUE;
        for (Integer midi : midiNotes) {
            if (midi == null || midi < 0 || midi > 127) {
                continue;
            }
            pcs.add(NoteName.wrapPc(midi));
            if (midi < bassMidi) {
                bassMidi = midi;
            }
        }
        if (pcs.size() < 2 || bassMidi == Integer.MAX_VALUE) {
            return Optional.empty();
        }

        int bassPc = NoteName.wrapPc(bassMidi);
        int inputMask = 0;
        for (int pc : pcs) {
            inputMask |= (1 << pc);
        }
        int inputCount = Integer.bitCount(inputMask);

        ChordQuality bestQuality = null;
        int bestRoot = 0;
        boolean bestExact = false;
        double bestScore = -1.0;

        for (ChordQuality q : ChordQuality.values()) {
            int qMask = 0;
            for (int off : q.uniquePitchClassOffsets()) {
                qMask |= (1 << off);
            }
            int qCount = Integer.bitCount(qMask);

            for (int root = 0; root < 12; root++) {
                int shiftedMask = rotateMask12(qMask, root);
                int common = Integer.bitCount(inputMask & shiftedMask);
                if (common < 2) {
                    continue;
                }
                int union = Integer.bitCount(inputMask | shiftedMask);
                boolean exact = (inputMask == shiftedMask);
                double score = exact ? 100.0 : (common * 10.0) / union;

                if (exact && q == ChordQuality.MAJ7_OVER_3) {
                    if (bassPc == NoteName.wrapPc(root + 4)) {
                        score += 2.5;
                    } else {
                        score -= 2.0;
                    }
                } else if (bassPc == root) {
                    score += exact ? 2.0 : 1.2;
                }

                // Prefer simpler chord qualities when pitch-class sets tie equally.
                score -= qCount * 0.05;
                if (common == inputCount && qCount > inputCount) {
                    score -= 0.4;
                }

                if (score > bestScore) {
                    bestScore = score;
                    bestQuality = q;
                    bestRoot = root;
                    bestExact = exact;
                }
            }
        }

        if (bestQuality == null) {
            return Optional.empty();
        }

        String symbol = bestQuality.formatSymbol(bestRoot, safeAcc, safeNot);
        List<NextSuggestion> suggestions = buildSuggestions(bestRoot, bestQuality, safeAcc, safeNot);

        return Optional.of(new DetectedChord(
                symbol,
                bestQuality.formula(),
                bestQuality.vibe(),
                bestExact,
                suggestions
        ));
    }

    private static List<NextSuggestion> buildSuggestions(
            int rootPc,
            ChordQuality q,
            AccidentalMode acc,
            NotationStyle not
    ) {
        return switch (q) {
            case DOM7, DOM13, SUS9, ALT_7SHARP9B13, DOM7_SHARP11 -> List.of(
                    suggestion("Resolução V -> I", rootPc + 5, ChordQuality.MAJ9, "I", acc, not),
                    suggestion("Resolução deceptiva V -> vi", rootPc + 2, ChordQuality.M9, "vi", acc, not),
                    suggestion("Substituto trítono bII7", rootPc + 6, ChordQuality.DOM7_SHARP11, "bII7", acc, not)
            );
            case M7, M9, M11, MIN, MIN_MAJ9 -> List.of(
                    suggestion("Dominante de preparação (IV -> V)", rootPc + 5, ChordQuality.DOM13, "V", acc, not),
                    suggestion("Repouso relativo maior", rootPc + 3, ChordQuality.MAJ9, "I", acc, not),
                    suggestion("Quarto grau suspenso / suave", rootPc + 10, ChordQuality.MAJ7, "IV", acc, not)
            );
            default -> List.of(
                    suggestion("Abertura luminosa para o IV", rootPc + 5, ChordQuality.MAJ7_SHARP11, "IV", acc, not),
                    suggestion("Passagem relativa ao vi", rootPc + 9, ChordQuality.M9, "vi", acc, not),
                    suggestion("Preparação no V suspenso", rootPc + 7, ChordQuality.SUS9, "V", acc, not)
            );
        };
    }

    private static NextSuggestion suggestion(
            String why,
            int rootPc,
            ChordQuality q,
            String roman,
            AccidentalMode acc,
            NotationStyle not
    ) {
        VoicedChord chord = VoicingEngine.applyVoicing(rootPc, q, VoicingStyle.ABERTO, acc, not, roman, null);
        return new NextSuggestion(why, chord);
    }

    private static int rotateMask12(int mask, int shift) {
        int s = NoteName.wrapPc(shift);
        return ((mask << s) | (mask >>> (12 - s))) & 0xFFF;
    }
}
