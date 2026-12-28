package com.ericlopes.voicinglab.theory.lessons;

import java.util.List;
import java.util.Optional;

/** One square of the trail map: a root and one of the 18 chord types. */
public record ChordKey(int rootPc, TrailQuality quality) {

    public ChordKey {
        if (rootPc < 0 || rootPc > 11 || quality == null) {
            throw new IllegalArgumentException("Invalid trail chord: " + rootPc + " " + quality);
        }
    }

    /** Persistent identifier such as {@code 0-maj7}. */
    public String id() {
        return rootPc + "-" + quality.key();
    }

    public static Optional<ChordKey> parse(String id) {
        if (id == null || !id.matches("(\\d|1[01])-\\w+")) {
            return Optional.empty();
        }
        int dash = id.indexOf('-');
        int root = Integer.parseInt(id.substring(0, dash));
        return TrailQuality.fromKey(id.substring(dash + 1)).map(q -> new ChordKey(root, q));
    }

    /** Chord symbol in Brazilian notation, with the bass for the inversion: {@code C7M/E}. */
    public String symbol() {
        String root = DegreeSpeller.keyName(rootPc);
        return root + quality.suffix()
                + (quality.bassRequired() ? "/" + DegreeSpeller.nameOf(rootPc, "3") : "");
    }

    public List<LessonTone> tones() {
        return DegreeSpeller.tones(rootPc, DegreeSpeller.keyName(rootPc), quality.degrees());
    }
}
