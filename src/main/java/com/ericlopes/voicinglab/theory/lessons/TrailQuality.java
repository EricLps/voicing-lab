package com.ericlopes.voicinglab.theory.lessons;

import com.ericlopes.voicinglab.theory.ChordQuality;

import java.util.List;
import java.util.Optional;

/** The 18 chord types of the trail, in map order, with the three-chord context used to practise each one. */
public enum TrailQuality {

    MAJ("maj", ChordQuality.MAJ, "", "1 3 5", "Aberto, firme e direto."),
    MIN("min", ChordQuality.MIN, "m", "1 b3 5", "Sóbrio, íntimo e melancólico."),
    DOM7("dom7", ChordQuality.DOM7, "7", "1 3 5 b7", "Tensão natural que empurra para resolução."),
    MAJ7("maj7", ChordQuality.MAJ7, "7M", "1 3 5 7M", "Luminoso, maduro e elegante."),
    M7("m7", ChordQuality.M7, "m7", "1 b3 5 b7", "Quente, flexível e relaxado."),
    SUS2("sus2", ChordQuality.SUS2, "sus2", "1 2 5", "Cristalino, ambíguo e arejado."),
    ADD9("add9", ChordQuality.ADD9, "(add9)", "1 3 5 9", "Aberto, esperançoso e cristalino."),
    MAJ9("maj9", ChordQuality.MAJ9, "7M(9)", "1 3 5 7M 9", "Sonhador, sofisticado e arejado."),
    M9("m9", ChordQuality.M9, "m7(9)", "1 b3 5 b7 9", "Aveludado, urbano e acolhedor."),
    M11("m11", ChordQuality.M11, "m11", "1 b3 b7 9 11", "Espaçoso, flutuante e moderno."),
    SIX9("six9", ChordQuality.SIX_NINE, "6(9)", "1 3 5 6 9", "Solar e estável, com cara de bossa."),
    INV3("inv3", ChordQuality.MAJ7_OVER_3, "7M", "3 5 7M 1", "Fluido, o baixo caminha em grau conjunto."),
    LYD("lyd", ChordQuality.MAJ7_SHARP11, "7M(#11)", "1 3 7M 9 #11", "Lídio, amplo e cinematográfico."),
    D13("d13", ChordQuality.DOM13, "7(13)", "1 3 b7 9 13", "Dominante aveludado e cheio de groove."),
    SUS9("sus9", ChordQuality.SUS9, "7(4/9)", "1 4 5 b7 9", "Suspenso, gospel e luminoso."),
    D11("d11", ChordQuality.DOM7_SHARP11, "7(#11)", "1 3 b7 9 #11", "Misterioso, substituto do trítono."),
    ALT("alt", ChordQuality.ALT_7SHARP9B13, "7(#9/b13)", "1 3 b7 #9 b13", "Tenso, ácido e dramático."),
    MM9("mM9", ChordQuality.MIN_MAJ9, "m7M(9)", "1 b3 5 7M 9", "Noir, cinematográfico e intenso.");

    /** Chord of a context: semitones above the practised root, and type. */
    private record Neighbour(int offset, TrailQuality quality) {
    }

    private final String key;
    private final ChordQuality chordQuality;
    private final String suffix;
    private final String degrees;
    private final String vibe;

    TrailQuality(String key, ChordQuality chordQuality, String suffix, String degrees, String vibe) {
        this.key = key;
        this.chordQuality = chordQuality;
        this.suffix = suffix;
        this.degrees = degrees;
        this.vibe = vibe;
    }

    /** Persistent identifier. Not the same as {@link ChordQuality#key()}, which holds symbols. */
    public String key() {
        return key;
    }

    /** Suffix as written in Brazilian chord charts; empty for a major triad. */
    public String suffix() {
        return suffix;
    }

    /** Short label for selectors and map headers. */
    public String label() {
        return this == MAJ ? "maior" : this == INV3 ? "7M/3" : suffix;
    }

    public String degrees() {
        return degrees;
    }

    public String vibe() {
        return vibe;
    }

    /** True for the inversion, whose first degree must be the lowest note. */
    public boolean bassRequired() {
        return this == INV3;
    }

    /** The fifth when the written chord leaves it out but playing it is fine; otherwise empty. */
    public String optionalDegrees() {
        return List.of(degrees.split(" ")).contains("5") ? "" : "5";
    }

    /** Equivalent type in the voicing engine. */
    public ChordQuality chordQuality() {
        return chordQuality;
    }

    public static Optional<TrailQuality> fromKey(String key) {
        for (TrailQuality quality : values()) {
            if (quality.key.equals(key)) {
                return Optional.of(quality);
            }
        }
        return Optional.empty();
    }

    /** Trail type of a voicing engine quality. */
    public static Optional<TrailQuality> fromChordQuality(ChordQuality quality) {
        for (TrailQuality candidate : values()) {
            if (candidate.chordQuality == quality) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    /** Three chords in which this quality appears on {@code rootPc}; see {@link #contextIndex()}. */
    List<ChordKey> context(int rootPc) {
        return neighbours().stream().map(n -> new ChordKey(Math.floorMod(rootPc + n.offset(), 12), n.quality())).toList();
    }

    /** Position of the practised chord inside its context. */
    int contextIndex() {
        return switch (this) {
            case DOM7, INV3, LYD, D13, SUS9, D11, ALT -> 1;
            case M7, M9, M11 -> 0;
            default -> 2;
        };
    }

    private List<Neighbour> neighbours() {
        Neighbour self = new Neighbour(0, this);
        return switch (this) {
            case MAJ -> List.of(new Neighbour(5, MAJ), new Neighbour(7, DOM7), self);
            case MIN -> List.of(new Neighbour(5, MIN), new Neighbour(7, DOM7), self);
            case DOM7 -> List.of(new Neighbour(7, M7), self, new Neighbour(5, MAJ7));
            case MAJ7 -> List.of(new Neighbour(2, M7), new Neighbour(7, DOM7), self);
            case M7 -> List.of(self, new Neighbour(5, DOM7), new Neighbour(10, MAJ7));
            case SUS2, ADD9 -> List.of(new Neighbour(5, ADD9), new Neighbour(7, SUS9), self);
            case MAJ9, SIX9 -> List.of(new Neighbour(2, M9), new Neighbour(7, D13), self);
            case M9 -> List.of(self, new Neighbour(5, D13), new Neighbour(10, MAJ9));
            case M11 -> List.of(self, new Neighbour(5, SUS9), new Neighbour(10, MAJ9));
            case INV3 -> List.of(new Neighbour(0, MAJ7), self, new Neighbour(5, MAJ7));
            case LYD -> List.of(new Neighbour(7, MAJ9), self, new Neighbour(2, D13));
            case D13, SUS9 -> List.of(new Neighbour(7, M9), self, new Neighbour(5, MAJ9));
            case D11 -> List.of(new Neighbour(1, M9), self, new Neighbour(11, MAJ9));
            case ALT -> List.of(new Neighbour(7, M7), self, new Neighbour(5, M9));
            case MM9 -> List.of(new Neighbour(5, M9), new Neighbour(7, ALT), self);
        };
    }
}
