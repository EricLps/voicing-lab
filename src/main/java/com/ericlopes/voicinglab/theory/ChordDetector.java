package com.ericlopes.voicinglab.theory;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Identifies chords from arbitrary MIDI note collections and suggests natural harmonic continuations.
 */
public final class ChordDetector {

    private static final ChordQuality[] ALL_QUALITIES = ChordQuality.values();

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

    private record MatchResult(ChordQuality quality, int rootPc, boolean exact) {
    }

    public static Optional<DetectedChord> detect(
            Collection<Integer> midiNotes,
            AccidentalMode acc,
            NotationStyle not
    ) {
        MatchResult match = findBestMatch(midiNotes);
        if (match == null) {
            return Optional.empty();
        }
        AccidentalMode safeAcc = acc == null ? AccidentalMode.FLAT : acc;
        NotationStyle safeNot = not == null ? NotationStyle.BR : not;

        String symbol = match.quality().formatSymbol(match.rootPc(), safeAcc, safeNot);
        List<NextSuggestion> suggestions = buildSuggestions(match.rootPc(), match.quality(), safeAcc, safeNot);

        return Optional.of(new DetectedChord(
                symbol,
                match.quality().formula(),
                match.quality().vibe(),
                match.exact(),
                suggestions
        ));
    }

    /**
     * Identifies only the formatted chord symbol without constructing continuation suggestions.
     */
    public static Optional<String> detectSymbolOnly(
            Collection<Integer> midiNotes,
            AccidentalMode acc,
            NotationStyle not
    ) {
        MatchResult match = findBestMatch(midiNotes);
        if (match == null) {
            return Optional.empty();
        }
        AccidentalMode safeAcc = acc == null ? AccidentalMode.FLAT : acc;
        NotationStyle safeNot = not == null ? NotationStyle.BR : not;
        return Optional.of(match.quality().formatSymbol(match.rootPc(), safeAcc, safeNot));
    }

    private static MatchResult findBestMatch(Collection<Integer> midiNotes) {
        if (midiNotes == null || midiNotes.size() < 2) {
            return null;
        }

        int inputMask = 0;
        int bassMidi = Integer.MAX_VALUE;
        for (Integer midi : midiNotes) {
            if (midi == null) {
                continue;
            }
            int m = midi;
            if (m < 0 || m > 127) {
                continue;
            }
            inputMask |= (1 << NoteName.wrapPc(m));
            if (m < bassMidi) {
                bassMidi = m;
            }
        }
        int inputCount = Integer.bitCount(inputMask);
        if (inputCount < 2 || bassMidi == Integer.MAX_VALUE) {
            return null;
        }

        int bassPc = NoteName.wrapPc(bassMidi);

        ChordQuality bestQuality = null;
        int bestRoot = 0;
        boolean bestExact = false;
        double bestScore = -1.0;

        for (ChordQuality q : ALL_QUALITIES) {
            int qMask = q.pcMask();
            int qCount = q.pcCount();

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

        return bestQuality == null ? null : new MatchResult(bestQuality, bestRoot, bestExact);
    }

    private static List<NextSuggestion> buildSuggestions(
            int rootPc,
            ChordQuality q,
            AccidentalMode acc,
            NotationStyle not
    ) {
        return switch (q) {
            case DOM7, DOM13, SUS9, ALT_7SHARP9B13, DOM7_SHARP11 -> List.of(
                    suggestion("Resolução V -> I", rootPc, 5, ChordQuality.MAJ9, "I", acc, not),
                    suggestion("Resolução deceptiva V -> vi", rootPc, 2, ChordQuality.M9, "vi", acc, not),
                    suggestion("Substituto trítono bII7", rootPc, 6, ChordQuality.DOM7_SHARP11, "bII7", acc, not)
            );
            case M7, M9, M11, MIN, MIN_MAJ9 -> List.of(
                    suggestion("Dominante de preparação (IV -> V)", rootPc, 5, ChordQuality.DOM13, "V", acc, not),
                    suggestion("Repouso relativo maior", rootPc, 3, ChordQuality.MAJ9, "I", acc, not),
                    suggestion("Quarto grau suspenso / suave", rootPc, 10, ChordQuality.MAJ7, "IV", acc, not)
            );
            default -> List.of(
                    suggestion("Abertura luminosa para o IV", rootPc, 5, ChordQuality.MAJ7_SHARP11, "IV", acc, not),
                    suggestion("Passagem relativa ao vi", rootPc, 9, ChordQuality.M9, "vi", acc, not),
                    suggestion("Preparação no V suspenso", rootPc, 7, ChordQuality.SUS9, "V", acc, not)
            );
        };
    }

    private static NextSuggestion suggestion(
            String why,
            int detectedRootPc,
            int offset,
            ChordQuality q,
            String roman,
            AccidentalMode acc,
            NotationStyle not
    ) {
        // The numerals point at different local tonics, so roots are spelled from the detected chord.
        String rootName = NoteName.rootInKey(detectedRootPc, detectedRootPc + offset, acc);
        VoicedChord chord = VoicingEngine.applyVoicing(rootName, q, VoicingStyle.ABERTO, not, roman, null);
        return new NextSuggestion(why, chord);
    }

    private static int rotateMask12(int mask, int shift) {
        int s = NoteName.wrapPc(shift);
        return ((mask << s) | (mask >>> (12 - s))) & 0xFFF;
    }
}
