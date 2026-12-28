package com.ericlopes.voicinglab.theory.lessons;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * One thing to play inside an exercise.
 *
 * @param rootPc         root the degrees are counted from
 * @param rootName       its spelled name
 * @param degrees        required degrees
 * @param optional       degrees accepted but not required; may be empty
 * @param name           name of the answer, or empty when it would give the question away
 * @param roman          roman numeral shown for the step, or empty
 * @param bassRequired   the first degree must be the lowest note played
 * @param exactOctave    the key itself matters, not only the note name
 * @param rootMarked     the root is marked on the piano as a starting point
 * @param credit         trail chord credited by an unaided answer, or null
 */
public record ExerciseStep(int rootPc, String rootName, String degrees, String optional, String name, String roman,
                           boolean bassRequired, boolean exactOctave, boolean rootMarked, ChordKey credit) {

    static ExerciseStep of(int rootPc, String rootName, String degrees, String name) {
        return new ExerciseStep(rootPc, rootName, degrees, "", name, "", false, false, false, null);
    }

    ExerciseStep withOptional(String value) {
        return new ExerciseStep(rootPc, rootName, degrees, value, name, roman, bassRequired, exactOctave,
                rootMarked, credit);
    }

    ExerciseStep withRoman(String value) {
        return new ExerciseStep(rootPc, rootName, degrees, optional, name, value, bassRequired, exactOctave,
                rootMarked, credit);
    }

    ExerciseStep withBass() {
        return new ExerciseStep(rootPc, rootName, degrees, optional, name, roman, true, exactOctave,
                rootMarked, credit);
    }

    ExerciseStep withExactOctave() {
        return new ExerciseStep(rootPc, rootName, degrees, optional, name, roman, bassRequired, true,
                rootMarked, credit);
    }

    ExerciseStep withMarkedRoot() {
        return new ExerciseStep(rootPc, rootName, degrees, optional, name, roman, bassRequired, exactOctave,
                true, credit);
    }

    ExerciseStep withCredit(ChordKey value) {
        return new ExerciseStep(rootPc, rootName, degrees, optional, name, roman, bassRequired, exactOctave,
                rootMarked, value);
    }

    /** Required tones, lowest first. */
    public List<LessonTone> tones() {
        return DegreeSpeller.tones(rootPc, rootName, degrees);
    }

    public List<LessonTone> optionalTones() {
        return optional.isEmpty() ? List.of() : DegreeSpeller.tones(rootPc, rootName, optional);
    }

    /** Required or optional tone with the same note name as {@code midi}. */
    public Optional<LessonTone> toneFor(int midi) {
        List<LessonTone> all = new ArrayList<>(tones());
        all.addAll(optionalTones());
        return all.stream().filter(t -> t.pc() == Math.floorMod(midi, 12)).findFirst();
    }

    /** True when {@code pressed} answers this step. */
    public boolean isSolvedBy(List<Integer> pressed) {
        List<LessonTone> required = tones();
        if (pressed.isEmpty() || !coversAll(pressed)) {
            return false;
        }
        if (!pressed.stream().allMatch(m -> toneFor(m).isPresent())) {
            return false;
        }
        int lowest = pressed.stream().mapToInt(Integer::intValue).min().orElseThrow();
        if (bassRequired && Math.floorMod(lowest, 12) != required.get(0).pc()) {
            return false;
        }
        return !exactOctave || pressed.get(0) == required.get(0).midi();
    }

    /** True when every required note name is being played, whatever else is pressed. */
    boolean coversAll(List<Integer> pressed) {
        return tones().stream().allMatch(t -> pressed.stream().anyMatch(m -> Math.floorMod(m, 12) == t.pc()));
    }
}
