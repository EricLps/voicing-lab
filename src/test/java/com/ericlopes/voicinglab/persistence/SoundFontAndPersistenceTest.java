package com.ericlopes.voicinglab.persistence;

import com.ericlopes.voicinglab.audio.SoundFontLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundFontAndPersistenceTest {

    @TempDir
    Path tempDir;

    @Test
    void atomicRoundTripSaveAndLoad() throws IOException {
        Path file = tempDir.resolve("nested").resolve("state.json");
        StateRepository repo = new StateRepository(file);

        AppState state = new AppState();
        state.setKeyPc(7);
        state.setAccidentalMode("SHARP");
        state.setNotationStyle("BR");
        state.setPreferredStyle("MPB");
        state.setTimbre("RHODES");
        state.setReverbPercent(35);
        state.setArpeggio(false);
        state.setShowPianoNotes(true);
        state.setShowPianoQwerty(false);
        state.setCompletedWorkouts(14);
        state.setReharmBpm(108);
        state.setReharmBeats(3);
        state.setCompletedLessons(List.of("l1", "l2"));
        state.setPanelBuilder(List.of(new SavedChordEntry(0, "7M(9)", "Rootless A", "T")));
        state.setCustomMetroChords(List.of(new SavedChordEntry(2, "m7(9)", "Shell", "S")));
        Map<String, List<String>> discovered = new HashMap<>();
        discovered.put("C", List.of("C7M(9)", "G7(13)"));
        state.setDiscoveredChords(discovered);

        repo.save(state);
        assertTrue(Files.isRegularFile(file));

        AppState loaded = repo.load();
        assertEquals(1, loaded.getSchemaVersion());
        assertEquals(7, loaded.getKeyPc());
        assertEquals("SHARP", loaded.getAccidentalMode());
        assertEquals("BR", loaded.getNotationStyle());
        assertEquals("MPB", loaded.getPreferredStyle());
        assertEquals("RHODES", loaded.getTimbre());
        assertEquals(35, loaded.getReverbPercent());
        assertFalse(loaded.isArpeggio());
        assertTrue(loaded.isShowPianoNotes());
        assertFalse(loaded.isShowPianoQwerty());
        assertEquals(14, loaded.getCompletedWorkouts());
        assertEquals(108, loaded.getReharmBpm());
        assertEquals(3, loaded.getReharmBeats());
        assertEquals(List.of("l1", "l2"), loaded.getCompletedLessons());
        assertEquals(List.of(new SavedChordEntry(0, "7M(9)", "Rootless A", "T")), loaded.getPanelBuilder());
        assertEquals(List.of(new SavedChordEntry(2, "m7(9)", "Shell", "S")), loaded.getCustomMetroChords());
        assertEquals(List.of("C7M(9)", "G7(13)"), loaded.getDiscoveredChords().get("C"));
    }

    @Test
    void corruptedJsonFallsBackToSanitizedDefaults() throws IOException {
        Path file = tempDir.resolve("corrupt.json");
        Files.writeString(file, "{not valid json!!!", StandardCharsets.UTF_8);

        StateRepository repo = new StateRepository(file);
        AppState loaded = repo.load();

        assertNotNull(loaded);
        assertEquals(0, loaded.getKeyPc());
        assertEquals("BR", loaded.getNotationStyle());
        assertEquals("PIANO", loaded.getTimbre());
        assertEquals(20, loaded.getReverbPercent());
    }

    @Test
    void oversizedJsonIsRejectedAndReturnsDefaults() throws IOException {
        Path file = tempDir.resolve("huge.json");
        String padding = "a".repeat((int) StateRepository.MAX_STATE_BYTES + 256);
        Files.writeString(file, "{\"preferredStyle\":\"" + padding + "\"}", StandardCharsets.UTF_8);

        StateRepository repo = new StateRepository(file);
        AppState loaded = repo.load();

        assertEquals("Nenhum", loaded.getPreferredStyle());
        assertEquals(20, loaded.getReverbPercent());
        assertEquals("PIANO", loaded.getTimbre());
    }

    @Test
    void sanitizationClampsRangesEnumsAndCollectionCaps() {
        AppState state = new AppState();
        state.setKeyPc(-5);
        state.setReverbPercent(999);
        state.setAccidentalMode("INVALID");
        state.setNotationStyle("UNKNOWN");
        state.setTimbre("LASER");
        state.setReharmBpm(5);
        state.setReharmBeats(99);
        state.setCompletedWorkouts(-10);
        state.setSoundFontPath("C:/fonts/" + "x".repeat(1200) + ".sf2");

        List<SavedChordEntry> fiftyChords = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            fiftyChords.add(new SavedChordEntry(i, "7M(9)", "Voicing " + i, "T"));
        }
        state.setCustomMetroChords(fiftyChords);
        state.setPanelBuilder(fiftyChords);

        List<String> fiftyLessons = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            fiftyLessons.add("lesson-" + i);
        }
        state.setCompletedLessons(fiftyLessons);

        Map<String, List<String>> hugeDiscovered = new HashMap<>();
        for (int k = 0; k < 20; k++) {
            List<String> entries = new ArrayList<>();
            for (int e = 0; e < 50; e++) {
                entries.add("chord-" + e);
            }
            hugeDiscovered.put("K" + k, entries);
        }
        state.setDiscoveredChords(hugeDiscovered);

        state.sanitize();

        assertEquals(0, state.getKeyPc());
        assertEquals(70, state.getReverbPercent());
        assertEquals("FLAT", state.getAccidentalMode());
        assertEquals("BR", state.getNotationStyle());
        assertEquals("PIANO", state.getTimbre());
        assertEquals(AppState.MIN_BPM, state.getReharmBpm());
        assertEquals(AppState.MAX_BEATS, state.getReharmBeats());
        assertEquals(0, state.getCompletedWorkouts());
        assertEquals("", state.getSoundFontPath());
        assertEquals(AppState.MAX_CUSTOM_METRO_CHORDS, state.getCustomMetroChords().size());
        assertEquals(AppState.MAX_PANEL_BUILDER_CHORDS, state.getPanelBuilder().size());
        assertEquals(AppState.MAX_COMPLETED_LESSONS, state.getCompletedLessons().size());
        assertEquals(AppState.MAX_DISCOVERED_KEYS, state.getDiscoveredChords().size());
        for (List<String> list : state.getDiscoveredChords().values()) {
            assertEquals(AppState.MAX_DISCOVERED_PER_KEY, list.size());
        }
    }

    @Test
    void soundFontLoaderRejectsInvalidFilesAndHeaders() throws IOException {
        try (SoundFontLoader loader = new SoundFontLoader()) {
            assertThrows(IllegalArgumentException.class, () -> loader.load((String) null));
            assertThrows(IllegalArgumentException.class, () -> loader.load("   "));
            assertThrows(IllegalArgumentException.class, () -> loader.load("bad\0path.sf2"));
            assertThrows(IllegalArgumentException.class, () -> loader.load(tempDir.resolve("missing.sf2")));

            Path txtFile = tempDir.resolve("notes.txt");
            Files.write(txtFile, riffHeader("sfbk"));
            assertThrows(IllegalArgumentException.class, () -> loader.load(txtFile));

            Path exeFile = tempDir.resolve("payload.exe");
            Files.write(exeFile, riffHeader("sfbk"));
            assertThrows(IllegalArgumentException.class, () -> loader.load(exeFile));

            Path tinySf2 = tempDir.resolve("tiny.sf2");
            Files.write(tinySf2, "RIFF".getBytes(StandardCharsets.US_ASCII));
            assertThrows(IllegalArgumentException.class, () -> loader.load(tinySf2));

            Path badMagicSf2 = tempDir.resolve("wave.sf2");
            Files.write(badMagicSf2, riffHeader("WAVE"));
            assertThrows(IllegalArgumentException.class, () -> loader.load(badMagicSf2));

            Path mismatchedDlsInSf2 = tempDir.resolve("mismatched.sf2");
            Files.write(mismatchedDlsInSf2, riffHeader("DLS "));
            assertThrows(IllegalArgumentException.class, () -> loader.load(mismatchedDlsInSf2));

            Path validSf2Header = tempDir.resolve("valid.sf2");
            Files.write(validSf2Header, riffHeader("sfbk"));
            assertEquals(validSf2Header.toRealPath(), SoundFontLoader.validatePath(validSf2Header));

            Path validDlsHeader = tempDir.resolve("valid.dls");
            Files.write(validDlsHeader, riffHeader("DLS "));
            assertEquals(validDlsHeader.toRealPath(), SoundFontLoader.validatePath(validDlsHeader));

            assertFalse(loader.isLoaded());
        }
    }

    private static byte[] riffHeader(String formType) {
        byte[] bytes = new byte[16];
        byte[] riff = "RIFF".getBytes(StandardCharsets.US_ASCII);
        byte[] form = formType.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(riff, 0, bytes, 0, 4);
        bytes[4] = 8;
        System.arraycopy(form, 0, bytes, 8, 4);
        return bytes;
    }
}
