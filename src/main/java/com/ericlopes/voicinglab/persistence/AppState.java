package com.ericlopes.voicinglab.persistence;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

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
    public static final int MAX_THEORY_LESSONS = 64;
    public static final int MAX_SOLVED_CHALLENGES = 512;
    public static final int MAX_MASTERY_ENTRIES = 216;
    public static final int MAX_LAST_SCREENS = 16;
    public static final int MAX_VOICING_CHORD = 31;

    private static final Set<String> ALLOWED_ACCIDENTALS = Set.of("FLAT", "SHARP");
    private static final Set<String> ALLOWED_NOTATIONS = Set.of("BR", "US", "INTL");
    private static final Set<String> ALLOWED_TIMBRES = Set.of("PIANO", "RHODES", "FELT", "PAD");
    private static final Set<String> ALLOWED_THEMES = Set.of(
            "ESTUDIO", "AZULEJO", "VINHO", "NOITE", "NOGUEIRA", "FELTRO",
            // Earlier palette names, still accepted so ThemePreset can map them to the nearest theme.
            "OBSIDIAN", "MIDNIGHT", "ROSEWOOD", "NORD", "PAPER");
    private static final Set<String> ALLOWED_BUTTON_SHAPES = Set.of("SOFT", "PILL", "STRAIGHT");
    private static final Set<String> TRAIL_QUALITIES = Set.of("maj", "min", "dom7", "maj7", "m7", "sus2", "add9",
            "maj9", "m9", "m11", "six9", "inv3", "lyd", "d13", "sus9", "d11", "alt", "mM9");
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z0-9_-]{1,32}");
    private static final Pattern THEORY_LESSON = Pattern.compile("t[0-9]{1,3}");
    private static final Pattern CHALLENGE = Pattern.compile("t[0-9]{1,3}-[0-9]{1,2}");
    private static final Pattern TRAIL_ROOT = Pattern.compile("[0-9]|1[01]");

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
    private String themePreset = "ESTUDIO";
    private List<String> completedTheoryLessons = new ArrayList<>();
    private List<String> solvedChallenges = new ArrayList<>();
    private boolean theoryFreeMode = false;
    private Map<String, SavedMastery> chordMastery = new LinkedHashMap<>();
    private Map<String, String> lastScreens = new LinkedHashMap<>();
    private String fontId = "";
    private String buttonShape = "SOFT";
    private boolean discoveriesMigrated = false;
    private String voicingLesson = "";
    private int voicingChord = 0;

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

    /** Ids of the theory lessons whose exam was passed; {@link #getCompletedLessons()} is about voicing lessons. */
    public List<String> getCompletedTheoryLessons() {
        return completedTheoryLessons;
    }

    public void setCompletedTheoryLessons(List<String> lessons) {
        this.completedTheoryLessons = lessons == null ? new ArrayList<>() : new ArrayList<>(lessons);
    }

    /** Solved lesson challenges, as lesson id and card index: {@code t3-0}. */
    public List<String> getSolvedChallenges() {
        return solvedChallenges;
    }

    public void setSolvedChallenges(List<String> solvedChallenges) {
        this.solvedChallenges = solvedChallenges == null ? new ArrayList<>() : new ArrayList<>(solvedChallenges);
    }

    public boolean isTheoryFreeMode() {
        return theoryFreeMode;
    }

    public void setTheoryFreeMode(boolean theoryFreeMode) {
        this.theoryFreeMode = theoryFreeMode;
    }

    /** Progress per trail chord, keyed by root pitch class and quality: {@code 0-maj7}. */
    public Map<String, SavedMastery> getChordMastery() {
        return chordMastery;
    }

    public void setChordMastery(Map<String, SavedMastery> chordMastery) {
        this.chordMastery = chordMastery == null ? new LinkedHashMap<>() : new LinkedHashMap<>(chordMastery);
    }

    /** Last screen used in each navigation area. */
    public Map<String, String> getLastScreens() {
        return lastScreens;
    }

    public void setLastScreens(Map<String, String> lastScreens) {
        this.lastScreens = lastScreens == null ? new LinkedHashMap<>() : new LinkedHashMap<>(lastScreens);
    }

    /** Identifier of the interface font; empty means the default one. */
    public String getFontId() {
        return fontId;
    }

    public void setFontId(String fontId) {
        this.fontId = fontId;
    }

    /** {@code SOFT}, {@code PILL} or {@code STRAIGHT}. */
    public String getButtonShape() {
        return buttonShape;
    }

    public void setButtonShape(String buttonShape) {
        this.buttonShape = buttonShape;
    }

    /** True once {@link #getDiscoveredChords()}, kept by earlier versions, was credited to the trail map. */
    public boolean isDiscoveriesMigrated() {
        return discoveriesMigrated;
    }

    public void setDiscoveriesMigrated(boolean discoveriesMigrated) {
        this.discoveriesMigrated = discoveriesMigrated;
    }

    /** Id of the voicing lesson last studied; empty before the first one. */
    public String getVoicingLesson() {
        return voicingLesson;
    }

    public void setVoicingLesson(String voicingLesson) {
        this.voicingLesson = voicingLesson;
    }

    /** Index of the chord last studied inside {@link #getVoicingLesson()}. */
    public int getVoicingChord() {
        return voicingChord;
    }

    public void setVoicingChord(int voicingChord) {
        this.voicingChord = voicingChord;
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
        copy.setCompletedTheoryLessons(completedTheoryLessons);
        copy.setSolvedChallenges(solvedChallenges);
        copy.theoryFreeMode = theoryFreeMode;
        if (chordMastery != null) {
            chordMastery.forEach((key, value) -> copy.chordMastery.put(key, value == null ? null : value.copy()));
        }
        copy.setLastScreens(lastScreens);
        copy.fontId = fontId;
        copy.buttonShape = buttonShape;
        copy.discoveriesMigrated = discoveriesMigrated;
        copy.voicingLesson = voicingLesson;
        copy.voicingChord = voicingChord;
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
        themePreset = sanitizeEnum(themePreset, ALLOWED_THEMES, "ESTUDIO");

        completedLessons = sanitizeStringList(completedLessons, MAX_COMPLETED_LESSONS, 64);
        panelBuilder = sanitizeChordList(panelBuilder, MAX_PANEL_BUILDER_CHORDS);
        customMetroChords = sanitizeChordList(customMetroChords, MAX_CUSTOM_METRO_CHORDS);
        discoveredChords = sanitizeDiscoveredMap(discoveredChords);

        completedTheoryLessons = sanitizeIds(completedTheoryLessons, THEORY_LESSON, MAX_THEORY_LESSONS);
        solvedChallenges = sanitizeIds(solvedChallenges, CHALLENGE, MAX_SOLVED_CHALLENGES);
        chordMastery = sanitizeMastery(chordMastery);
        lastScreens = sanitizeLastScreens(lastScreens);
        fontId = matches(IDENTIFIER, fontId) ? fontId : "";
        buttonShape = sanitizeEnum(buttonShape, ALLOWED_BUTTON_SHAPES, "SOFT");
        voicingLesson = matches(IDENTIFIER, voicingLesson) ? voicingLesson : "";
        voicingChord = voicingLesson.isEmpty() ? 0 : clamp(voicingChord, 0, MAX_VOICING_CHORD);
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

    private static boolean matches(Pattern pattern, String value) {
        return value != null && pattern.matcher(value).matches();
    }

    private static List<String> sanitizeIds(List<String> raw, Pattern pattern, int maxItems) {
        if (raw == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(raw.stream()
                .filter(id -> matches(pattern, id))
                .distinct()
                .limit(maxItems)
                .toList());
    }

    private static Map<String, SavedMastery> sanitizeMastery(Map<String, SavedMastery> raw) {
        Map<String, SavedMastery> clean = new LinkedHashMap<>();
        if (raw == null) {
            return clean;
        }
        for (Map.Entry<String, SavedMastery> entry : raw.entrySet()) {
            if (clean.size() >= MAX_MASTERY_ENTRIES) {
                break;
            }
            if (entry.getValue() == null || !isTrailChord(entry.getKey())) {
                continue;
            }
            SavedMastery value = entry.getValue().copy();
            value.sanitize();
            if (!value.isEmpty()) {
                clean.put(entry.getKey(), value);
            }
        }
        return clean;
    }

    private static boolean isTrailChord(String key) {
        int dash = key == null ? -1 : key.indexOf('-');
        return dash > 0
                && matches(TRAIL_ROOT, key.substring(0, dash))
                && TRAIL_QUALITIES.contains(key.substring(dash + 1));
    }

    private static Map<String, String> sanitizeLastScreens(Map<String, String> raw) {
        Map<String, String> clean = new LinkedHashMap<>();
        if (raw == null) {
            return clean;
        }
        for (Map.Entry<String, String> entry : raw.entrySet()) {
            if (clean.size() >= MAX_LAST_SCREENS) {
                break;
            }
            if (matches(IDENTIFIER, entry.getKey()) && matches(IDENTIFIER, entry.getValue())) {
                clean.put(entry.getKey(), entry.getValue());
            }
        }
        return clean;
    }
}
