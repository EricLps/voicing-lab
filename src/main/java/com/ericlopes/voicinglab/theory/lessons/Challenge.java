package com.ericlopes.voicinglab.theory.lessons;

/** Raw challenge of a card. {@code ^} in the degrees requires the first one to be the lowest note. */
public record Challenge(String prompt, String degrees) {
}
