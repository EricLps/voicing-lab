package com.ericlopes.voicinglab.theory;

import java.util.List;
import java.util.Objects;

/**
 * Immutable voiced chord with full MIDI realization, interval metadata, and hand assignments.
 */
public record VoicedChord(
        int rootPc,
        ChordQuality quality,
        VoicingStyle voicingStyle,
        String symbol,
        String formula,
        String vibe,
        List<String> styles,
        String handTrick,
        String tip,
        String roman,
        List<ChordTone> tones,
        int[] midiNotes,
        int[] pitchClasses,
        List<String> noteNames
) {
    public VoicedChord {
        Objects.requireNonNull(quality, "quality");
        Objects.requireNonNull(voicingStyle, "voicingStyle");
        Objects.requireNonNull(symbol, "symbol");
        Objects.requireNonNull(formula, "formula");
        Objects.requireNonNull(vibe, "vibe");
        styles = List.copyOf(Objects.requireNonNull(styles, "styles"));
        Objects.requireNonNull(handTrick, "handTrick");
        Objects.requireNonNull(tip, "tip");
        roman = roman == null ? "" : roman;
        tones = List.copyOf(Objects.requireNonNull(tones, "tones"));
        midiNotes = Objects.requireNonNull(midiNotes, "midiNotes").clone();
        pitchClasses = Objects.requireNonNull(pitchClasses, "pitchClasses").clone();
        noteNames = List.copyOf(Objects.requireNonNull(noteNames, "noteNames"));
    }

    @Override
    public int[] midiNotes() {
        return midiNotes.clone();
    }

    @Override
    public int[] pitchClasses() {
        return pitchClasses.clone();
    }

    public int bassMidi() {
        return midiNotes.length == 0 ? -1 : midiNotes[0];
    }

    public int topMidi() {
        return midiNotes.length == 0 ? -1 : midiNotes[midiNotes.length - 1];
    }
}
