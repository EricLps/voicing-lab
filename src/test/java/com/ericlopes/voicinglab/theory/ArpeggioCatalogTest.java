package com.ericlopes.voicinglab.theory;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArpeggioCatalogTest {

    /** Approved data: name|bpm|beats|category|styles|tone, hand, finger and start of every step. */
    private static final List<String> APPROVED = List.of(
            "Worship Flow|70|4|4|Worship|0l5@0.0 1l1@0.5 2r1@1.0 3r2@1.5 4r5@2.0 3r2@2.5 2r1@3.0 1l1@3.5",
            "Neo-Soul Roll|76|4|2|Neo-Soul|0l5@0.0 1l2@0.25 2r1@0.5 3r2@0.75 4r5@1.0 3r2@2.5 4r5@3.0 2r1@3.5",
            "Ballad Wave|66|4|1|Balada|0l5@0.0 2r1@0.5 1l1@1.0 3r2@1.5 4r5@2.0 3r2@2.5 2r1@3.0 3r2@3.5",
            "Pop Bounce|96|4|2|Pop|0l5@0.0 2r1@0.5 4r5@1.0 1l1@1.5 3r2@2.0 2r1@2.5 4r5@3.0 3r2@3.5",
            "Lo-Fi Broken|74|4|2|Lo-Fi|0l5@0.0 3r2@0.75 1l1@1.5 4r5@2.0 2r1@2.75 3r2@3.5",
            "Escada de Passagem|80|4|4|Gospel|0l5@0.0 1l1@0.5 2r1@1.0 3r2@1.5 4r5@2.0 2r1@3.0 4r5@3.5",
            "Ondas em semicolcheias|64|4|1|Balada|0l5@0.0 1l1@0.25 2r1@0.5 3r2@0.75 4r5@1.0 3r2@1.25 2r1@1.5 1l1@1.75 0l5@2.0 1l1@2.25 2r1@2.5 3r2@2.75 4r5@3.0 3r2@3.25 2r1@3.5 1l1@3.75",
            "Baixo e bloco|72|4|1|Balada,Pop|0l5@0.0 2r1@1.0 3r2@1.0 4r5@1.0 1l1@2.0 2r1@3.0 3r2@3.0 4r5@3.0",
            "Doze por oito|58|4|1|Balada,Blues|0l5@0.0 1l1@0.3333 2r1@0.6667 3r2@1.0 4r5@1.3333 3r2@1.6667 0l5@2.0 1l1@2.3333 2r1@2.6667 3r2@3.0 4r5@3.3333 3r2@3.6667",
            "Rolado com resposta|74|4|2|Neo-Soul,Lo-Fi|0l5@0.0 1l1@0.125 2r1@0.25 3r2@0.375 4r5@0.5 2r1@2.5 3r2@2.5 4r5@2.5 3r2@3.5",
            "Contratempo|92|4|2|Pop,Neo-Soul|0l5@0.0 2r1@0.5 3r2@0.5 4r5@0.5 2r1@1.5 3r2@1.5 4r5@1.5 1l1@2.0 2r1@2.5 3r2@2.5 4r5@2.5 2r1@3.5 3r2@3.5 4r5@3.5",
            "Semicolcheia quebrada|84|4|2|Lo-Fi,Neo-Soul,Jazz|0l5@0.0 2r1@0.75 3r2@1.0 4r5@1.0 1l1@1.75 2r1@2.5 3r2@2.5 4r5@2.5 3r2@3.25 4r5@3.5",
            "Bossa simples|100|4|3|Bossa,MPB,Jazz|0l5@0.0 2r1@0.5 3r2@0.5 4r5@0.5 1l1@1.5 2r1@1.5 3r2@1.5 4r5@1.5 1l1@2.0 2r1@3.0 3r2@3.0 4r5@3.0 0l5@3.5",
            "Samba-canção|76|4|3|MPB,Bossa|0l5@0.0 2r1@0.5 3r2@1.0 4r5@1.0 2r1@1.5 1l1@2.0 2r1@2.5 3r2@3.0 4r5@3.0 2r1@3.5",
            "Choro corrido|80|4|3|MPB|0l5@0.0 2r1@0.25 3r2@0.5 4r5@0.75 3r2@1.0 2r1@1.25 3r2@1.5 4r5@1.75 1l1@2.0 2r1@2.25 3r2@2.5 4r5@2.75 3r2@3.0 2r1@3.25 3r2@3.5 4r5@3.75",
            "Baião|96|4|3|MPB|0l5@0.0 1l1@0.75 2r1@1.5 3r2@1.5 4r5@1.5 0l5@2.0 1l1@2.75 2r1@3.5 3r2@3.5 4r5@3.5",
            "Acorde que abre|66|4|4|Worship|0l5@0.0 1l1@0.0 2r1@1.0 3r2@2.0 4r5@3.0",
            "Pergunta e resposta|78|4|4|Gospel,Worship|0l5@0.0 2r1@0.0 3r2@0.0 4r5@0.0 1l1@1.0 2r1@1.5 3r2@2.0 4r5@2.0 2r1@3.0 4r5@3.5",
            "Baixo de Alberti|96|4|5|Balada,Trilha|0l5@0.0 2r1@0.0 4r5@0.5 3r2@1.0 4r5@1.5 1l1@2.0 2r1@2.0 4r5@2.5 3r2@3.0 4r5@3.5",
            "Prelúdio|66|4|5|Trilha,Balada|0l5@0.0 1l1@0.25 2r1@0.5 3r2@0.75 4r5@1.0 2r1@1.25 3r2@1.5 4r5@1.75 0l5@2.0 1l1@2.25 2r1@2.5 3r2@2.75 4r5@3.0 2r1@3.25 3r2@3.5 4r5@3.75",
            "Valsa|108|3|5|Trilha,MPB,Jazz|0l5@0.0 2r1@1.0 3r2@1.0 4r5@1.0 2r1@2.0 3r2@2.0 4r5@2.0",
            "Noturno|56|4|5|Trilha,Balada|0l5@0.0 4r5@0.0 1l1@0.3333 2r1@0.6667 3r2@1.0 2r1@1.3333 1l1@1.6667 0l5@2.0 4r5@2.0 1l1@2.3333 2r1@2.6667 3r2@3.0 2r1@3.3333 1l1@3.6667",
            "Mãos alternadas|72|4|6|Jazz|0l5@0.0 4r5@0.25 1l1@0.5 3r2@0.75 0l5@1.0 2r1@1.25 1l1@1.5 3r2@1.75 0l5@2.0 4r5@2.25 1l1@2.5 3r2@2.75 0l5@3.0 2r1@3.25 1l1@3.5 3r2@3.75",
            "Grupos de três|70|4|6|Jazz,Neo-Soul|0l5@0.0 2r1@0.0 3r2@0.25 4r5@0.5 2r1@0.75 1l1@1.0 3r2@1.0 4r5@1.25 2r1@1.5 3r2@1.75 0l5@2.0 4r5@2.0 2r1@2.25 3r2@2.5 4r5@2.75 1l1@3.0 2r1@3.0 3r2@3.25 4r5@3.5 2r1@3.75",
            "Oitava no baixo|80|4|6|Pop,Worship|0l5@0.0 1l2@0.5 5l1@1.0 2r1@1.5 3r2@2.0 4r5@2.5 3r2@3.0 2r1@3.5",
            "Descida em cascata|76|4|6|Jazz,Trilha|4r5@0.0 3r2@0.5 2r1@1.0 1l1@1.5 0l5@2.0 4r5@2.5 3r2@3.0 2r1@3.5"
    );

    private static String describe(ArpeggioCatalog.Pattern p) {
        return p.name() + "|" + p.bpm() + "|" + p.beats() + "|" + (p.category().ordinal() + 1) + "|"
                + String.join(",", p.styles()) + "|" + p.steps().stream()
                .map(s -> s.toneIndex() + (s.hand() == Hand.LH ? "l" : "r") + s.finger() + "@" + s.start())
                .collect(Collectors.joining(" "));
    }

    private static VoicedChord chord(int root, ChordQuality q, VoicingStyle style) {
        return VoicingEngine.applyVoicing(root, q, style, AccidentalMode.FLAT, NotationStyle.BR, "", null);
    }

    private static List<List<Integer>> tones(ArpeggioCatalog.Pattern p, ArpeggioCatalog.Variation v) {
        return ArpeggioCatalog.group(ArpeggioCatalog.steps(p, v)).stream()
                .map(g -> g.stream().map(ArpeggioCatalog.Step::toneIndex).toList()).toList();
    }

    @Test
    void catalogueMatchesTheApprovedPatterns() {
        assertEquals(26, ArpeggioCatalog.patterns().size());
        assertEquals(APPROVED, ArpeggioCatalog.patterns().stream().map(ArpeggioCatalogTest::describe).toList());
        assertEquals(26, ArpeggioCatalog.patterns().stream().map(ArpeggioCatalog.Pattern::id).distinct().count());
    }

    @Test
    void firstSixStayEquivalentToTheCurriculumPatterns() {
        List<CurriculumCatalog.ArpeggioPattern> core = CurriculumCatalog.arpeggioPatterns();
        for (int i = 0; i < core.size(); i++) {
            CurriculumCatalog.ArpeggioPattern expected = core.get(i);
            ArpeggioCatalog.Pattern actual = ArpeggioCatalog.patterns().get(i);
            assertEquals(expected.id(), actual.id());
            assertEquals(expected.name(), actual.name());
            assertEquals(expected.style(), actual.style());
            assertEquals(expected.bpm(), actual.bpm());
            assertEquals(expected.desc(), actual.desc());
            List<ArpeggioCatalog.PlayedNote> bar = ArpeggioCatalog.play(
                    actual, ArpeggioCatalog.Variation.ORIGINAL, chord(0, ChordQuality.MAJ9, VoicingStyle.ABERTO));
            assertEquals(expected.steps().size(), bar.size());
            for (int s = 0; s < bar.size(); s++) {
                CurriculumCatalog.ArpStep step = expected.steps().get(s);
                assertEquals(step.beatOffset(), bar.get(s).start());
                assertEquals(step.durationUnits() * 0.5, bar.get(s).duration(), 1e-9, expected.id() + " step " + s);
                assertEquals(step.finger(), bar.get(s).finger());
                assertEquals(step.hand(), bar.get(s).hand());
            }
        }
    }

    @Test
    void everyPatternIsPlayableOnEveryChordKeyStyleAndVariation() {
        for (ArpeggioCatalog.Pattern p : ArpeggioCatalog.patterns()) {
            for (ArpeggioCatalog.Variation v : ArpeggioCatalog.Variation.values()) {
                for (VoicingStyle style : VoicingStyle.values()) {
                    for (ChordQuality q : ChordQuality.values()) {
                        for (int root = 0; root < 12; root++) {
                            VoicedChord c = chord(root, q, style);
                            assertPlayable(p, ArpeggioCatalog.play(p, v, c), c,
                                    p.id() + " " + v + " " + style + " " + c.symbol());
                        }
                    }
                }
            }
        }
    }

    private static void assertPlayable(
            ArpeggioCatalog.Pattern p, List<ArpeggioCatalog.PlayedNote> bar, VoicedChord chord, String ctx
    ) {
        assertFalse(bar.isEmpty() && chord.tones().size() == 5, ctx);
        Set<Integer> pcs = new HashSet<>();
        for (int pc : chord.pitchClasses()) {
            pcs.add(pc);
        }
        for (int i = 0; i < bar.size(); i++) {
            ArpeggioCatalog.PlayedNote n = bar.get(i);
            int midi = n.tone().midi();
            assertTrue(midi >= NoteName.PIANO_MIN && midi <= NoteName.PIANO_MAX, ctx + " midi " + midi);
            assertTrue(pcs.contains(NoteName.wrapPc(midi)), ctx + " foreign note " + midi);
            assertTrue(n.finger() >= 1 && n.finger() <= 5, ctx + " finger " + n.finger());
            assertTrue(n.start() >= 0 && n.start() < p.beats(), ctx + " start " + n.start());
            assertTrue(n.duration() > 0 && n.end() <= p.beats() + 1e-9, ctx + " duration " + n.duration());
            for (ArpeggioCatalog.PlayedNote other : bar.subList(i + 1, bar.size())) {
                assertTrue(other.start() >= n.start(), ctx + " order");
                boolean overlap = other.start() < n.end() - 1e-9;
                assertFalse(overlap && other.hand() == n.hand() && other.finger() == n.finger(),
                        ctx + " finger " + n.finger() + " busy at " + other.start());
                assertFalse(overlap && other.tone().midi() == midi, ctx + " key held twice " + midi);
            }
        }
    }

    @Test
    void variationsFollowTheApprovedRules() {
        ArpeggioCatalog.Pattern block = ArpeggioCatalog.byId("baixo-e-bloco").orElseThrow();
        assertEquals(List.of(List.of(0), List.of(2, 3, 4), List.of(1), List.of(2, 3, 4)),
                tones(block, ArpeggioCatalog.Variation.ORIGINAL));
        assertEquals(List.of(List.of(2, 3, 4), List.of(1), List.of(2, 3, 4), List.of(0)),
                tones(block, ArpeggioCatalog.Variation.AO_CONTRARIO));
        assertEquals(List.of(List.of(0), List.of(1)), tones(block, ArpeggioCatalog.Variation.MAIS_ESPACO));
        assertEquals(List.of(List.of(0), List.of(1)), tones(block, ArpeggioCatalog.Variation.SO_ESQUERDA));
        assertEquals(List.of(List.of(2, 3, 4), List.of(2, 3, 4)),
                tones(block, ArpeggioCatalog.Variation.SO_DIREITA));
        assertEquals(List.of("Original", "Ao contrário", "Mais espaço", "Só esquerda", "Só direita"),
                java.util.Arrays.stream(ArpeggioCatalog.Variation.values())
                        .map(ArpeggioCatalog.Variation::label).toList());
    }

    @Test
    void octaveBassFallsBackToTheBassWhenTheRightHandIsInTheWay() {
        ArpeggioCatalog.Step octave = new ArpeggioCatalog.Step(ArpeggioCatalog.OCTAVE_TONE, Hand.LH, 1, 0, 1);
        ArpeggioCatalog.PlayedNote free = ArpeggioCatalog.hits(
                chord(0, ChordQuality.MAJ7, VoicingStyle.ABERTO), List.of(octave)).getFirst();
        assertEquals("C4", free.tone().fullName());
        assertEquals(1, free.finger());
        ArpeggioCatalog.PlayedNote blocked = ArpeggioCatalog.hits(
                chord(0, ChordQuality.MAJ, VoicingStyle.FECHADO), List.of(octave)).getFirst();
        assertEquals("C4", blocked.tone().fullName());
        assertEquals(5, blocked.finger());
    }

    @Test
    void patternsFitChordsThatShareAStyle() {
        ArpeggioCatalog.Pattern bossa = ArpeggioCatalog.byId("bossa-simples").orElseThrow();
        assertTrue(ArpeggioCatalog.fits(bossa, ChordQuality.SIX_NINE));
        assertFalse(ArpeggioCatalog.fits(bossa, ChordQuality.SUS2));
        for (ChordQuality q : ChordQuality.values()) {
            assertFalse(ArpeggioCatalog.fitting(q).isEmpty(), q.key());
        }
        int total = 0;
        for (ArpeggioCatalog.Category c : ArpeggioCatalog.Category.values()) {
            total += ArpeggioCatalog.inCategory(c).size();
        }
        assertEquals(26, total);
        assertEquals(26, ArpeggioCatalog.inCategory(null).size());
    }

    @Test
    void recordsAreImmutable() {
        assertThrows(UnsupportedOperationException.class, () -> ArpeggioCatalog.patterns().clear());
        assertThrows(UnsupportedOperationException.class,
                () -> ArpeggioCatalog.patterns().get(0).steps().clear());
    }
}
