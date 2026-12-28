package com.ericlopes.voicinglab.theory.lessons;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Progress on the 216 trail chords. A chord is mastered after three recalls from memory, two passes inside a
 * progression and one unaided exercise. A recall counts again only after another chord was played, and a chord
 * just recalled comes back a few chords later. Not thread-safe: use it from one thread.
 */
public final class ChordMastery {

    /** Outcome of a played chord: whether progress changed, and the sentence to show. */
    public record Result(boolean counted, String message) {
    }

    private record Return(ChordKey key, int dueTurn) {
    }

    private static final int RETURN_AFTER_TURNS = 3;
    private static final int ROOT_JUMP = 7;

    private final Map<ChordKey, MasteryProgress> progress = new LinkedHashMap<>();
    private final List<Return> returns = new ArrayList<>();
    private final Runnable onChange;
    private ChordKey lastPlayed;
    private int turn;

    public ChordMastery() {
        this(Map.of(), () -> { });
    }

    /** Restores saved progress, ignoring unknown chords. {@code onChange} runs after every change worth saving. */
    public ChordMastery(Map<String, MasteryProgress> saved, Runnable onChange) {
        this.onChange = Objects.requireNonNull(onChange, "onChange");
        saved.forEach((id, value) -> {
            if (value != null && value.points() > 0) {
                ChordKey.parse(id).ifPresent(key -> progress.put(key, value));
            }
        });
    }

    /** Copy of the progress keyed by {@link ChordKey#id()}, for persistence. */
    public Map<String, MasteryProgress> snapshot() {
        Map<String, MasteryProgress> copy = new LinkedHashMap<>();
        progress.forEach((key, value) -> copy.put(key.id(), value));
        return copy;
    }

    public MasteryProgress progress(ChordKey key) {
        return progress.getOrDefault(key, MasteryProgress.NONE);
    }

    public boolean isMastered(ChordKey key) {
        return progress(key).mastered();
    }

    public int masteredCount() {
        return (int) progress.values().stream().filter(MasteryProgress::mastered).count();
    }

    /** Three chords to play in order for the progression requirement. */
    public static List<ChordKey> context(ChordKey key) {
        return key.quality().context(key.rootPc());
    }

    /** Position of the practised chord inside {@link #context(ChordKey)}. */
    public static int contextIndex(ChordKey key) {
        return key.quality().contextIndex();
    }

    /** Registers that the notes were shown, so the chord needs another one in between before counting. */
    public void notePeek(ChordKey key) {
        lastPlayed = key;
    }

    /** Registers the chord played alone. */
    public Result recordMemory(ChordKey key, boolean peeked) {
        MasteryProgress current = progress(key);
        boolean repeated = key.equals(lastPlayed);
        lastPlayed = key;
        if (peeked) {
            return new Result(false, "Certo, mas com as notas à mostra. Não conta desta vez.");
        }
        if (current.memory() >= MasteryProgress.MEMORY_GOAL) {
            return new Result(false, "Certo. A parte de memória já está completa.");
        }
        if (repeated) {
            return new Result(false, "Certo. Para contar de novo, monte outro acorde antes e volte.");
        }
        int memory = current.memory() + 1;
        returns.removeIf(r -> r.key().equals(key));
        if (memory < MasteryProgress.MEMORY_GOAL) {
            returns.add(new Return(key, turn + RETURN_AFTER_TURNS));
        }
        store(key, new MasteryProgress(memory, current.progression(), current.exercises()));
        return new Result(true, "Certo, de memória " + memory + " de " + MasteryProgress.MEMORY_GOAL + "."
                + (memory < MasteryProgress.MEMORY_GOAL ? " Ele volta daqui a pouco." : ""));
    }

    /** Registers a complete pass through the context of the chord. */
    public Result recordProgression(ChordKey key, boolean peeked) {
        if (peeked) {
            return new Result(false, "Passagem completa, mas com as notas à mostra. Refaça sem ver para contar.");
        }
        MasteryProgress current = progress(key);
        if (current.progression() >= MasteryProgress.PROGRESSION_GOAL) {
            return new Result(false, "Passagem completa.");
        }
        int passes = current.progression() + 1;
        lastPlayed = key;
        store(key, new MasteryProgress(current.memory(), passes, current.exercises()));
        return new Result(true, "Passagem completa. Conta " + passes + " de "
                + MasteryProgress.PROGRESSION_GOAL + ".");
    }

    /** Credits chords answered without help in the exercises. */
    public void recordExercise(List<ChordKey> keys) {
        boolean changed = false;
        for (ChordKey key : keys) {
            MasteryProgress current = progress(key);
            if (current.exercises() < MasteryProgress.EXERCISES_GOAL) {
                progress.put(key, new MasteryProgress(current.memory(), current.progression(),
                        current.exercises() + 1));
                changed = true;
            }
        }
        if (changed) {
            onChange.run();
        }
    }

    /**
     * Chooses the chord after {@code current}: first one due to return, then the next in map order still missing
     * recalls, then any other one not mastered.
     */
    public ChordKey next(ChordKey current) {
        turn++;
        for (Return due : returns) {
            if (due.dueTurn() <= turn && !due.key().equals(current)) {
                returns.remove(due);
                return due.key();
            }
        }
        ChordKey unmastered = null;
        ChordKey candidate = current;
        for (int i = 1; i < 12 * TrailQuality.values().length; i++) {
            candidate = following(candidate);
            ChordKey key = candidate;
            if (returns.stream().anyMatch(r -> r.key().equals(key))) {
                continue;
            }
            if (progress(key).memory() < MasteryProgress.MEMORY_GOAL) {
                return key;
            }
            if (unmastered == null && !isMastered(key)) {
                unmastered = key;
            }
        }
        if (unmastered != null) {
            return unmastered;
        }
        for (Return early : returns) {
            if (!early.key().equals(current)) {
                returns.remove(early);
                return early.key();
            }
        }
        return following(current);
    }

    private static ChordKey following(ChordKey key) {
        TrailQuality[] all = TrailQuality.values();
        int index = key.quality().ordinal() + 1;
        return index < all.length
                ? new ChordKey(key.rootPc(), all[index])
                : new ChordKey((key.rootPc() + ROOT_JUMP) % 12, all[0]);
    }

    /** Clears the whole map. */
    public void reset() {
        progress.clear();
        returns.clear();
        lastPlayed = null;
        onChange.run();
    }

    private void store(ChordKey key, MasteryProgress value) {
        progress.put(key, value);
        onChange.run();
    }
}
