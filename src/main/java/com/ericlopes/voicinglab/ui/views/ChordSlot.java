package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.VoicingStyle;
import com.ericlopes.voicinglab.ui.AppController;

import java.util.Locale;
import java.util.Objects;

/**
 * One chord of a progression, kept as a distance from the tonic so that it follows the key.
 */
record ChordSlot(int offset, ChordQuality quality, VoicingStyle voicing) {

    private static final String[] NUMERALS = {
            "I", "bII", "II", "bIII", "III", "IV", "bV", "V", "bVI", "VI", "bVII", "VII"
    };

    ChordSlot {
        offset = NoteName.wrapPc(offset);
        Objects.requireNonNull(quality, "quality");
        voicing = voicing == null ? VoicingStyle.ABERTO : voicing;
    }

    ChordSlot(int offset, ChordQuality quality) {
        this(offset, quality, VoicingStyle.ABERTO);
    }

    static ChordSlot of(SavedChordEntry e) {
        return new ChordSlot(e.getOffset(), ChordQuality.fromKey(e.getQualityKey()).orElse(ChordQuality.MAJ9),
                parseVoicing(e.getVoicingName()));
    }

    SavedChordEntry toEntry() {
        return new SavedChordEntry(offset, quality.key(), voicing.name(),
                CurriculumCatalog.detectHarmonicFunction(offset, quality).name());
    }

    int rootPc(AppController controller) {
        return NoteName.wrapPc(controller.getKeyPc() + offset);
    }

    /** The chord in the current key and notation, with its root spelled inside that key. */
    VoicedChord voice(AppController controller) {
        return VoicingEngine.applyVoicing(rootName(controller.getKeyPc(), offset, controller.getAccidentalMode()),
                quality, voicing, controller.getNotationStyle(), roman(), null);
    }

    String symbol(AppController controller) {
        return quality.formatSymbol(rootName(controller.getKeyPc(), offset, controller.getAccidentalMode()),
                controller.getNotationStyle());
    }

    /** Degree of the chord: lower case when its third is minor. */
    String roman() {
        String numeral = NUMERALS[offset];
        return isMinor(quality) ? numeral.toLowerCase(Locale.ROOT) : numeral;
    }

    static boolean isMinor(ChordQuality q) {
        return switch (q) {
            case MIN, M7, M9, M11, MIN_MAJ9 -> true;
            default -> false;
        };
    }

    static String rootName(int keyPc, int offset, AccidentalMode mode) {
        return NoteName.rootInKey(keyPc, NoteName.wrapPc(keyPc + offset), mode);
    }

    private static VoicingStyle parseVoicing(String raw) {
        if (raw != null) {
            for (VoicingStyle style : VoicingStyle.values()) {
                if (style.name().equalsIgnoreCase(raw.trim())) {
                    return style;
                }
            }
        }
        return VoicingStyle.ABERTO;
    }
}
