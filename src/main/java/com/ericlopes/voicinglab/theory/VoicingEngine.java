package com.ericlopes.voicinglab.theory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Realizes {@link ChordQuality} templates into playable MIDI voicings inside [{@link NoteName#PIANO_MIN}, {@link NoteName#PIANO_MAX}].
 */
public final class VoicingEngine {

    private static final double TARGET_RH_AVG = 63.5;
    private static final double TARGET_LH_LOW = 48.0;
    private static final int LH_MAX_MIDI = 63;

    private VoicingEngine() {
    }

    public static List<ChordTone> buildTeacherTwoHandTones(int rootPc, ChordQuality q) {
        return buildTeacherTwoHandTones(rootPc, q, AccidentalMode.FLAT);
    }

    /**
     * Builds the canonical teacher two-hand open voicing: exactly 2 LH tones + 3 RH tones,
     * non-overlapping, strictly inside [{@link NoteName#PIANO_MIN}, {@link NoteName#PIANO_MAX}].
     */
    public static List<ChordTone> buildTeacherTwoHandTones(int rootPc, ChordQuality q, AccidentalMode acc) {
        return buildTeacherTwoHandTones(rootPc, q, NoteName.format(rootPc, acc));
    }

    private static List<ChordTone> buildTeacherTwoHandTones(int rootPc, ChordQuality q, String rootName) {
        Objects.requireNonNull(q, "quality");
        int rootMod = NoteName.wrapPc(rootPc);
        int[] lhOff = q.lhOffsetsRaw();
        int[] rhOff = q.rhOffsetsRaw();

        double bestScore = Double.POSITIVE_INFINITY;
        int[] bestLh = null;
        int[] bestRh = null;

        for (int oct = 0; oct < 2; oct++) {
            int base = (oct == 0 ? 36 : 48) + rootMod;
            int lh0 = base + lhOff[0];
            int lh1 = base + lhOff[1];
            if (lh0 < NoteName.PIANO_MIN || lh1 > LH_MAX_MIDI) {
                continue;
            }
            int lhSpan = lh1 - lh0;

            for (int rhShift = -2; rhShift <= 2; rhShift++) {
                int shift = rhShift * 12;
                int rh0 = base + rhOff[0] + shift;
                int rh1 = base + rhOff[1] + shift;
                int rh2 = base + rhOff[2] + shift;

                if (rh0 < NoteName.PIANO_MIN || rh2 > NoteName.PIANO_MAX) {
                    continue;
                }
                if (rh0 <= lh1) {
                    continue;
                }

                double rhAvg = (rh0 + rh1 + rh2) / 3.0;
                int gap = rh0 - lh1;

                double score = Math.abs(rhAvg - TARGET_RH_AVG) + Math.abs(lh0 - TARGET_LH_LOW) * 0.55;
                if (lhSpan <= 4 && lh0 < 48) {
                    score += 18.0;
                }
                if (rh2 > 74) {
                    score += (rh2 - 74) * 2.5;
                }
                if (gap > 16) {
                    score += (gap - 16) * 0.8;
                }

                if (score < bestScore) {
                    bestScore = score;
                    bestLh = new int[]{lh0, lh1};
                    bestRh = new int[]{rh0, rh1, rh2};
                }
            }
        }

        // Guaranteed fallback inside keyboard range if a future quality template ever pushes bounds.
        if (bestLh == null || bestRh == null) {
            int base = 48 + rootMod;
            bestLh = new int[]{clampMidi(base + lhOff[0]), clampMidi(base + lhOff[1])};
            bestRh = new int[]{
                    clampMidi(base + rhOff[0]),
                    clampMidi(base + rhOff[1]),
                    clampMidi(base + rhOff[2])
            };
        }

        List<ChordTone> tones = new ArrayList<>(5);
        for (int i = 0; i < bestLh.length; i++) {
            tones.add(makeTone(bestLh[i], rootMod, lhOff[i], q, rootName, Hand.LH));
        }
        for (int i = 0; i < bestRh.length; i++) {
            tones.add(makeTone(bestRh[i], rootMod, rhOff[i], q, rootName, Hand.RH));
        }
        return tones;
    }

    /**
     * Realizes a chord. The root is spelled from the roman numeral when there is one, otherwise by the
     * accidental mode; every other note takes the letter of its degree above that root.
     */
    public static VoicedChord applyVoicing(
            int rootPc,
            ChordQuality q,
            VoicingStyle style,
            AccidentalMode acc,
            NotationStyle not,
            String roman,
            String tipOverride
    ) {
        return applyVoicing(NoteName.rootFromRoman(roman, rootPc, acc), q, style, not, roman, tipOverride);
    }

    /**
     * Realizes a chord over an already spelled root, such as {@code "F#"} or {@code "Cb"}.
     */
    public static VoicedChord applyVoicing(
            String rootName,
            ChordQuality q,
            VoicingStyle style,
            NotationStyle not,
            String roman,
            String tipOverride
    ) {
        Objects.requireNonNull(q, "quality");
        VoicingStyle safeStyle = style == null ? VoicingStyle.ABERTO : style;
        int rootMod = NoteName.parseNotePc(rootName);
        if (rootMod < 0) {
            throw new IllegalArgumentException("Not a note name: " + rootName);
        }

        List<ChordTone> tones = switch (safeStyle) {
            case ABERTO -> buildTeacherTwoHandTones(rootMod, q, rootName);
            case FECHADO -> buildClosedTones(rootMod, q, rootName, 0);
            case DROP2 -> buildDrop2Tones(rootMod, q, rootName);
            case ROOTLESS -> buildRootlessTones(rootMod, q, rootName);
            case INVERSAO -> buildClosedTones(rootMod, q, rootName, q == ChordQuality.MAJ7_OVER_3 ? 2 : 1);
        };

        tones = sanitizeTones(tones, rootMod, q, rootName);

        int[] midiNotes = new int[tones.size()];
        List<String> noteNames = new ArrayList<>(tones.size());
        int pcMask = 0;
        for (int i = 0; i < tones.size(); i++) {
            ChordTone t = tones.get(i);
            midiNotes[i] = t.midi();
            noteNames.add(t.name());
            pcMask |= (1 << t.pc());
        }
        int[] pitchClasses = new int[Integer.bitCount(pcMask)];
        int idx = 0;
        for (int pc = 0; pc < 12; pc++) {
            if ((pcMask & (1 << pc)) != 0) {
                pitchClasses[idx++] = pc;
            }
        }

        String symbol = q.formatSymbol(rootName, not);
        String tip = (tipOverride != null && !tipOverride.isBlank()) ? tipOverride : q.tip();

        return new VoicedChord(
                rootMod,
                q,
                safeStyle,
                symbol,
                q.formula(),
                q.vibe(),
                q.styles(),
                q.handTrick(),
                tip,
                roman == null ? "" : roman,
                tones,
                midiNotes,
                pitchClasses,
                noteNames
        );
    }

    static ChordTone makeTone(int midi, int rootMod, int rawOffset, ChordQuality q, String rootName, Hand hand) {
        int pc = NoteName.wrapPc(midi);
        String label = q.labelForOffset(rawOffset);
        ToneRole role = q.roleForOffset(rawOffset);
        String name = NoteName.spellDegree(rootName, label, pc);
        String fullName = NoteName.withOctave(name, midi);
        return new ChordTone(midi, pc, rawOffset, label, role, name, fullName, hand);
    }

    private static List<ChordTone> buildClosedTones(int rootMod, ChordQuality q, String rootName, int inversion) {
        int[] pcOffsets = q.uniquePitchClassOffsetsRaw();
        int[] midis = new int[pcOffsets.length];
        int anchor = 60 + rootMod;
        while (anchor > 64) {
            anchor -= 12;
        }
        while (anchor < 52) {
            anchor += 12;
        }

        int baseStartOffset = pcOffsets[0];
        midis[0] = anchor + baseStartOffset;
        for (int i = 1; i < pcOffsets.length; i++) {
            int candidate = anchor + pcOffsets[i];
            while (candidate <= midis[i - 1]) {
                candidate += 12;
            }
            midis[i] = candidate;
        }

        for (int inv = 0; inv < inversion; inv++) {
            if (midis.length < 2) {
                break;
            }
            midis[0] += 12;
            java.util.Arrays.sort(midis);
        }

        shiftGroupIntoRange(midis);

        List<ChordTone> tones = new ArrayList<>(midis.length);
        for (int i = 0; i < midis.length; i++) {
            int off = NoteName.wrapPc(midis[i] - rootMod);
            Hand hand = i == 0 ? Hand.LH : Hand.RH;
            tones.add(makeTone(midis[i], rootMod, off, q, rootName, hand));
        }
        return tones;
    }

    private static List<ChordTone> buildDrop2Tones(int rootMod, ChordQuality q, String rootName) {
        int[] pcOffsets = q.uniquePitchClassOffsetsRaw();
        int[] midis = new int[pcOffsets.length];
        int anchor = 60 + rootMod;
        while (anchor > 66) {
            anchor -= 12;
        }
        midis[0] = anchor + pcOffsets[0];
        for (int i = 1; i < pcOffsets.length; i++) {
            int candidate = anchor + pcOffsets[i];
            while (candidate <= midis[i - 1]) {
                candidate += 12;
            }
            midis[i] = candidate;
        }

        if (midis.length >= 4) {
            midis[midis.length - 2] -= 12;
        } else if (midis.length == 3) {
            midis[1] -= 12;
        }
        java.util.Arrays.sort(midis);
        shiftGroupIntoRange(midis);

        int lhCount = midis.length >= 4 ? 2 : 1;
        List<ChordTone> tones = new ArrayList<>(midis.length);
        for (int i = 0; i < midis.length; i++) {
            int off = NoteName.wrapPc(midis[i] - rootMod);
            Hand hand = i < lhCount ? Hand.LH : Hand.RH;
            tones.add(makeTone(midis[i], rootMod, off, q, rootName, hand));
        }
        return tones;
    }

    private static List<ChordTone> buildRootlessTones(int rootMod, ChordQuality q, String rootName) {
        int[] pcOffsets = q.uniquePitchClassOffsetsRaw();
        List<Integer> filtered = new ArrayList<>(pcOffsets.length);
        for (int off : pcOffsets) {
            if (off != 0) {
                filtered.add(off);
            }
        }
        if (filtered.size() < 2) {
            filtered.clear();
            for (int off : pcOffsets) {
                filtered.add(off);
            }
        }

        int[] midis = new int[filtered.size()];
        int base = 60 + rootMod;
        while (base > 62) {
            base -= 12;
        }
        midis[0] = base + filtered.get(0);
        for (int i = 1; i < filtered.size(); i++) {
            int candidate = base + filtered.get(i);
            while (candidate <= midis[i - 1]) {
                candidate += 12;
            }
            midis[i] = candidate;
        }

        // Pull rootless cluster neatly toward middle keyboard (F3..B4).
        while (midis[midis.length - 1] > 71) {
            for (int i = 0; i < midis.length; i++) {
                midis[i] -= 12;
            }
        }
        shiftGroupIntoRange(midis);

        int split = Math.max(1, midis.length / 2);
        List<ChordTone> tones = new ArrayList<>(midis.length);
        for (int i = 0; i < midis.length; i++) {
            int off = NoteName.wrapPc(midis[i] - rootMod);
            Hand hand = (midis.length <= 2 || i < split) ? Hand.LH : Hand.RH;
            tones.add(makeTone(midis[i], rootMod, off, q, rootName, hand));
        }
        return tones;
    }

    private static void shiftGroupIntoRange(int[] midis) {
        if (midis.length == 0) {
            return;
        }
        while (midis[midis.length - 1] > NoteName.PIANO_MAX) {
            boolean canShift = true;
            for (int m : midis) {
                if (m - 12 < NoteName.PIANO_MIN) {
                    canShift = false;
                    break;
                }
            }
            if (!canShift) {
                break;
            }
            for (int i = 0; i < midis.length; i++) {
                midis[i] -= 12;
            }
        }
        while (midis[0] < NoteName.PIANO_MIN) {
            boolean canShift = true;
            for (int m : midis) {
                if (m + 12 > NoteName.PIANO_MAX) {
                    canShift = false;
                    break;
                }
            }
            if (!canShift) {
                break;
            }
            for (int i = 0; i < midis.length; i++) {
                midis[i] += 12;
            }
        }
        for (int i = 0; i < midis.length; i++) {
            midis[i] = clampMidi(midis[i]);
        }
    }

    private static List<ChordTone> sanitizeTones(List<ChordTone> raw, int rootMod, ChordQuality q, String rootName) {
        List<ChordTone> sorted = new ArrayList<>(raw);
        sorted.sort(Comparator.comparingInt(ChordTone::midi));

        List<ChordTone> result = new ArrayList<>(sorted.size());
        int lastMidi = Integer.MIN_VALUE;
        for (ChordTone t : sorted) {
            int clamped = clampMidi(t.midi());
            if (clamped == lastMidi) {
                continue;
            }
            lastMidi = clamped;
            if (clamped == t.midi()) {
                result.add(t);
            } else {
                result.add(makeTone(clamped, rootMod, t.offset(), q, rootName, t.hand()));
            }
        }
        return result;
    }

    public static int clampMidi(int midi) {
        int m = midi;
        while (m < NoteName.PIANO_MIN) {
            m += 12;
        }
        while (m > NoteName.PIANO_MAX) {
            m -= 12;
        }
        return m;
    }
}
