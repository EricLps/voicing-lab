package com.ericlopes.voicinglab.theory.lessons;

/** One key to press or light up, with the degree it plays and its spelled name. */
public record LessonTone(int midi, String degree, String name) {

    public int pc() {
        return Math.floorMod(midi, 12);
    }
}
