package com.ericlopes.voicinglab.theory;

import java.util.Locale;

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
    private static final String LETTERS = "CDEFGAB";
    private static final int[] DIATONIC_STEP = {0, -1, 1, -1, 2, 3, -1, 4, -1, 5, -1, 6};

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
     * Names a pitch class with the letter found {@code step} letters above the reference note
     * (0 = same letter, 2 = a third, 6 = a seventh), adding as many accidentals as needed.
     * A third above A is always some kind of C, so {@code spell("A", 2, 1)} is C#, never Db.
     */
    public static String spell(String referenceName, int step, int pc) {
        int index = Math.floorMod(LETTERS.indexOf(letterOf(referenceName)) + step, 7);
        char letter = LETTERS.charAt(index);
        int delta = Math.floorMod(pc - letterToBasePc(letter) + 6, 12) - 6;
        return letter + (delta >= 0 ? "#".repeat(delta) : "b".repeat(-delta));
    }

    /**
     * Names a chord tone from its degree label ({@code "b3"}, {@code "7M"}, {@code "#11"}).
     * Labels without a number fall back to the plain spelling of the given mode.
     */
    public static String spellDegree(String rootName, String degreeLabel, int pc) {
        int degree = 0;
        for (int i = 0; i < degreeLabel.length(); i++) {
            char c = degreeLabel.charAt(i);
            if (c >= '0' && c <= '9') {
                degree = degree * 10 + (c - '0');
            } else if (degree > 0) {
                break;
            }
        }
        if (degree == 0) {
            return format(pc, rootName.indexOf('#') > 0 ? AccidentalMode.SHARP : AccidentalMode.FLAT);
        }
        return spell(rootName, degree - 1, pc);
    }

    /**
     * Names a chord root inside a key. Scale degrees always take the letter of the major scale;
     * chromatic roots are a lowered degree in {@link AccidentalMode#FLAT} (bII, bIII, bV, bVI, bVII)
     * and the plain sharp-side name in {@link AccidentalMode#SHARP}. The tonic follows the chosen mode.
     */
    public static String rootInKey(int keyPc, int rootPc, AccidentalMode mode) {
        int offset = wrapPc(rootPc - keyPc);
        int step = DIATONIC_STEP[offset];
        if (step < 0) {
            if (mode == AccidentalMode.SHARP) {
                return format(rootPc, mode);
            }
            step = DIATONIC_STEP[offset + 1];
        }
        return spell(format(keyPc, mode), step, rootPc);
    }

    /**
     * Names a chord root from its roman numeral, which identifies both the key and the letter:
     * a {@code iii} on pitch class 6 belongs to D major and is F#, a {@code bII7} on 1 belongs to C and is Db.
     * Without a usable numeral (blank, or relative to another chord as in {@code V7/ii}) the mode decides.
     */
    public static String rootFromRoman(String roman, int rootPc, AccidentalMode mode) {
        String s = roman == null ? "" : roman.trim();
        int slash = s.indexOf('/');
        if (slash >= 0 && (slash == s.length() - 1 || !Character.isDigit(s.charAt(slash + 1)))) {
            return format(rootPc, mode);
        }
        int pos = 0;
        int alteration = 0;
        if (s.startsWith("b")) {
            alteration = -1;
            pos = 1;
        } else if (s.startsWith("#")) {
            alteration = 1;
            pos = 1;
        }
        int end = pos;
        while (end < s.length() && "IViv".indexOf(s.charAt(end)) >= 0) {
            end++;
        }
        int step = switch (s.substring(pos, end).toUpperCase(Locale.ROOT)) {
            case "I" -> 0;
            case "II" -> 1;
            case "III" -> 2;
            case "IV" -> 3;
            case "V" -> 4;
            case "VI" -> 5;
            case "VII" -> 6;
            default -> -1;
        };
        if (step < 0) {
            return format(rootPc, mode);
        }
        int tonicPc = rootPc - letterToBasePc(LETTERS.charAt(step)) - alteration;
        return spell(format(tonicPc, mode), step, rootPc);
    }

    /**
     * Adds the octave to an already spelled note. The octave belongs to the letter, so MIDI 59 is
     * both B3 and Cb4.
     */
    public static String withOctave(String name, int midi) {
        int accidentals = 0;
        for (int i = 1; i < name.length(); i++) {
            accidentals += name.charAt(i) == '#' ? 1 : -1;
        }
        return name + (Math.floorDiv(midi - accidentals, 12) - 1);
    }

    private static char letterOf(String name) {
        char letter = name == null || name.isEmpty() ? 0 : Character.toUpperCase(name.charAt(0));
        if (letterToBasePc(letter) < 0) {
            throw new IllegalArgumentException("Not a note name: " + name);
        }
        return letter;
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
                // Theoretical roots such as Bbb or F##.
                if (rootEnd < s.length() && s.charAt(rootEnd) == c) {
                    rootEnd++;
                }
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
        if (len < 1 || len > 3) {
            return false;
        }
        char letter = candidate.charAt(0);
        if (letter < 'A' || letter > 'G') {
            return false;
        }
        if (len == 1) {
            return true;
        }
        char acc = candidate.charAt(1);
        if (len == 3 && candidate.charAt(2) != acc) {
            return false;
        }
        return acc == 'b' || acc == '#' || acc == '\u266D' || acc == '\u266F';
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
