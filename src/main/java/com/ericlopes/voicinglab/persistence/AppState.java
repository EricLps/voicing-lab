package com.ericlopes.voicinglab.persistence;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Persistent application configuration and progress snapshot.
 */
public class AppState {

    public static final int CURRENT_SCHEMA_VERSION = 1;
    public static final int MIN_REVERB_PERCENT = 0;
    public static final int MAX_REVERB_PERCENT = 70;
    public static final int MAX_COMPLETED_LESSONS = 32;
    public static final int MAX_PANEL_BUILDER_CHORDS = 8;
    public static final int MAX_CUSTOM_METRO_CHORDS = 8;
    public static final int MAX_DISCOVERED_KEYS = 12;
    public static final int MAX_DISCOVERED_PER_KEY = 32;
    public static final int MAX_SOUNDFONT_PATH_LENGTH = 1024;
    public static final int MIN_BPM = 40;
    public static final int MAX_BPM = 240;
    public static final int MIN_BEATS = 2;
    public static final int MAX_BEATS = 12;
    public static final int MAX_WORKOUTS = 100_000;

    private static final Set<String> ALLOWED_ACCIDENTALS = Set.of("FLAT", "SHARP");
    private static final Set<String> ALLOWED_NOTATIONS = Set.of("BR", "US", "INTL");
    private static final Set<String> ALLOWED_TIMBRES = Set.of("PIANO", "RHODES", "FELT", "PAD");
    private static final Set<String> ALLOWED_THEMES = Set.of("OBSIDIAN", "MIDNIGHT", "ROSEWOOD", "NORD", "PAPER");

    private int schemaVersion = CURRENT_SCHEMA_VERSION;
    private int keyPc = 0;
    private String accidentalMode = "FLAT";
    private String notationStyle = "BR";
    private String preferredStyle = "Nenhum";
    private String timbre = "PIANO";
    private int reverbPercent = 20;
    private boolean arpeggio = true;
    private boolean showPianoNotes = true;
    private boolean showPianoQwerty = true;
    private List<String> completedLessons = new ArrayList<>();
    private List<SavedChordEntry> panelBuilder = new ArrayList<>();
    private List<SavedChordEntry> customMetroChords = new ArrayList<>();
    private Map<String, List<String>> discoveredChords = new HashMap<>();
    private int completedWorkouts = 0;
    private int reharmBpm = 92;
    private int reharmBeats = 4;
    private String soundFontPath = "";
    private String themePreset = "OBSIDIAN";

    public AppState() {
    }

    public int getSchemaVersion() {
        return schemaVersion;
    }

    public void setSchemaVersion(int schemaVersion) {
        this.schemaVersion = schemaVersion;
    }

    public int getKeyPc() {
        return keyPc;
    }

    public void setKeyPc(int keyPc) {
        this.keyPc = keyPc;
    }

    public String getAccidentalMode() {
        return accidentalMode;
    }

    public void setAccidentalMode(String accidentalMode) {
        this.accidentalMode = accidentalMode;
    }

    public String getNotationStyle() {
        return notationStyle;
    }

    public void setNotationStyle(String notationStyle) {
        this.notationStyle = notationStyle;
    }

    public String getPreferredStyle() {
        return preferredStyle;
    }

    public void setPreferredStyle(String preferredStyle) {
        this.preferredStyle = preferredStyle;
    }

    public String getTimbre() {
        return timbre;
    }

    public void setTimbre(String timbre) {
        this.timbre = timbre;
    }

    public int getReverbPercent() {
        return reverbPercent;
    }

    public void setReverbPercent(int reverbPercent) {
        this.reverbPercent = reverbPercent;
    }

    public boolean isArpeggio() {
        return arpeggio;
    }

    public void setArpeggio(boolean arpeggio) {
        this.arpeggio = arpeggio;
    }

    public boolean isShowPianoNotes() {
        return showPianoNotes;
    }

    public void setShowPianoNotes(boolean showPianoNotes) {
        this.showPianoNotes = showPianoNotes;
    }

    public boolean isShowPianoQwerty() {
        return showPianoQwerty;
    }

    public void setShowPianoQwerty(boolean showPianoQwerty) {
        this.showPianoQwerty = showPianoQwerty;
    }

