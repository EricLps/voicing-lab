package com.ericlopes.voicinglab.midi;

/**
 * Callback interface for incoming MIDI note events.
 * Implementations invoked by {@link MidiInputManager} are called on the Swing EDT.
 */
public interface MidiNoteListener {

    void onNoteOn(int midi, int velocity);

    void onNoteOff(int midi);
}
