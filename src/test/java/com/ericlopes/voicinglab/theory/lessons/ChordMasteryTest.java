package com.ericlopes.voicinglab.theory.lessons;

import com.ericlopes.voicinglab.theory.NotationStyle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChordMasteryTest {

    private static final ChordKey C7M = new ChordKey(0, TrailQuality.MAJ7);
    private static final ChordKey DM7 = new ChordKey(2, TrailQuality.M7);

    private long now;
    private ChordMastery mastery;
    private TrailSession trail;

    @BeforeEach
    void setUp() {
        mastery = new ChordMastery();
        trail = new TrailSession(mastery, () -> now);
    }

    private void playCurrent() {
        now += 1000;
        for (LessonTone tone : trail.currentChord().tones()) {
            trail.playNote(tone.midi());
        }
    }

    @Test
    void trailQualitiesAgreeWithTheVoicingEngine() {
        assertEquals(18, TrailQuality.values().length);
        for (TrailQuality quality : TrailQuality.values()) {
            Set<Integer> engine = new TreeSet<>();
            for (int offset : quality.chordQuality().uniquePitchClassOffsets()) {
                engine.add(offset);
            }
            Set<Integer> here = new TreeSet<>();
            new ChordKey(0, quality).tones().forEach(t -> here.add(t.pc()));
            assertEquals(engine, here, quality.key());
            assertEquals(quality.label().equals("maior") ? "" : quality.label(),
                    quality.chordQuality().suffix(NotationStyle.BR));
        }
    }

    @Test
    void all216ChordsCanBeMasteredByPlaying() {
        int mastered = 0;
        for (int root = 0; root < 12; root++) {
            for (TrailQuality quality : TrailQuality.values()) {
                ChordKey key = new ChordKey(root, quality);
                ChordKey other = new ChordKey((root + 1) % 12, quality);
                List<ChordKey> context = ChordMastery.context(key);
                assertEquals(3, context.size());
                assertEquals(key, context.get(ChordMastery.contextIndex(key)));
                for (int i = 1; i <= 3; i++) {
                    mastery.notePeek(other);
                    trail.select(key);
                    playCurrent();
                    assertEquals(i, mastery.progress(key).memory(), key.symbol());
                }
                for (int i = 1; i <= 2; i++) {
                    trail.setProgressionMode(true);
                    playCurrent();
                    playCurrent();
                    assertFalse(trail.isDone());
                    playCurrent();
                    assertTrue(trail.isDone(), key.symbol());
                    assertEquals(i, mastery.progress(key).progression());
                }
                assertFalse(mastery.isMastered(key));
                assertEquals("5 de 6 etapas", trail.progressText());
                mastery.recordExercise(List.of(key));
                assertTrue(mastery.isMastered(key));
                assertEquals("Dominado", trail.progressText());
                assertEquals(++mastered, mastery.masteredCount());
            }
        }
        assertEquals(216, mastered);
    }

    @Test
    void aRepeatCountsOnlyAfterAnotherChord() {
        assertEquals("Certo, de memória 1 de 3. Ele volta daqui a pouco.",
                mastery.recordMemory(C7M, false).message());
        ChordMastery.Result repeated = mastery.recordMemory(C7M, false);
        assertFalse(repeated.counted());
        assertEquals("Certo. Para contar de novo, monte outro acorde antes e volte.", repeated.message());
        mastery.recordMemory(DM7, false);
        assertTrue(mastery.recordMemory(C7M, false).counted());
        mastery.recordMemory(DM7, false);
        assertEquals("Certo, de memória 3 de 3.", mastery.recordMemory(C7M, false).message());
        mastery.recordMemory(DM7, false);
        assertEquals("Certo. A parte de memória já está completa.", mastery.recordMemory(C7M, false).message());
        assertEquals(new MasteryProgress(3, 0, 0), mastery.progress(C7M));
    }

    @Test
    void seeingTheNotesDoesNotCount() {
        trail.select(C7M);
        trail.toggleNotes();
        assertTrue(trail.areNotesVisible());
        trail.toggleNotes();
        playCurrent();
        assertEquals("Certo, mas com as notas à mostra. Não conta desta vez.", trail.message());
        trail.restart();
        playCurrent();
        assertEquals(0, mastery.progress(C7M).memory());
        trail.select(DM7);
        playCurrent();
        trail.select(C7M);
        playCurrent();
        assertEquals(1, mastery.progress(C7M).memory());
    }

    @Test
    void peekingInAProgressionOnlyMattersOnThePractisedChord() {
        trail.select(C7M);
        trail.setProgressionMode(true);
        assertTrue(trail.isGuided());
        assertEquals("Toque Dm7, as notas estão indicadas.", trail.message());
        trail.toggleNotes();
        playCurrent();
        assertFalse(trail.isNotesShown());
        playCurrent();
        assertFalse(trail.isGuided());
        assertFalse(trail.areNotesVisible());
        assertEquals("Agora C7M, de memória.", trail.message());
        playCurrent();
        assertEquals("Passagem completa. Conta 1 de 2.", trail.message());
        assertEquals("Tocar de novo", trail.nextLabel());
        trail.next();
        playCurrent();
        playCurrent();
        trail.toggleNotes();
        playCurrent();
        assertEquals("Passagem completa, mas com as notas à mostra. Refaça sem ver para contar.", trail.message());
        assertEquals(1, mastery.progress(C7M).progression());
    }

    @Test
    void aFinishedChordIgnoresFurtherNotesAndEchoesAreFiltered() {
        trail.select(DM7);
        trail.setProgressionMode(true);
        playCurrent();
        assertEquals(1, trail.stepIndex());
        assertEquals(NoteResult.IGNORED, trail.playNote(trail.chords().get(0).tones().get(0).midi() + 12));
        playCurrent();
        playCurrent();
        assertEquals(1, mastery.progress(DM7).progression());
        assertEquals(NoteResult.IGNORED, trail.playNote(48));
        assertEquals(1, mastery.progress(DM7).progression());
    }

    @Test
    void commonTonesPlayedAgainRightAwayCountForTheNextChord() {
        long[] now = {0};
        TrailSession quick = new TrailSession(new ChordMastery(), () -> now[0]);
        quick.select(DM7);
        quick.setProgressionMode(true);
        for (int i = 0; i < 3; i++) {
            for (LessonTone tone : quick.currentChord().tones()) {
                quick.playNote(tone.midi());
            }
            now[0] += 200;
        }
        assertTrue(quick.isDone(), quick.message());
    }

    @Test
    void theInversionNeedsItsThirdInTheBass() {
        trail.select(new ChordKey(0, TrailQuality.INV3));
        assertEquals("C7M/E", trail.selected().symbol());
        for (int note : new int[]{48, 52, 55, 59}) {
            trail.playNote(note);
        }
        assertEquals("4 de 4 notas certas. A terça precisa ser a mais grave.", trail.message());
        trail.playNote(48);
        assertEquals(NoteResult.COMPLETED, trail.playNote(60));
    }

    @Test
    void aRecalledChordComesBackThreeTurnsLater() {
        ChordKey first = new ChordKey(0, TrailQuality.MAJ);
        mastery.recordMemory(first, false);
        ChordKey second = mastery.next(first);
        assertEquals(new ChordKey(0, TrailQuality.MIN), second);
        ChordKey third = mastery.next(second);
        assertEquals(new ChordKey(0, TrailQuality.DOM7), third);
        assertEquals(first, mastery.next(third));
    }

    @Test
    void followingTheSuggestionsCompletesEveryRecall() {
        ChordKey current = new ChordKey(0, TrailQuality.MAJ);
        Set<ChordKey> seen = new HashSet<>();
        int turns = 0;
        while (mastery.snapshot().values().stream().filter(p -> p.memory() == 3).count() < 216) {
            assertTrue(++turns < 2000, "suggestions got stuck");
            mastery.recordMemory(current, false);
            seen.add(current);
            ChordKey next = mastery.next(current);
            assertNotEquals(current, next);
            current = next;
        }
        assertEquals(216, seen.size());
        assertNotEquals(current, mastery.next(current));
    }

    @Test
    void snapshotsRestoreAndIgnoreUnknownChords() {
        mastery.recordMemory(C7M, false);
        mastery.recordExercise(List.of(C7M, DM7));
        ChordMastery restored = new ChordMastery(mastery.snapshot(), () -> { });
        assertEquals(mastery.snapshot(), restored.snapshot());
        ChordMastery hostile = new ChordMastery(Map.of("12-maj", new MasteryProgress(3, 2, 1),
                "0-nope", new MasteryProgress(3, 2, 1), "", MasteryProgress.NONE,
                "1-maj", new MasteryProgress(99, -4, 7)), () -> { });
        assertEquals(Map.of("1-maj", new MasteryProgress(3, 0, 1)), hostile.snapshot());
        hostile.reset();
        assertTrue(hostile.snapshot().isEmpty());
    }

    @Test
    void onlyRealChangesAreReported() {
        int[] changes = {0};
        ChordMastery observed = new ChordMastery(Map.of(), () -> changes[0]++);
        observed.recordMemory(C7M, false);
        observed.recordMemory(C7M, false);
        observed.recordMemory(C7M, true);
        observed.recordProgression(C7M, true);
        assertEquals(1, changes[0]);
        observed.recordExercise(List.of(C7M));
        observed.recordExercise(List.of(C7M));
        assertEquals(2, changes[0]);
    }
}