    public List<String> getCompletedLessons() {
        return completedLessons;
    }

    public void setCompletedLessons(List<String> completedLessons) {
        this.completedLessons = completedLessons == null ? new ArrayList<>() : new ArrayList<>(completedLessons);
    }

    public List<SavedChordEntry> getPanelBuilder() {
        return panelBuilder;
    }

    public void setPanelBuilder(List<SavedChordEntry> panelBuilder) {
        this.panelBuilder = panelBuilder == null ? new ArrayList<>() : new ArrayList<>(panelBuilder);
    }

    public List<SavedChordEntry> getCustomMetroChords() {
        return customMetroChords;
    }

    public void setCustomMetroChords(List<SavedChordEntry> customMetroChords) {
        this.customMetroChords = customMetroChords == null ? new ArrayList<>() : new ArrayList<>(customMetroChords);
    }

    public Map<String, List<String>> getDiscoveredChords() {
        return discoveredChords;
    }

    public void setDiscoveredChords(Map<String, List<String>> discoveredChords) {
        this.discoveredChords = discoveredChords == null ? new HashMap<>() : new HashMap<>(discoveredChords);
    }

    public int getCompletedWorkouts() {
        return completedWorkouts;
    }

    public void setCompletedWorkouts(int completedWorkouts) {
        this.completedWorkouts = completedWorkouts;
    }

    public int getReharmBpm() {
        return reharmBpm;
    }

    public void setReharmBpm(int reharmBpm) {
        this.reharmBpm = reharmBpm;
    }

    public int getReharmBeats() {
        return reharmBeats;
    }

    public void setReharmBeats(int reharmBeats) {
        this.reharmBeats = reharmBeats;
    }

    public String getSoundFontPath() {
        return soundFontPath;
    }

    public void setSoundFontPath(String soundFontPath) {
        this.soundFontPath = soundFontPath;
    }

    public String getThemePreset() {
        return themePreset;
    }

    public void setThemePreset(String themePreset) {
        this.themePreset = themePreset;
    }

    /**
     * Returns a deep copy of this state object.
     */
    public AppState copy() {
        AppState copy = new AppState();
        copy.schemaVersion = schemaVersion;
        copy.keyPc = keyPc;
        copy.accidentalMode = accidentalMode;
        copy.notationStyle = notationStyle;
        copy.preferredStyle = preferredStyle;
        copy.timbre = timbre;
        copy.reverbPercent = reverbPercent;
        copy.arpeggio = arpeggio;
        copy.showPianoNotes = showPianoNotes;
        copy.showPianoQwerty = showPianoQwerty;
        copy.completedLessons = completedLessons == null ? new ArrayList<>() : new ArrayList<>(completedLessons);

        List<SavedChordEntry> builderCopy = new ArrayList<>();
        if (panelBuilder != null) {
            for (SavedChordEntry entry : panelBuilder) {
                if (entry != null) {
                    builderCopy.add(entry.copy());
                }
            }
        }
        copy.panelBuilder = builderCopy;

        List<SavedChordEntry> metroCopy = new ArrayList<>();
        if (customMetroChords != null) {
            for (SavedChordEntry entry : customMetroChords) {
                if (entry != null) {
                    metroCopy.add(entry.copy());
                }
            }
        }
        copy.customMetroChords = metroCopy;

        Map<String, List<String>> discoveredCopy = new LinkedHashMap<>();
        if (discoveredChords != null) {
            for (Map.Entry<String, List<String>> e : discoveredChords.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    discoveredCopy.put(e.getKey(), new ArrayList<>(e.getValue()));
                }
            }
        }
        copy.discoveredChords = discoveredCopy;

