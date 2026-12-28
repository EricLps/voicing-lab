package com.ericlopes.voicinglab.theory.lessons;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Turns scale degrees ({@code 1}, {@code b7}, {@code #11}, {@code 7M}) into pitches and correctly spelled
 * note names. Every name keeps the letter its degree asks for, so the third of Db is F and the b7 of C is Bb.
 */
public final class DegreeSpeller {

    /** Lowest and highest MIDI keys of the on-screen piano. */
    public static final int LOWEST_MIDI = 41;
    public static final int HIGHEST_MIDI = 76;

    private static final List<String> KEY_NAMES =
            List.of("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B");
    private static final String LETTERS = "CDEFGAB";
    private static final int[] LETTER_PCS = {0, 2, 4, 5, 7, 9, 11};

    private static final Map<String, Integer> SEMITONES = Map.ofEntries(
            Map.entry("1", 0), Map.entry("b2", 1), Map.entry("#1", 1), Map.entry("2", 2), Map.entry("#2", 3),
            Map.entry("b3", 3), Map.entry("3", 4), Map.entry("4", 5), Map.entry("#4", 6), Map.entry("b5", 6),
            Map.entry("5", 7), Map.entry("#5", 8), Map.entry("b6", 8), Map.entry("6", 9), Map.entry("#6", 10),
            Map.entry("b7", 10), Map.entry("7M", 11), Map.entry("8", 12), Map.entry("b9", 1), Map.entry("9", 2),
            Map.entry("#9", 3), Map.entry("11", 5), Map.entry("#11", 6), Map.entry("b13", 8), Map.entry("13", 9));

    private DegreeSpeller() {
    }

    /** Names of the twelve keys, indexed by pitch class. */
    public static List<String> keyNames() {
        return KEY_NAMES;
    }

    public static String keyName(int pc) {
        return KEY_NAMES.get(Math.floorMod(pc, 12));
    }

    public static boolean isDegree(String degree) {
        return degree != null && SEMITONES.containsKey(degree);
    }

    /** Semitones from the tonic inside the octave; {@code 8} is 12 and {@code 9} is 2. */
    public static int semitones(String degree) {
        Integer value = degree == null ? null : SEMITONES.get(degree);
        if (value == null) {
            throw new IllegalArgumentException("Unknown scale degree: " + degree);
        }
        return value;
    }

    /** True for degrees counted past the octave, such as {@code b9} or {@code 13}. */
    public static boolean isCompound(String degree) {
        semitones(degree);
        return number(degree) > 8;
    }

    /** Letters to walk from the tonic: 0 for 1 and 8, 1 for 2 and 9, and so on. */
    public static int stepOf(String degree) {
        semitones(degree);
        return (number(degree) - 1) % 7;
    }

    private static int number(String degree) {
        return Integer.parseInt(degree.replaceAll("[^0-9]", ""));
    }

    /** Spells {@code pc} with the letter found {@code step} letters above the tonic's letter. */
    public static String spell(String tonic, int step, int pc) {
        int letter = Math.floorMod(LETTERS.indexOf(tonic.charAt(0)) + step, 7);
        int accidental = Math.floorMod(pc - LETTER_PCS[letter] + 6, 12) - 6;
        return LETTERS.charAt(letter) + (accidental > 0 ? "#" : "b").repeat(Math.abs(accidental));
    }

    /** Name of a degree in the given key. */
    public static String nameOf(int keyPc, String degree) {
        return spell(keyName(keyPc), stepOf(degree), Math.floorMod(keyPc + semitones(degree), 12));
    }

    /** MIDI key used as the tonic when an exercise marks it on the piano. */
    public static int rootMidi(int rootPc) {
        int pc = Math.floorMod(rootPc, 12);
        return (pc > 7 ? 36 : 48) + pc;
    }

    /**
     * Resolves degrees separated by spaces into ascending tones that fit the on-screen piano.
     * When every degree is compound the group sounds in the octave above, so a lone 9 is not a 2.
     */
    public static List<LessonTone> tones(int rootPc, String rootName, String degrees) {
        List<LessonTone> raw = unfitted(rootPc, rootName, degrees);
        return overflows(raw) && canDrop(raw) ? dropOctave(raw) : raw;
    }

    /** Resolves chords played in sequence, moving all of them together when one would leave the piano. */
    public static List<List<LessonTone>> sequence(int rootPc, String rootName, List<String> chords) {
        List<List<LessonTone>> raw = new ArrayList<>();
        for (String chord : chords) {
            raw.add(unfitted(rootPc, rootName, chord));
        }
        boolean anyOverflow = raw.stream().anyMatch(DegreeSpeller::overflows);
        if (!anyOverflow) {
            return List.copyOf(raw);
        }
        if (raw.stream().allMatch(DegreeSpeller::canDrop)) {
            return raw.stream().map(DegreeSpeller::dropOctave).toList();
        }
        return raw.stream().map(c -> overflows(c) && canDrop(c) ? dropOctave(c) : c).toList();
    }

    private static List<LessonTone> unfitted(int rootPc, String rootName, String degrees) {
        List<String> parts = Arrays.asList(degrees.trim().split("\\s+"));
        boolean allCompound = parts.stream().allMatch(DegreeSpeller::isCompound);
        int base = rootMidi(rootPc) + (allCompound ? 12 : 0);
        List<LessonTone> tones = new ArrayList<>(parts.size());
        int previous = -1;
        for (String degree : parts) {
            int midi = base + semitones(degree);
            while (midi <= previous) {
                midi += 12;
            }
            previous = midi;
            tones.add(new LessonTone(midi, degree, spell(rootName, stepOf(degree), Math.floorMod(midi, 12))));
        }
        return Collections.unmodifiableList(tones);
    }

    private static boolean overflows(List<LessonTone> tones) {
        return tones.get(tones.size() - 1).midi() > HIGHEST_MIDI;
    }

    private static boolean canDrop(List<LessonTone> tones) {
        return tones.get(0).midi() - 12 >= LOWEST_MIDI;
    }

    private static List<LessonTone> dropOctave(List<LessonTone> tones) {
        return tones.stream().map(t -> new LessonTone(t.midi() - 12, t.degree(), t.name())).toList();
    }
}
