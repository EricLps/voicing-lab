package com.ericlopes.voicinglab.theory.lessons;

import java.util.Collection;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;

/**
 * Filters late notes of the chord just accepted, so they do not count against the next one. A key that
 * was already part of the accepted chord had to go up first, so playing it again is no echo when the note also
 * belongs to the next chord.
 */
final class EchoGuard {

    static final long WINDOW_MS = 600;

    private final LongSupplier clock;
    private Set<Integer> accepted = Set.of();
    private Set<Integer> pitchClasses = Set.of();
    private long armedAt;

    EchoGuard(LongSupplier clockMs) {
        this.clock = clockMs;
    }

    void arm(Collection<Integer> midiNotes) {
        accepted = Set.copyOf(midiNotes);
        pitchClasses = midiNotes.stream().map(m -> Math.floorMod(m, 12)).collect(Collectors.toUnmodifiableSet());
        armedAt = clock.getAsLong();
    }

    void disarm() {
        pitchClasses = Set.of();
    }

    /** {@code expected} tells whether the note belongs to the chord being asked now. */
    boolean isEcho(int midi, boolean expected) {
        if (expected && accepted.contains(midi)) {
            return false;
        }
        if (pitchClasses.contains(Math.floorMod(midi, 12))) {
            return clock.getAsLong() - armedAt < WINDOW_MS;
        }
        if (expected) {
            // The next chord has begun: from here on every note is meant for it.
            disarm();
        }
        return false;
    }

    /** Monotonic default clock in milliseconds. */
    static long systemMillis() {
        return System.nanoTime() / 1_000_000L;
    }
}
