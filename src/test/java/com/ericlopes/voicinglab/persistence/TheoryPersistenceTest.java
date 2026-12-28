package com.ericlopes.voicinglab.persistence;

import com.ericlopes.voicinglab.audio.StudioSynthEngine;
import com.ericlopes.voicinglab.theory.lessons.ChordKey;
import com.ericlopes.voicinglab.theory.lessons.LessonCatalog;
import com.ericlopes.voicinglab.theory.lessons.MasteryProgress;
import com.ericlopes.voicinglab.theory.lessons.TrailQuality;
import com.ericlopes.voicinglab.ui.AppController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TheoryPersistenceTest {

    @TempDir
    Path tempDir;

    private Path file;
    private StateRepository repository;

    @BeforeEach
    void setUp() {
        file = tempDir.resolve("state.json");
        repository = new StateRepository(file);
    }

    private AppState load(String json) throws IOException {
        Files.writeString(file, json);
        return repository.load();
    }

    @Test
    void roundTripKeepsEveryNewField() throws IOException {
        AppState state = new AppState();
        state.setCompletedLessons(List.of("space-breath"));
        state.setCompletedTheoryLessons(List.of("t1", "t2"));
        state.setSolvedChallenges(List.of("t1-0", "t2-4"));
        state.setTheoryFreeMode(true);
        Map<String, SavedMastery> mastery = new LinkedHashMap<>();
        for (int root = 0; root < 12; root++) {
            for (TrailQuality quality : TrailQuality.values()) {
                mastery.put(new ChordKey(root, quality).id(), new SavedMastery(3, 1, 1));
            }
        }
        state.setChordMastery(mastery);
        state.setLastScreens(Map.of("teoria", "exercicios"));
        state.setFontId("manrope");
        state.setButtonShape("PILL");
        repository.save(state);

        AppState loaded = repository.load();
        assertEquals(List.of("space-breath"), loaded.getCompletedLessons());
        assertEquals(List.of("t1", "t2"), loaded.getCompletedTheoryLessons());
        assertEquals(List.of("t1-0", "t2-4"), loaded.getSolvedChallenges());
        assertTrue(loaded.isTheoryFreeMode());
        assertEquals(mastery, loaded.getChordMastery());
        assertEquals(216, loaded.getChordMastery().size());
        assertEquals(Map.of("teoria", "exercicios"), loaded.getLastScreens());
        assertEquals("manrope", loaded.getFontId());
        assertEquals("PILL", loaded.getButtonShape());
    }

    @Test
    void filesFromOlderVersionsLoadWithDefaults() throws IOException {
        AppState state = load("{\"schemaVersion\":1,\"keyPc\":7,\"completedLessons\":[\"a\",\"b\"]}");
        assertEquals(7, state.getKeyPc());
        assertEquals(List.of("a", "b"), state.getCompletedLessons());
        assertTrue(state.getCompletedTheoryLessons().isEmpty());
        assertTrue(state.getSolvedChallenges().isEmpty());
        assertFalse(state.isTheoryFreeMode());
        assertTrue(state.getChordMastery().isEmpty());
        assertTrue(state.getLastScreens().isEmpty());
        assertEquals("", state.getFontId());
        assertEquals("SOFT", state.getButtonShape());
    }

    @Test
    void hostileValuesAreDroppedOrClamped() throws IOException {
        AppState state = load("""
                {"keyPc": 3,
                 "completedTheoryLessons": ["t1", null, "t1", "", "../x", "<html>", "t9999", "t2\\u0000"],
                 "solvedChallenges": ["t1-0", null, "t1", "t1-0", "t1-999", "x-1"],
                 "chordMastery": {"0-maj7": {"memory": 99, "progression": -5, "exercises": 7},
                                  "12-maj7": {"memory": 1}, "0-zzz": {"memory": 1}, "-maj": {"memory": 1},
                                  "": {"memory": 1}, "1-maj": null, "2-maj": {}, "011-maj": {"memory": 1},
                                  "11-mM9": {"memory": 2}},
                 "lastScreens": {"teoria": "licoes", "a b": "x", "ok": null, "praticar": "<b>", "": "y"},
                 "fontId": "../../etc/passwd",
                 "buttonShape": " pill "}
                """);
        assertEquals(3, state.getKeyPc());
        assertEquals(List.of("t1"), state.getCompletedTheoryLessons());
        assertEquals(List.of("t1-0"), state.getSolvedChallenges());
        assertEquals(Map.of("0-maj7", new SavedMastery(3, 0, 1), "11-mM9", new SavedMastery(2, 0, 0)),
                state.getChordMastery());
        assertEquals(Map.of("teoria", "licoes"), state.getLastScreens());
        assertEquals("", state.getFontId());
        assertEquals("PILL", state.getButtonShape());

        AppState nulls = load("{\"completedTheoryLessons\":null,\"solvedChallenges\":null,\"chordMastery\":null,"
                + "\"lastScreens\":null,\"fontId\":null,\"buttonShape\":\"ROUND\"}");
        assertTrue(nulls.getChordMastery().isEmpty());
        assertTrue(nulls.getLastScreens().isEmpty());
        assertEquals("SOFT", nulls.getButtonShape());
        repository.save(nulls);
    }

    @Test
    void wrongTypesFallBackToDefaults() throws IOException {
        for (String json : List.of("{\"chordMastery\": 5}", "{\"lastScreens\": []}",
                "{\"completedTheoryLessons\": {\"a\": 1}}", "{\"chordMastery\": {\"0-maj\": \"x\"}}", "{\"fontId\": [")) {
            assertTrue(load(json).getChordMastery().isEmpty(), json);
        }
    }

    @Test
    void collectionsAreBounded() {
        AppState state = new AppState();
        List<String> lessons = new ArrayList<>();
        List<String> challenges = new ArrayList<>();
        Map<String, String> screens = new LinkedHashMap<>();
        for (int i = 0; i < 900; i++) {
            lessons.add("t" + i);
            challenges.add("t" + i + "-0");
            screens.put("area" + i, "screen");
        }
        state.setCompletedTheoryLessons(lessons);
        state.setSolvedChallenges(challenges);
        state.setLastScreens(screens);
        state.sanitize();
        assertEquals(AppState.MAX_THEORY_LESSONS, state.getCompletedTheoryLessons().size());
        assertEquals(AppState.MAX_SOLVED_CHALLENGES, state.getSolvedChallenges().size());
        assertEquals(AppState.MAX_LAST_SCREENS, state.getLastScreens().size());
    }

    @Test
    void copiesDoNotShareCollections() {
        AppState state = new AppState();
        state.setChordMastery(Map.of("0-maj", new SavedMastery(1, 0, 0)));
        state.setLastScreens(Map.of("a", "b"));
        AppState copy = state.copy();
        assertEquals(state.getChordMastery(), copy.getChordMastery());
        assertNotSame(state.getChordMastery().get("0-maj"), copy.getChordMastery().get("0-maj"));
        copy.getLastScreens().clear();
        assertEquals(1, state.getLastScreens().size());
    }

    @Test
    void theControllerSavesProgressAndRestoresIt() {
        ChordKey key = new ChordKey(0, TrailQuality.MAJ7);
        LessonCatalog catalog = LessonCatalog.get();
        try (AppController controller = new AppController(repository, new StudioSynthEngine())) {
            controller.getTheoryProgress().completeLesson(catalog.lesson(0));
            controller.getTheoryProgress().solveChallenge(catalog.lesson(0), 1);
            controller.getTheoryProgress().setFreeMode(true);
            controller.getChordMastery().recordMemory(key, false);
            controller.setLastScreen("teoria", "exercicios");
            controller.setFontId("manrope");
            controller.setButtonShape("STRAIGHT");
            assertTrue(controller.getCompletedLessons().isEmpty());
        }
        try (AppController controller = new AppController(repository, new StudioSynthEngine())) {
            assertTrue(controller.getTheoryProgress().isCompleted(catalog.lesson(0)));
            assertTrue(controller.getTheoryProgress().isChallengeSolved(catalog.lesson(0), 1));
            assertTrue(controller.getTheoryProgress().isFreeMode());
            assertEquals(new MasteryProgress(1, 0, 0), controller.getChordMastery().progress(key));
            assertEquals("exercicios", controller.getLastScreen("teoria", "licoes"));
            assertEquals("ouvido", controller.getLastScreen("praticar", "ouvido"));
            assertEquals("manrope", controller.getFontId());
            assertEquals("STRAIGHT", controller.getButtonShape());
        }
    }

    @Test
    void anUnreadableFileIsKeptAsideBeforeItIsReplaced(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("state.json");
        String broken = "{\"keyPc\":5,\"completedLessons\":[\"m1-space\"";
        Files.writeString(file, broken);
        StateRepository repository = new StateRepository(file);
        repository.save(repository.load());
        repository.load();
        try (var files = Files.list(dir)) {
            List<Path> copies = files.filter(f -> !f.equals(file)).toList();
            assertEquals(1, copies.size());
            assertEquals(broken, Files.readString(copies.get(0)));
        }
    }
}