        copy.completedWorkouts = completedWorkouts;
        copy.reharmBpm = reharmBpm;
        copy.reharmBeats = reharmBeats;
        copy.soundFontPath = soundFontPath;
        copy.themePreset = themePreset;
        return copy;
    }

    /**
     * Clamps numeric bounds, validates allowlisted enums, removes invalid entries,
     * and enforces collection size limits in place.
     */
    public void sanitize() {
        schemaVersion = CURRENT_SCHEMA_VERSION;
        keyPc = clamp(keyPc, 0, 11);
        accidentalMode = sanitizeEnum(accidentalMode, ALLOWED_ACCIDENTALS, "FLAT");
        notationStyle = sanitizeEnum(notationStyle, ALLOWED_NOTATIONS, "BR");
        preferredStyle = cleanString(preferredStyle, 48, "Nenhum");
        timbre = sanitizeEnum(timbre, ALLOWED_TIMBRES, "PIANO");
        reverbPercent = clamp(reverbPercent, MIN_REVERB_PERCENT, MAX_REVERB_PERCENT);
        completedWorkouts = clamp(completedWorkouts, 0, MAX_WORKOUTS);
        reharmBpm = clamp(reharmBpm, MIN_BPM, MAX_BPM);
        reharmBeats = clamp(reharmBeats, MIN_BEATS, MAX_BEATS);
        soundFontPath = sanitizePath(soundFontPath);
        themePreset = sanitizeEnum(themePreset, ALLOWED_THEMES, "OBSIDIAN");

        completedLessons = sanitizeStringList(completedLessons, MAX_COMPLETED_LESSONS, 64);
        panelBuilder = sanitizeChordList(panelBuilder, MAX_PANEL_BUILDER_CHORDS);
        customMetroChords = sanitizeChordList(customMetroChords, MAX_CUSTOM_METRO_CHORDS);
        discoveredChords = sanitizeDiscoveredMap(discoveredChords);
    }

    static int clamp(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    static String cleanString(String raw, int maxLen, String fallback) {
        if (raw == null) {
            return fallback;
        }
        StringBuilder sb = new StringBuilder(Math.min(raw.length(), maxLen));
        for (int i = 0; i < raw.length() && sb.length() < maxLen; i++) {
            char c = raw.charAt(i);
            if (!Character.isISOControl(c)) {
                sb.append(c);
            }
        }
        String cleaned = sb.toString().trim();
        return cleaned.isEmpty() ? fallback : cleaned;
    }

    private static String sanitizeEnum(String raw, Set<String> allowlist, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return allowlist.contains(normalized) ? normalized : fallback;
    }

    private static String sanitizePath(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        if (raw.indexOf('\0') >= 0 || raw.length() > MAX_SOUNDFONT_PATH_LENGTH) {
            return "";
        }
        if (raw.startsWith("\\\\") || raw.startsWith("//")) {
            return "";
        }
        for (int i = 0; i < raw.length(); i++) {
            if (Character.isISOControl(raw.charAt(i))) {
                return "";
            }
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("\\\\") || trimmed.startsWith("//")) {
            return "";
        }
        return trimmed;
    }

    private static List<String> sanitizeStringList(List<String> raw, int maxItems, int maxItemLen) {
        List<String> clean = new ArrayList<>();
        if (raw == null) {
            return clean;
        }
        for (String item : raw) {
            if (clean.size() >= maxItems) {
                break;
            }
            String cleaned = cleanString(item, maxItemLen, "");
            if (!cleaned.isEmpty()) {
                clean.add(cleaned);
            }
        }
        return clean;
    }

    private static List<SavedChordEntry> sanitizeChordList(List<SavedChordEntry> raw, int maxItems) {
        List<SavedChordEntry> clean = new ArrayList<>();
        if (raw == null) {
            return clean;
        }
        for (SavedChordEntry entry : raw) {
            if (clean.size() >= maxItems) {
                break;
            }
            if (entry != null) {
                SavedChordEntry copy = entry.copy();
                copy.sanitize();
                clean.add(copy);
            }
        }
        return clean;
    }

    private static Map<String, List<String>> sanitizeDiscoveredMap(Map<String, List<String>> raw) {
        Map<String, List<String>> clean = new LinkedHashMap<>();
        if (raw == null) {
            return clean;
        }
        for (Map.Entry<String, List<String>> entry : raw.entrySet()) {
            if (clean.size() >= MAX_DISCOVERED_KEYS) {
                break;
            }
            String key = cleanString(entry.getKey(), 16, "");
            if (key.isEmpty()) {
                continue;
            }
            clean.put(key, sanitizeStringList(entry.getValue(), MAX_DISCOVERED_PER_KEY, 64));
        }
        return clean;
    }
}
