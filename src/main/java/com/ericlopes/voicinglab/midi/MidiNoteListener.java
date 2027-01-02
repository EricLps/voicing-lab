package com.ericlopes.voicinglab.midi;

/**
 * Callback interface for incoming MIDI note events.
 * Where an implementation runs is decided by {@link MidiInputManager}: the direct one on the MIDI
 * thread, the interface one on the executor it was given.
 */
public interface MidiNoteListener {

    void onNoteOn(int midi, int velocity);

    void onNoteOff(int midi);
}
