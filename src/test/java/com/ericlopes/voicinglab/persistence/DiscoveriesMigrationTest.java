package com.ericlopes.voicinglab.persistence;

import com.ericlopes.voicinglab.ShellHarness;
import com.ericlopes.voicinglab.theory.lessons.ChordKey;
import com.ericlopes.voicinglab.theory.lessons.ChordMastery;
import com.ericlopes.voicinglab.theory.lessons.MasteryProgress;
import com.ericlopes.voicinglab.theory.lessons.TrailQuality;
import com.ericlopes.voicinglab.ui.AppController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The trail progress of earlier versions, a plain list of chords played once, becomes partial credit. */
class DiscoveriesMigrationTest {

    @TempDir
    Path tempDir;

    private StateRepository repository;

    @BeforeEach
    void setUp() {
        repository = new StateRepository(tempDir.resolve("state.json"));
    }

    private AppController open() {
        return new AppController(repository, new ShellHarness.SilentAudio());
    }

    @Test
    void discoveredChordsAreWorthOneRecallAndAreNeverMastered() throws IOException {
        Files.writeString(repository.getPath(), """
                {"discoveredChords": {"0": ["maj", "maj9", "maj7/3", "unknown"], "10": ["7#9b13"], "C": ["min"]},
                 "chordMastery": {"0-maj9": {"memory": 2, "progression": 1, "exercises": 0},
                                  "10-alt": {"memory": 0, "progression": 0, "exercises": 1}}}
                """);
        try (AppController controller = open()) {
            ChordMastery mastery = controller.getChordMastery();
            assertEquals(new MasteryProgress(1, 0, 0), mastery.progress(new ChordKey(0, TrailQuality.MAJ)));
            assertEquals(new MasteryProgress(1, 0, 0), mastery.progress(new ChordKey(0, TrailQuality.INV3)));
            assertEquals(new MasteryProgress(2, 1, 0), mastery.progress(new ChordKey(0, TrailQuality.MAJ9)));
            assertEquals(new MasteryProgress(1, 0, 1), mastery.progress(new ChordKey(10, TrailQuality.ALT)));
            assertEquals(4, mastery.snapshot().size());
            assertEquals(0, mastery.masteredCount());
        }
        assertEquals(List.of("7#9b13"), repository.load().getDiscoveredChords().get("10"), "the old list is kept");
        assertTrue(repository.load().isDiscoveriesMigrated());
    }

    @Test
    void theCreditIsGivenOnlyOnce() throws IOException {
        Files.writeString(repository.getPath(), "{\"discoveredChords\": {\"2\": [\"m7\"]}}");
        try (AppController controller = open()) {
            assertEquals(1, controller.getChordMastery().snapshot().size());
            controller.getChordMastery().reset();
        }
        try (AppController controller = open()) {
            assertTrue(controller.getChordMastery().snapshot().isEmpty());
        }
    }

    @Test
    void everyTypeOfTheOldTrailHasASquareInTheMap() {
        for (TrailQuality quality : TrailQuality.values()) {
            assertEquals(quality, TrailQuality.fromChordQuality(quality.chordQuality()).orElseThrow());
        }
    }

    @Test
    void theVoicingPositionSurvivesARestart() {
        try (AppController controller = open()) {
            assertEquals("", controller.getVoicingLesson());
            controller.setVoicingPosition("m3-maj9", 2);
        }
        try (AppController controller = open()) {
            assertEquals("m3-maj9", controller.getVoicingLesson());
            assertEquals(2, controller.getVoicingChord());
        }
    }
}
