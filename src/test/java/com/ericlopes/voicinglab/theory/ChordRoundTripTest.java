package com.ericlopes.voicinglab.theory;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChordRoundTripTest {

    @Test
    void everySymbolParsesBackInEveryNotationRootAndMode() {
        List<String> failures = new ArrayList<>();
        List<String> roots = new ArrayList<>(List.of("Cb", "Fb", "E#", "B#", "Bbb", "F##"));
        roots.addAll(List.of(NoteName.FLAT_NAMES));
        roots.addAll(List.of(NoteName.SHARP_NAMES));
        for (String root : roots) {
            for (NotationStyle not : NotationStyle.values()) {
                for (ChordQuality q : ChordQuality.values()) {
                    String symbol = q.formatSymbol(root, not);
                    int pc = NoteName.parseNotePc(root);
                    boolean single = ChordParser.parseSingleChord(symbol)
                            .filter(p -> p.rootPc() == pc && p.quality() == q).isPresent();
                    List<ChordParser.ParsedChord> line = ChordParser.parseProgression(symbol + " | " + symbol);
                    if (!single || line.size() != 2 || line.get(1).quality() != q
                            || !ChordParser.matchesTypedAnswer(symbol, pc, q)) {
                        failures.add(not + " " + symbol);
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), failures.toString());
    }

    @Test
    void openVoicingsAreDetectedAsThemselves() {
        assertDetected(VoicingStyle.ABERTO);
    }

    @Test
    void closedVoicingsAreDetectedAsThemselves() {
        assertDetected(VoicingStyle.FECHADO);
    }

    private static void assertDetected(VoicingStyle style) {
        List<String> failures = new ArrayList<>();
        for (int root = 0; root < 12; root++) {
            for (ChordQuality q : ChordQuality.values()) {
                VoicedChord chord = VoicingEngine.applyVoicing(
                        root, q, style, AccidentalMode.FLAT, NotationStyle.BR, "", null);
                List<Integer> midis = chord.tones().stream().map(ChordTone::midi).toList();
                ChordDetector.DetectedChord found = ChordDetector.detect(
                        midis, AccidentalMode.FLAT, NotationStyle.BR).orElseThrow();
                if (!found.symbol().equals(chord.symbol()) || !found.exact()) {
                    failures.add(chord.symbol() + " read as " + found.symbol() + " exact=" + found.exact());
                }
            }
        }
        assertEquals(List.of(), failures);
    }
}
