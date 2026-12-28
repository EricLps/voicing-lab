package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.lessons.PlaybackStyle;
import com.ericlopes.voicinglab.theory.lessons.RenderedExample;
import com.ericlopes.voicinglab.theory.lessons.ScheduledNote;
import com.ericlopes.voicinglab.ui.AppController;

import javax.swing.Timer;
import java.util.List;
import java.util.Objects;

/** Plays a lesson example with a single timer and reports what has to be lit at each moment. */
final class ExamplePlayer {

    /** Receives the chord that is sounding and how many of its tones have already started. */
    interface Listener {
        void onStep(int chordIndex, int tones);
    }

    private final AppController controller;
    private final Listener listener;
    private final Timer timer;
    private List<ScheduledNote> notes = List.of();
    private boolean oneByOne;
    private int next;
    private long startedAt;

    ExamplePlayer(AppController controller, Listener listener) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.listener = Objects.requireNonNull(listener, "listener");
        this.timer = new Timer(0, e -> advance());
        this.timer.setRepeats(false);
    }

    void play(RenderedExample example) {
        stop();
        notes = example.schedule();
        oneByOne = example.style() == PlaybackStyle.SCALE;
        next = 0;
        startedAt = System.nanoTime();
        advance();
    }

    private void advance() {
        long elapsed = (System.nanoTime() - startedAt) / 1_000_000L;
        while (next < notes.size() && notes.get(next).startMs() <= elapsed) {
            ScheduledNote note = notes.get(next++);
            controller.playNote(note.midi(), note.durationMs() / 1000.0);
            int chord = note.chordIndex();
            int started = (int) notes.subList(0, next).stream().filter(n -> n.chordIndex() == chord).count();
            if (oneByOne) {
                listener.onStep(chord, started);
            } else if (started == 1) {
                listener.onStep(chord, Integer.MAX_VALUE);
            }
        }
        if (next < notes.size()) {
            timer.setInitialDelay((int) Math.max(1, notes.get(next).startMs() - elapsed));
            timer.restart();
        }
    }

    void stop() {
        timer.stop();
        next = notes.size();
    }

    boolean isRunning() {
        return timer.isRunning();
    }
}
