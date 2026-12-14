package com.ericlopes.voicinglab.theory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Safe parser for chord progressions and ear-training answers in BR, US, and Jazz notations.
 */
public final class ChordParser {

    public static final int MAX_INPUT_LENGTH = 512;
    public static final int MAX_CHORDS = 8;

    private static final int MAX_TOKEN_LENGTH = 32;

    private ChordParser() {
    }

    public record ParsedChord(int rootPc, ChordQuality quality, String originalToken) {
    }

    /**
     * Normalizes a quality suffix across BR, US, and Jazz notations into a {@link ChordQuality}.
     */
    public static Optional<ChordQuality> normalizeQuality(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        if (raw.length() > MAX_TOKEN_LENGTH) {
            return Optional.empty();
        }
        if (hasControlChars(raw)) {
            return Optional.empty();
        }

        String s = raw.trim().replace(" ", "");
        if (s.isEmpty()) {
            return Optional.of(ChordQuality.MAJ);
        }

        // Preserve case-sensitive distinctions (M vs m) for exact matches first.
        ChordQuality exact = switch (s) {
            case "M", "maj" -> ChordQuality.MAJ;
            case "m", "-", "min" -> ChordQuality.MIN;
            case "7" -> ChordQuality.DOM7;
            case "7M", "maj7", "M7", "Δ7", "Δ", "ma7" -> ChordQuality.MAJ7;
            case "m7", "-7", "min7" -> ChordQuality.M7;
            case "7M(9)", "7M9", "7m(9)", "maj9", "M9", "Δ9", "maj7(9)", "7Madd9", "ma9" -> ChordQuality.MAJ9;
            case "m11", "-11", "min11", "m7(11)" -> ChordQuality.M11;
            case "(add9)", "add9", "add2", "(add2)" -> ChordQuality.ADD9;
            case "7M(#11)", "7M#11", "maj7#11", "maj7(#11)", "Δ7#11", "Δ7(#11)", "Δ#11" -> ChordQuality.MAJ7_SHARP11;
            case "7(13)", "13", "7add13", "7(9/13)" -> ChordQuality.DOM13;
            case "m7(9)", "m9", "-9", "min9", "m(9)", "m7/9" -> ChordQuality.M9;
            case "7(4/9)", "9sus4", "7sus4(9)", "sus9", "9sus", "7(9/4)", "7sus4" -> ChordQuality.SUS9;
            case "6(9)", "6/9", "69" -> ChordQuality.SIX_NINE;
            case "7(#9/b13)", "7#9b13", "7alt", "alt", "7(b13/#9)", "7b13#9", "7(#9)", "7(b13)" -> ChordQuality.ALT_7SHARP9B13;
            case "7(#11)", "7#11", "7(9/#11)", "9#11", "7b5" -> ChordQuality.DOM7_SHARP11;
            case "m7M(9)", "m(maj9)", "-Δ9", "mM9", "m(7M/9)", "m7M", "m(maj7)", "-Δ7" -> ChordQuality.MIN_MAJ9;
            case "sus2", "(sus2)", "2" -> ChordQuality.SUS2;
            case "7M/3", "maj7/3", "Δ7/3" -> ChordQuality.MAJ7_OVER_3;
            default -> null;
        };
        if (exact != null) {
            return Optional.of(exact);
        }

        // Handle case-insensitive common variants carefully.
        String lower = s.toLowerCase(Locale.ROOT);
        ChordQuality ci = switch (lower) {
            case "maj", "maior" -> ChordQuality.MAJ;
            case "min", "menor" -> ChordQuality.MIN;
            case "maj7", "ma7" -> ChordQuality.MAJ7;
            case "maj9", "ma9" -> ChordQuality.MAJ9;
            case "maj7#11", "maj7(#11)" -> ChordQuality.MAJ7_SHARP11;
            case "add9", "(add9)" -> ChordQuality.ADD9;
            case "sus2", "(sus2)" -> ChordQuality.SUS2;
            case "9sus4", "9sus", "7sus4", "7(4/9)", "sus9" -> ChordQuality.SUS9;
            case "7alt", "7#9b13", "7(#9/b13)" -> ChordQuality.ALT_7SHARP9B13;
            case "7#11", "7(#11)" -> ChordQuality.DOM7_SHARP11;
            case "7(13)", "13" -> ChordQuality.DOM13;
            case "6(9)", "6/9", "69" -> ChordQuality.SIX_NINE;
            case "m11", "min11" -> ChordQuality.M11;
            case "m9", "min9", "m7(9)" -> ChordQuality.M9;
            case "m7", "min7" -> ChordQuality.M7;
            case "m(maj9)", "mmaj9", "m7m(9)" -> ChordQuality.MIN_MAJ9;
            default -> null;
        };
        return Optional.ofNullable(ci);
    }

