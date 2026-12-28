package com.ericlopes.voicinglab.theory.lessons;

import java.util.ArrayList;
import java.util.List;

/** Notes held on the virtual piano. A second press of the same key releases it. */
final class PressedNotes {

    private final List<Integer> notes = new ArrayList<>();

    void toggle(int midi) {
        if (!notes.remove(Integer.valueOf(midi))) {
            notes.add(midi);
        }
    }

    void replace(int midi) {
        notes.clear();
        notes.add(midi);
    }

    void clear() {
        notes.clear();
    }

    boolean isEmpty() {
        return notes.isEmpty();
    }

    /** Notes in the order they were pressed. */
    List<Integer> view() {
        return List.copyOf(notes);
    }

    static String wrongNotes(int count) {
        return count == 1 ? "Uma nota não faz parte." : count + " notas não fazem parte.";
    }

    static void requireMidi(int midi) {
        if (midi < 0 || midi > 127) {
            throw new IllegalArgumentException("Invalid MIDI note: " + midi);
        }
    }
}
