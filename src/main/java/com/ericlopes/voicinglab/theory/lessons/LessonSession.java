package com.ericlopes.voicinglab.theory.lessons;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * State of the lessons screen: which lessons are open, the current card, and the challenge that has to be solved
 * before moving on. The exam itself runs in {@link ExerciseSession}. Knows nothing about Swing.
 */
public final class LessonSession {

    /** What the main button did, or what the caller has to do next. */
    public enum Advance {
        /** The challenge of this card started; send notes to {@link #playNote(int)}. */
        CHALLENGE_STARTED,
        /** The next card is showing. */
        CARD_CHANGED,
        /** The cards are over: call {@link ExerciseSession#startExam(int)} with {@link #lessonIndex()}. */
        START_EXAM,
        /** Nothing happened: the challenge is still open or no lesson is open. */
        BLOCKED
    }

    private final LessonCatalog catalog;
    private final TheoryProgress progress;
    private final PressedNotes pressed = new PressedNotes();

    private int keyPc;
    private Lesson lesson;
    private int cardIndex;
    private RenderedCard card;
    private boolean challengeActive;
    private boolean challengeJustSolved;
    private String message = "";

    public LessonSession(LessonCatalog catalog, TheoryProgress progress) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.progress = Objects.requireNonNull(progress, "progress");
    }

    // --- Index of lessons ---

    public LessonCatalog catalog() {
        return catalog;
    }

    public boolean isUnlocked(int index) {
        return progress.isUnlocked(catalog, index);
    }

    public boolean isCompleted(int index) {
        return progress.isCompleted(catalog.lesson(index));
    }

    public int completedCount() {
        return (int) catalog.lessons().stream().filter(progress::isCompleted).count();
    }

    public String summary() {
        return completedCount() + " de " + catalog.size() + " lições concluídas";
    }

    /** Explains how to open a locked lesson. */
    public String lockMessage(int index) {
        return "Conclua a lição " + index + " para abrir esta";
    }

    public boolean isFreeMode() {
        return progress.isFreeMode();
    }

    /** In free mode every lesson is open. */
    public void setFreeMode(boolean free) {
        progress.setFreeMode(free);
    }

    // --- Navigation ---

    /** Opens a lesson at its first card. Returns false, changing nothing, when it is locked. */
    public boolean open(int index) {
        if (!isUnlocked(index)) {
            return false;
        }
        lesson = catalog.lesson(index);
        showCard(0);
        return true;
    }

    /** Opens a lesson where the user left it: the card after the last solved challenge. */
    public boolean resume(int index) {
        if (!open(index)) {
            return false;
        }
        if (!isCompleted(index)) {
            for (int i = cardCount() - 1; i >= 0; i--) {
                if (progress.isChallengeSolved(lesson, i)) {
                    showCard(Math.min(i + 1, cardCount() - 1));
                    break;
                }
            }
        }
        return true;
    }

    /** Goes back to the index of lessons. */
    public void close() {
        lesson = null;
        card = null;
        cardIndex = 0;
        leaveChallenge();
    }

    public boolean isOpen() {
        return lesson != null;
    }

    public Optional<Lesson> lesson() {
        return Optional.ofNullable(lesson);
    }

    /** Index of the open lesson, or -1. */
    public int lessonIndex() {
        return lesson == null ? -1 : lesson.index();
    }

    public int cardIndex() {
        return cardIndex;
    }

    public int cardCount() {
        return lesson == null ? 0 : lesson.cards().size();
    }

    /** Current card resolved for the chosen key, or null when no lesson is open. */
    public RenderedCard card() {
        return card;
    }

    public int keyPc() {
        return keyPc;
    }

    /** Changes the key of the cards and restarts a running challenge. Cards fixed to C are not affected. */
    public void setKey(int newKeyPc) {
        int wrapped = Math.floorMod(newKeyPc, 12);
        if (wrapped == keyPc) {
            return;
        }
        keyPc = wrapped;
        if (card == null || card.keyFixed()) {
            return;
        }
        card = LessonRenderer.render(lesson.cards().get(cardIndex), keyPc);
        pressed.clear();
        message = "";
        if (challengeJustSolved) {
            leaveChallenge();
        }
    }

    public boolean canGoBack() {
        return lesson != null && cardIndex > 0;
    }

    public void previousCard() {
        if (canGoBack()) {
            showCard(cardIndex - 1);
        }
    }

    /** Main button: starts the challenge, moves to the next card or asks for the exam. */
    public Advance advance() {
        if (lesson == null || (challengeActive && !isChallengeSolved())) {
            return Advance.BLOCKED;
        }
        if (!isChallengeSolved()) {
            challengeActive = true;
            pressed.clear();
            message = "";
            return Advance.CHALLENGE_STARTED;
        }
        if (cardIndex < cardCount() - 1) {
            showCard(cardIndex + 1);
            return Advance.CARD_CHANGED;
        }
        return Advance.START_EXAM;
    }

    /** Label of the main button; empty while the challenge waits for an answer. */
    public String advanceLabel() {
        if (lesson == null || (challengeActive && !isChallengeSolved())) {
            return "";
        }
        if (!isChallengeSolved()) {
            return "Sua vez";
        }
        if (cardIndex < cardCount() - 1) {
            return "Continuar";
        }
        return progress.isCompleted(lesson) ? "Refazer a prova" : "Fazer a prova";
    }

    /** True when the shortcut straight to the exam makes sense, whatever challenges are still unsolved. */
    public boolean canSkipToExam() {
        return lesson != null && !progress.isCompleted(lesson) && cardIndex < cardCount() - 1;
    }

    private void showCard(int index) {
        cardIndex = index;
        card = LessonRenderer.render(lesson.cards().get(index), keyPc);
        leaveChallenge();
    }

    // --- Challenge ---

    /** True when the card has no challenge or it was already solved, now or in the past. */
    public boolean isChallengeSolved() {
        return lesson != null && (!card.hasChallenge() || progress.isChallengeSolved(lesson, cardIndex));
    }

    /** True from the start of the challenge until the card changes or the user goes back to the examples. */
    public boolean isChallengeActive() {
        return challengeActive;
    }

    /** Leaves the challenge and shows the examples again. */
    public void leaveChallenge() {
        challengeActive = false;
        challengeJustSolved = false;
        message = "";
        pressed.clear();
    }

    /** Handles a key press during the challenge. Pressing a held key again releases it. */
    public NoteResult playNote(int midi) {
        PressedNotes.requireMidi(midi);
        if (!challengeActive || challengeJustSolved) {
            return NoteResult.IGNORED;
        }
        pressed.toggle(midi);
        RenderedChallenge challenge = card.challenge();
        List<Integer> notes = pressed.view();
        int wrong = (int) notes.stream().filter(m -> toneFor(m).isEmpty()).count();
        boolean all = challenge.tones().stream()
                .allMatch(t -> notes.stream().anyMatch(m -> Math.floorMod(m, 12) == t.pc()));
        if (wrong > 0) {
            message = PressedNotes.wrongNotes(wrong);
        } else if (!all) {
            message = notes.isEmpty() ? "" : "Boa, continue.";
        } else if (challenge.bassRequired() && Math.floorMod(lowest(notes), 12) != challenge.tones().get(0).pc()) {
            message = "Notas certas. Falta acertar a mais grave.";
        } else {
            message = "Certo! "
                    + challenge.tones().stream().map(LessonTone::name).collect(Collectors.joining(" "));
            challengeJustSolved = true;
            progress.solveChallenge(lesson, cardIndex);
            return NoteResult.COMPLETED;
        }
        return NoteResult.PENDING;
    }

    private static int lowest(List<Integer> notes) {
        return notes.stream().mapToInt(Integer::intValue).min().orElseThrow();
    }

    /** Releases every pressed note of an unsolved challenge. */
    public void clearPressed() {
        if (!challengeJustSolved) {
            pressed.clear();
            message = "";
        }
    }

    /** Pressed MIDI notes in the order they were played. */
    public List<Integer> pressed() {
        return pressed.view();
    }

    /** Tone of the challenge that {@code midi} plays, in any octave; empty when it does not belong. */
    public Optional<LessonTone> toneFor(int midi) {
        if (card == null || !card.hasChallenge()) {
            return Optional.empty();
        }
        return card.challenge().tones().stream().filter(t -> t.pc() == Math.floorMod(midi, 12)).findFirst();
    }

    /** Feedback of the challenge. */
    public String message() {
        return message;
    }
}
