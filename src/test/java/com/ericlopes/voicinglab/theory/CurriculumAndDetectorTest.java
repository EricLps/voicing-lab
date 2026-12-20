package com.ericlopes.voicinglab.theory;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CurriculumAndDetectorTest {

    @Test
    void curriculumCountsAndNonEmptyFieldsMatchSpecification() {
        List<CurriculumCatalog.LessonModule> modules = CurriculumCatalog.lessonModules();
        assertEquals(10, modules.size());

        int totalChords = 0;
        for (CurriculumCatalog.LessonModule m : modules) {
            assertFalse(m.id().isBlank());
            assertFalse(m.title().isBlank());
            assertFalse(m.diff().isBlank());
            assertFalse(m.subtitle().isBlank());
            assertEquals(4, m.chords().size(), "Each lesson module should have 4 chords: " + m.id());
            for (CurriculumCatalog.LessonChord lc : m.chords()) {
                assertNotNull(lc.quality());
                assertFalse(lc.roman().isBlank());
                assertFalse(lc.why().isBlank());
                assertFalse(lc.hands().isBlank());
                assertFalse(lc.where().isBlank());
                totalChords++;
            }
        }
        assertEquals(40, totalChords);

        assertEquals(8, CurriculumCatalog.progressions().size());
        assertEquals(8, CurriculumCatalog.vlPairs().size());
        assertEquals(6, CurriculumCatalog.arpeggioPatterns().size());
        assertEquals(5, CurriculumCatalog.reharmTemplates().size());
        assertEquals(3, CurriculumCatalog.harmonicSections().size());
    }

    @Test
    void trailTiersFormExactBijectionWithAll18ChordQualities() {
        List<CurriculumCatalog.TrailTier> tiers = CurriculumCatalog.trailTiers();
        assertEquals(3, tiers.size());

        Set<ChordQuality> seen = EnumSet.noneOf(ChordQuality.class);
        int total = 0;
        for (CurriculumCatalog.TrailTier tier : tiers) {
            assertEquals(6, tier.qualities().size());
            for (ChordQuality q : tier.qualities()) {
                assertTrue(seen.add(q), "Duplicate quality in trail tiers: " + q);
                total++;
            }
        }
        assertEquals(18, total);
        assertEquals(EnumSet.allOf(ChordQuality.class), seen);
    }

    @Test
    void noteNameAndFormatChordPartsHandleInternalSlashesAndBassSlashes() {
        assertEquals("C", NoteName.format(0, AccidentalMode.FLAT));
        assertEquals("Db", NoteName.format(1, AccidentalMode.FLAT));
        assertEquals("C#", NoteName.format(1, AccidentalMode.SHARP));
        assertEquals("C4", NoteName.midiToLabel(60, AccidentalMode.FLAT));
        assertEquals("E3", NoteName.midiToLabel(52, AccidentalMode.FLAT));

        assertEquals(11, NoteName.parseNotePc("Cb"));
        assertEquals(4, NoteName.parseNotePc("Fb"));
        assertEquals(5, NoteName.parseNotePc("E#"));
        assertEquals(0, NoteName.parseNotePc("B#"));
        assertEquals(1, NoteName.parseNotePc("db"));
        assertEquals(-1, NoteName.parseNotePc("H"));
        assertEquals(-1, NoteName.parseNotePc(""));
        assertEquals(-1, NoteName.parseNotePc(null));

        assertTrue(NoteName.isBlack(61));
        assertFalse(NoteName.isBlack(60));

        NoteName.ChordSymbolParts p1 = NoteName.formatChordParts("C6/9");
        assertEquals("C", p1.root());
        assertEquals("6/9", p1.quality());
        assertEquals("", p1.bass());

        NoteName.ChordSymbolParts p2 = NoteName.formatChordParts("A7(#9/b13)");
        assertEquals("A", p2.root());
        assertEquals("7(#9/b13)", p2.quality());
        assertEquals("", p2.bass());

        NoteName.ChordSymbolParts p3 = NoteName.formatChordParts("C7M/E");
        assertEquals("C", p3.root());
        assertEquals("7M", p3.quality());
        assertEquals("E", p3.bass());

        NoteName.ChordSymbolParts p4 = NoteName.formatChordParts("F#m7(9)/C#");
        assertEquals("F#", p4.root());
        assertEquals("m7(9)", p4.quality());
        assertEquals("C#", p4.bass());

        NoteName.ChordSymbolParts p5 = NoteName.formatChordParts("C6/9/G");
        assertEquals("C", p5.root());
        assertEquals("6/9", p5.quality());
        assertEquals("G", p5.bass());
    }

    @Test
    void chordDetectorRecognizesExactChordAndReturnsThreeSuggestions() {
        VoicedChord cMaj9 = VoicingEngine.applyVoicing(
                0, ChordQuality.MAJ9, VoicingStyle.ABERTO, AccidentalMode.FLAT, NotationStyle.BR, "I", null
        );
        Optional<ChordDetector.DetectedChord> detected = ChordDetector.detect(
                Arrays.stream(cMaj9.midiNotes()).boxed().toList(),
                AccidentalMode.FLAT,
                NotationStyle.BR
        );
        assertTrue(detected.isPresent());
        assertEquals("C7M(9)", detected.get().symbol());
        assertTrue(detected.get().exact());
        assertEquals(3, detected.get().suggestions().size());

        VoicedChord cMaj7Over3 = VoicingEngine.applyVoicing(
                0, ChordQuality.MAJ7_OVER_3, VoicingStyle.ABERTO, AccidentalMode.FLAT, NotationStyle.BR, "I/3", null
        );
        Optional<ChordDetector.DetectedChord> inv = ChordDetector.detect(
                Arrays.stream(cMaj7Over3.midiNotes()).boxed().toList(),
                AccidentalMode.FLAT,
                NotationStyle.BR
        );
        assertTrue(inv.isPresent());
        assertEquals("C7M/E", inv.get().symbol());
        assertTrue(inv.get().exact());

        assertTrue(ChordDetector.detect(List.of(60), AccidentalMode.FLAT, NotationStyle.BR).isEmpty());
        assertTrue(ChordDetector.detect(List.of(), AccidentalMode.FLAT, NotationStyle.BR).isEmpty());
    }

    @Test
    void earChallengeGeneratorAndHelperMethodsWork() {
        Random rng = new Random(42L);
        CurriculumCatalog.EarChallenge notes = CurriculumCatalog.generateEarChallenge("notes", 0, AccidentalMode.FLAT, NotationStyle.BR, rng);
        assertEquals("notes", notes.mode());
        assertEquals(1, notes.chord().midiNotes().length);

        CurriculumCatalog.EarChallenge basic = CurriculumCatalog.generateEarChallenge("basic", 0, AccidentalMode.FLAT, NotationStyle.BR, rng);
        assertEquals(4, basic.options().size());
        assertTrue(basic.options().contains(basic.quality()));

        CurriculumCatalog.EarChallenge lush = CurriculumCatalog.generateEarChallenge("lush", 5, AccidentalMode.FLAT, NotationStyle.BR, rng);
        assertEquals(4, lush.options().size());
        assertTrue(lush.options().contains(lush.quality()));

        assertEquals(HarmonicFunction.DOMINANT, CurriculumCatalog.detectHarmonicFunction(7, ChordQuality.DOM7));
        assertEquals(HarmonicFunction.SUBDOMINANT, CurriculumCatalog.detectHarmonicFunction(5, ChordQuality.MAJ7));
        assertEquals(HarmonicFunction.TONIC, CurriculumCatalog.detectHarmonicFunction(0, ChordQuality.MAJ9));
        assertFalse(CurriculumCatalog.filteredLushQualities("Jazz").isEmpty());
        assertNotEquals("", CurriculumCatalog.suggestArpPatternForBuilder(ChordQuality.MAJ9).id());
        assertFalse(CurriculumCatalog.suggestPassingIdeasForBuilder(0, ChordQuality.MAJ7, 5, ChordQuality.MAJ7, 0).isEmpty());
    }

    @Test
    void modeIdMetadataAndChordQualityLookupAreComplete() {
        assertEquals(10, ModeId.values().length);
        for (ModeId mode : ModeId.values()) {
            assertFalse(mode.label().isBlank());
            assertTrue(mode.group() == 1 || mode.group() == 2);
            assertFalse(mode.guideGoal().isBlank());
            assertFalse(mode.guideSteps().isEmpty());
            assertFalse(mode.guideTip().isBlank());
        }

        for (ChordQuality q : ChordQuality.values()) {
            assertEquals(q, ChordQuality.fromKey(q.key()).orElseThrow());
        }
        assertTrue(ChordQuality.fromKey("nonexistent").isEmpty());
    }
}