    /**
     * Parses up to {@link #MAX_CHORDS} chords from user text separated by spaces, commas, pipes, dashes, or arrows.
     * Returns an empty list for null, blank, control-character-laden, or oversized input (&gt; {@link #MAX_INPUT_LENGTH}).
     */
    public static List<ParsedChord> parseProgression(String raw) {
        if (raw == null || raw.isBlank() || raw.length() > MAX_INPUT_LENGTH) {
            return List.of();
        }
        if (hasControlChars(raw)) {
            return List.of();
        }

        List<ParsedChord> results = new ArrayList<>(MAX_CHORDS);
        int len = raw.length();
        int start = 0;

        while (start < len && results.size() < MAX_CHORDS) {
            while (start < len && isSeparator(raw.charAt(start))) {
                start++;
            }
            if (start >= len) {
                break;
            }
            int end = start;
            while (end < len && !isSeparator(raw.charAt(end))) {
                end++;
            }
            String token = raw.substring(start, end);
            start = end;

            parseSingleChord(token).ifPresent(results::add);
        }

        return List.copyOf(results);
    }

    public static Optional<ParsedChord> parseSingleChord(String token) {
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH || hasControlChars(token)) {
            return Optional.empty();
        }
        NoteName.ChordSymbolParts parts = NoteName.formatChordParts(token);
        if (parts.root().isEmpty()) {
            return Optional.empty();
        }
        int rootPc = NoteName.parseNotePc(parts.root());
        if (rootPc < 0) {
            return Optional.empty();
        }

        String qStr = parts.quality();
        String bassStr = parts.bass();
        Optional<ChordQuality> qualityOpt = normalizeQuality(qStr);
        if (qualityOpt.isEmpty()) {
            return Optional.empty();
        }
        ChordQuality quality = qualityOpt.get();

        if (!bassStr.isEmpty()) {
            int bassPc = NoteName.parseNotePc(bassStr);
            if (bassPc >= 0 && quality == ChordQuality.MAJ7 && NoteName.wrapPc(bassPc - rootPc) == 4) {
                quality = ChordQuality.MAJ7_OVER_3;
            }
        }
        return Optional.of(new ParsedChord(rootPc, quality, token.trim()));
    }

    /**
     * Checks whether a typed ear-training answer matches the target root and optional quality.
     */
    public static boolean matchesTypedAnswer(String raw, int targetRootPc, ChordQuality targetQualityOrNull) {
        if (raw == null || raw.isBlank() || raw.length() > MAX_TOKEN_LENGTH || hasControlChars(raw)) {
            return false;
        }
        String trimmed = raw.trim();
        int targetMod = NoteName.wrapPc(targetRootPc);

        if (targetQualityOrNull == null) {
            int pc = NoteName.parseNotePc(trimmed);
            return pc == targetMod;
        }

        Optional<ParsedChord> parsed = parseSingleChord(trimmed);
        if (parsed.isEmpty()) {
            return false;
        }
        ParsedChord p = parsed.get();
        return p.rootPc() == targetMod && p.quality() == targetQualityOrNull;
    }

    private static boolean isSeparator(char c) {
        return Character.isWhitespace(c)
                || c == ','
                || c == '|'
                || c == ';'
                || c == '\u2192' // -> arrow
                || c == '\u2014' // em dash
                || c == '\u2013'; // en dash
    }

    private static boolean hasControlChars(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 && c != '\t' && c != '\n' && c != '\r') {
                return true;
            }
            if (c == 0x7F) {
                return true;
            }
        }
        return false;
    }
}
