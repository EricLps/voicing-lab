package com.ericlopes.voicinglab.ui.views;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * Tells a second try on a real keyboard from notes added one by one. The study sessions keep every pressed note
 * until it is pressed again, which suits the mouse; somebody who lifts a whole chord and plays it again expects to
 * start over instead of switching the old notes off.
 */
final class ChordGesture {

    private final Set<Integer> held = new HashSet<>();
    private boolean several;

    /**
     * Registers a key press.
     *
     * @param pressed notes the session still holds
     * @param wrong   tells the held notes that do not belong to the answer
     * @return true when the session must drop {@code pressed} before taking this note
     */
    boolean press(int midi, Collection<Integer> pressed, IntPredicate wrong) {
        boolean again = held.isEmpty() && several
                && (pressed.contains(midi) || pressed.stream().anyMatch(wrong::test));
        if (held.isEmpty()) {
            several = false;
        }
        held.add(midi);
        several |= held.size() > 1;
        return again;
    }

    void release(int midi) {
        held.remove(midi);
    }

    void reset() {
        held.clear();
        several = false;
    }
}
