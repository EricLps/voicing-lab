package com.ericlopes.voicinglab.theory.lessons;

import java.util.Collection;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;

/** Filters late notes of the chord just accepted, so they do not count against the next one. */
final class EchoGuard {

    static final long WINDOW_MS = 600;

    private final LongSupplier clock;
    private Set<Integer> pitchClasses = Set.of();
    private long armedAt;

    EchoGuard(LongSupplier clockMs) {
        this.clock = clockMs;
    }

    void arm(Collection<Integer> midiNotes) {
        pitchClasses = midiNotes.stream().map(m -> Math.floorMod(m, 12)).collect(Collectors.toUnmodifiableSet());
        armedAt = clock.getAsLong();
    }

    void disarm() {
        pitchClasses = Set.of();
    }

    boolean isEcho(int midi) {
        return pitchClasses.contains(Math.floorMod(midi, 12)) && clock.getAsLong() - armedAt < WINDOW_MS;
    }

    /** Monotonic default clock in milliseconds. */
    static long systemMillis() {
        return System.nanoTime() / 1_000_000L;
    }
}
