package com.ericlopes.voicinglab.theory.lessons;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * State of the trail screen for one chord: played alone from memory, or inside a three-chord progression whose
 * neighbours are shown. Knows nothing about Swing.
 */
public final class TrailSession {

    private final ChordMastery mastery;
    private final EchoGuard echo;
    private final PressedNotes pressed = new PressedNotes();

    private ChordKey selected = new ChordKey(0, TrailQuality.MAJ);
    private boolean progressionMode;
    private int stepIndex;
    private boolean notesShown;
    private boolean peeked;
    private boolean done;
    private String resultMessage = "";

    public TrailSession(ChordMastery mastery) {
        this(mastery, EchoGuard::systemMillis);
    }

    /** Constructor with an injectable monotonic clock in milliseconds. */
    public TrailSession(ChordMastery mastery, LongSupplier clockMs) {
        this.mastery = Objects.requireNonNull(mastery, "mastery");
        this.echo = new EchoGuard(Objects.requireNonNull(clockMs, "clockMs"));
    }

    /** Selects a square of the map, to be played alone. */
    public void select(ChordKey key) {
        selected = Objects.requireNonNull(key, "key");
        progressionMode = false;
        restart();
    }

    /** Switches between the chord alone and its progression. */
    public void setProgressionMode(boolean progression) {
        progressionMode = progression;
        restart();
    }

    /** Starts the current chord or progression again. */
    public void restart() {
        stepIndex = 0;
        notesShown = false;
        peeked = false;
        done = false;
        resultMessage = "";
        pressed.clear();
        echo.disarm();
    }

    public ChordKey selected() {
        return selected;
    }

    public MasteryProgress progress() {
        return mastery.progress(selected);
    }

    public boolean isProgressionMode() {
        return progressionMode;
    }

    /** Chords to play in order: just the selected one, or the three of its progression. */
    public List<ChordKey> chords() {
        return progressionMode ? ChordMastery.context(selected) : List.of(selected);
    }

    public int stepIndex() {
        return stepIndex;
    }

    public boolean isStepDone(int index) {
        return done || index < stepIndex;
    }

    public ChordKey currentChord() {
        return chords().get(stepIndex);
    }

    /** True for a neighbour of the progression, whose notes are always indicated. */
    public boolean isGuided() {
        return progressionMode && stepIndex != ChordMastery.contextIndex(selected);
    }

    /** True when the notes of {@link #currentChord()} should be visible. */
    public boolean areNotesVisible() {
        return notesShown || done || isGuided();
    }

    /** Shows or hides the notes. Seeing the practised chord before playing it spoils this attempt. */
    public void toggleNotes() {
        notesShown = !notesShown;
        if (notesShown && !done && !isGuided()) {
            peeked = true;
            mastery.notePeek(selected);
        }
    }

    public boolean isNotesShown() {
        return notesShown;
    }

    public boolean isDone() {
        return done;
    }

    /** Handles a key press. Pressing a held key again releases it. */
    public NoteResult playNote(int midi) {
        PressedNotes.requireMidi(midi);
        if (done || echo.isEcho(midi, toneFor(midi).isPresent())) {
            return NoteResult.IGNORED;
        }
        pressed.toggle(midi);
        if (!isSolved()) {
            return NoteResult.PENDING;
        }
        if (stepIndex < chords().size() - 1) {
            echo.arm(pressed.view());
            pressed.clear();
            stepIndex++;
            notesShown = false;
            return NoteResult.STEP_COMPLETED;
        }
        ChordMastery.Result result = progressionMode
                ? mastery.recordProgression(selected, peeked)
                : mastery.recordMemory(selected, peeked);
        resultMessage = result.message();
        done = true;
        return NoteResult.COMPLETED;
    }

    private boolean isSolved() {
        List<Integer> notes = pressed.view();
        if (notes.isEmpty() || !coversAll(notes) || notes.stream().anyMatch(m -> toneFor(m).isEmpty())) {
            return false;
        }
        int lowest = notes.stream().mapToInt(Integer::intValue).min().orElseThrow();
        return !currentChord().quality().bassRequired()
                || Math.floorMod(lowest, 12) == currentChord().tones().get(0).pc();
    }

    private boolean coversAll(List<Integer> notes) {
        return matched(notes) == currentChord().tones().size();
    }

    private int matched(List<Integer> notes) {
        return (int) currentChord().tones().stream()
                .filter(t -> notes.stream().anyMatch(m -> Math.floorMod(m, 12) == t.pc())).count();
    }

    /** Releases every pressed note. */
    public void clearPressed() {
        if (!done) {
            pressed.clear();
        }
    }

    public List<Integer> pressed() {
        return pressed.view();
    }

    /** Tone of the current chord that {@code midi} plays, in any octave. */
    public Optional<LessonTone> toneFor(int midi) {
        return currentChord().tones().stream().filter(t -> t.pc() == Math.floorMod(midi, 12)).findFirst();
    }

    /** Repeats an unfinished progression requirement, or moves to the next chord of the trail. */
    public void next() {
        if (shouldRepeat()) {
            restart();
        } else {
            select(mastery.next(selected));
        }
    }

    public String nextLabel() {
        return shouldRepeat() ? "Tocar de novo" : "Próximo";
    }

    private boolean shouldRepeat() {
        return progressionMode && done && progress().progression() < MasteryProgress.PROGRESSION_GOAL;
    }

    /** {@code Dominado} or {@code 4 de 6 etapas}. */
    public String progressText() {
        MasteryProgress value = progress();
        return value.mastered() ? "Dominado" : value.points() + " de " + MasteryProgress.TOTAL + " etapas";
    }

    /** Sentence for the current state. */
    public String message() {
        if (done) {
            return resultMessage;
        }
        List<Integer> notes = pressed.view();
        if (!notes.isEmpty()) {
            boolean onlyBassWrong = coversAll(notes) && notes.stream().allMatch(m -> toneFor(m).isPresent());
            int size = currentChord().tones().size();
            return matched(notes) + " de " + size + " notas certas"
                    + (onlyBassWrong ? ". A terça precisa ser a mais grave." : "");
        }
        if (!progressionMode) {
            return "Monte sem ver as notas.";
        }
        return isGuided()
                ? "Toque " + currentChord().symbol() + ", as notas estão indicadas."
                : "Agora " + currentChord().symbol() + ", de memória.";
    }
}
