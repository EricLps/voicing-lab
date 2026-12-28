package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.lessons.LessonTone;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.PianoDockPanel.MarkState;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.IntFunction;

/** Piano marks of the study screens. */
final class StudyMarks {

    private StudyMarks() {
    }

    static List<Mark> tones(Collection<LessonTone> tones) {
        return tones.stream().map(t -> new Mark(t.midi(), t.degree(), t.name(), MarkState.LEFT)).toList();
    }

    /** Pressed notes: the ones that belong show their degree, the others are crossed out. */
    static List<Mark> pressed(Collection<Integer> notes, IntFunction<Optional<LessonTone>> toneFor) {
        return notes.stream().map(m -> toneFor.apply(m)
                .map(t -> new Mark(m, t.degree(), t.name(), MarkState.LEFT))
                .orElseGet(() -> new Mark(m, null, "fora", MarkState.WRONG))).toList();
    }

    /** Same as {@link #pressed}, coloured by the hand that usually plays that side of the keyboard. */
    static List<Mark> pressedByHand(Collection<Integer> notes, IntFunction<Optional<LessonTone>> toneFor,
                                    AccidentalMode accidentals) {
        return notes.stream().map(m -> toneFor.apply(m)
                .map(t -> new Mark(m, t.degree(), NoteName.format(m, accidentals),
                        m < PianoDockPanel.HAND_SPLIT ? MarkState.LEFT : MarkState.RIGHT))
                .orElseGet(() -> new Mark(m, null, "fora", MarkState.WRONG))).toList();
    }
}
