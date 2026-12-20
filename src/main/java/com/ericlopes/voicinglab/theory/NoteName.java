package com.ericlopes.voicinglab.theory;

/**
 * Pitch-class formatting, MIDI note naming, parsing, and safe chord symbol splitting.
 */
public final class NoteName {

    public static final int PIANO_MIN = 41; // F2
    public static final int PIANO_MAX = 76; // E5

    public static final String[] FLAT_NAMES = {
            "C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B"
    };

    public static final String[] SHARP_NAMES = {
            "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    };

    public static final int[] COF_ORDER = {
            0, 7, 2, 9, 4, 11, 6, 1, 8, 3, 10, 5
    };

    private static final int MAX_SYMBOL_LENGTH = 64;

    private NoteName() {
    }

    /**
     * Splits a chord symbol into root, quality suffix, and optional slash bass note.
     *
     * <p>{@code bass} does not include the leading slash; it is empty when there is no slash bass.
     */
    public record ChordSymbolParts(String root, String quality, String bass) {
    }

    public static int wrapPc(int midiOrPc) {
        return Math.floorMod(midiOrPc, 12);
    }

    public static boolean isBlack(int midiOrPc) {
        return switch (wrapPc(midiOrPc)) {
            case 1, 3, 6, 8, 10 -> true;
            default -> false;
        };
    }

    public static String format(int pc, AccidentalMode mode) {
        AccidentalMode safeMode = mode == null ? AccidentalMode.FLAT : mode;
        int wrapped = wrapPc(pc);
        return safeMode == AccidentalMode.SHARP ? SHARP_NAMES[wrapped] : FLAT_NAMES[wrapped];
    }

    public static String midiToLabel(int midi, AccidentalMode mode) {
        int octave = Math.floorDiv(midi, 12) - 1;
        return format(midi, mode) + octave;
    }

    /**
     * Parses a note name (C..B with optional #, b, sharp or flat Unicode accidental) to pitch class 0..11.
     * Returns -1 when invalid.
     */
    public static int parseNotePc(String raw) {
        if (raw == null) {
            return -1;
        }
        String trimmed = raw.trim();
        int len = trimmed.length();
        if (len == 0 || len > 3) {
            return -1;
        }
        char letter = Character.toUpperCase(trimmed.charAt(0));
        int base = letterToBasePc(letter);
        if (base < 0) {
            return -1;
        }
        int delta = 0;
        for (int i = 1; i < len; i++) {
            char acc = trimmed.charAt(i);
            if (acc == '#' || acc == '\u266F') {
                delta++;
            } else if (acc == 'b' || acc == 'B' && i > 0 || acc == '\u266D') {
                delta--;
            } else {
                return -1;
            }
        }
        return wrapPc(base + delta);
    }

    /**
     * Safely splits a chord symbol without regex backtracking.
     * Preserves internal slashes such as {@code C6/9} or {@code C7(#9/b13)} inside quality,
     * while splitting true slash basses such as {@code C7M/E} or {@code Am7(9)/G}.
     */
    public static ChordSymbolParts formatChordParts(String symbol) {
        if (symbol == null) {
            return new ChordSymbolParts("", "", "");
        }
        String s = symbol.trim();
        if (s.isEmpty() || s.length() > MAX_SYMBOL_LENGTH) {
            return new ChordSymbolParts("", "", "");
        }
        char first = s.charAt(0);
        if (letterToBasePc(Character.toUpperCase(first)) < 0) {
            return new ChordSymbolParts("", s, "");
        }
        int rootEnd = 1;
        if (rootEnd < s.length()) {
            char c = s.charAt(rootEnd);
            if (c == 'b' || c == '#' || c == '\u266D' || c == '\u266F') {
                rootEnd++;
            }
        }
        String root = Character.toUpperCase(first) + normalizeAccidentals(s.substring(1, rootEnd));
        String rest = s.substring(rootEnd);
        if (rest.isEmpty()) {
            return new ChordSymbolParts(root, "", "");
        }

        // Find the last top-level slash outside parentheses.
        int depth = 0;
        int lastTopSlash = -1;
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')' && depth > 0) {
                depth--;
            } else if (c == '/' && depth == 0) {
                lastTopSlash = i;
            }
        }

        if (lastTopSlash >= 0 && lastTopSlash < rest.length() - 1) {
            String candidateBass = rest.substring(lastTopSlash + 1);
            if (isSimpleNoteName(candidateBass)) {
                String normalizedBass = Character.toUpperCase(candidateBass.charAt(0))
                        + normalizeAccidentals(candidateBass.substring(1));
                String quality = rest.substring(0, lastTopSlash);
                return new ChordSymbolParts(root, quality, normalizedBass);
            }
        }
        return new ChordSymbolParts(root, rest, "");
    }

    private static boolean isSimpleNoteName(String candidate) {
        int len = candidate.length();
        if (len < 1 || len > 2) {
            return false;
        }
        char letter = candidate.charAt(0);
        if (letter < 'A' || letter > 'G') {
            return false;
        }
        if (len == 2) {
            char acc = candidate.charAt(1);
            return acc == 'b' || acc == '#' || acc == '\u266D' || acc == '\u266F';
        }
        return true;
    }

    private static String normalizeAccidentals(String s) {
        if (s.indexOf('\u266D') < 0 && s.indexOf('\u266F') < 0) {
            return s;
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u266D') {
                sb.append('b');
            } else if (c == '\u266F') {
                sb.append('#');
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static int letterToBasePc(char upperLetter) {
        return switch (upperLetter) {
            case 'C' -> 0;
            case 'D' -> 2;
            case 'E' -> 4;
            case 'F' -> 5;
            case 'G' -> 7;
            case 'A' -> 9;
            case 'B' -> 11;
            default -> -1;
        };
    }
}
