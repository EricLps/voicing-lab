package com.ericlopes.voicinglab;

import com.ericlopes.voicinglab.audio.StudioSynthEngine;
import com.ericlopes.voicinglab.audio.Timbre;
import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.persistence.StateRepository;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.NotationStyle;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.ui.AppController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void controllerLifecyclePersistsPreferencesAndClosesIdempotently() {
        Path stateFile = tempDir.resolve("state.json");
        StateRepository repo = new StateRepository(stateFile);
        StudioSynthEngine synth = new StudioSynthEngine();

        try (AppController controller = new AppController(repo, synth)) {
            assertEquals(NotationStyle.BR, controller.getNotationStyle());
            assertEquals(20, controller.getReverbPercent());

            controller.setKeyPc(5, false);
            controller.setAccidentalMode(AccidentalMode.SHARP);
            controller.setNotationStyle(NotationStyle.JAZZ);
            controller.setTimbre(Timbre.RHODES);
            controller.setReverbPercent(42);
            controller.setPreferredStyle("Neo-Soul");
            controller.setReharmBpm(84);
            controller.setReharmBeats(3);
            controller.setShowPianoNotes(false);
            controller.setShowPianoQwerty(false);
            controller.saveState();

            assertEquals(5, controller.getKeyPc());
            assertEquals(AccidentalMode.SHARP, controller.getAccidentalMode());
            assertEquals(NotationStyle.JAZZ, controller.getNotationStyle());
            assertEquals(Timbre.RHODES, controller.getTimbre());
            assertEquals(42, controller.getReverbPercent());
            assertEquals(84, controller.getReharmBpm());
            assertEquals(3, controller.getReharmBeats());
        }

        AppState reloaded = repo.load();
        assertEquals(5, reloaded.getKeyPc());
        assertEquals("SHARP", reloaded.getAccidentalMode());
        assertEquals("RHODES", reloaded.getTimbre());
        assertEquals(42, reloaded.getReverbPercent());
        assertEquals("Neo-Soul", reloaded.getPreferredStyle());
        assertEquals(84, reloaded.getReharmBpm());
        assertEquals(3, reloaded.getReharmBeats());
        assertFalse(reloaded.isShowPianoNotes());
        assertFalse(reloaded.isShowPianoQwerty());
    }

    @Test
    void closeIsIdempotent() {
        AppController controller = new AppController(new StateRepository(tempDir.resolve("idem.json")), new StudioSynthEngine());
        assertDoesNotThrow(controller::close);
        assertDoesNotThrow(controller::close);
    }

    @Test
    void qwertyMappingCoversTwoFullOctavesWithinPianoRange() {
        Map<Integer, Integer> map = AppController.QWERTY_KEY_TO_MIDI;
        assertEquals(24, map.size());
        for (int midi : map.values()) {
            assertTrue(midi >= NoteName.PIANO_MIN && midi <= NoteName.PIANO_MAX,
                    "QWERTY midi out of range: " + midi);
        }
        assertEquals(24, map.values().stream().distinct().count());
        assertEquals(List.of(ModeId.values()).size(), 10);
    }

    @Test
    void controllerClampsInvalidValuesSafely() {
        Path stateFile = tempDir.resolve("clamp.json");
        try (AppController controller = new AppController(new StateRepository(stateFile), new StudioSynthEngine())) {
            controller.setReverbPercent(500);
            assertEquals(70, controller.getReverbPercent());
            controller.setReverbPercent(-20);
            assertEquals(0, controller.getReverbPercent());

            controller.setKeyPc(-1, false);
            assertEquals(11, controller.getKeyPc());
            controller.setKeyPc(14, false);
            assertEquals(2, controller.getKeyPc());

            controller.setReharmBpm(999);
            assertEquals(AppState.MAX_BPM, controller.getReharmBpm());
            controller.setReharmBpm(10);
            assertEquals(AppState.MIN_BPM, controller.getReharmBpm());

            controller.setReharmBeats(99);
            assertEquals(AppState.MAX_BEATS, controller.getReharmBeats());
            controller.setReharmBeats(0);
            assertEquals(AppState.MIN_BEATS, controller.getReharmBeats());

            assertEquals(ChordQuality.MAJ9, ChordQuality.fromKey("maj9").orElseThrow());
        }
    }
}
