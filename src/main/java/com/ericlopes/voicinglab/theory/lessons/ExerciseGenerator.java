package com.ericlopes.voicinglab.theory.lessons;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;

/** Builds one question of a given type, detail and tonic. */
public final class ExerciseGenerator {

    /** Chord shapes used by the questions; {@code trail} is null when the shape is not a trail chord. */
    private enum Shape {
        MAJOR("", "1 3 5", "maior", TrailQuality.MAJ),
        MINOR("m", "1 b3 5", "menor", TrailQuality.MIN),
        DIMINISHED("dim", "1 b3 b5", "diminuta", null),
        AUGMENTED("(#5)", "1 3 #5", "aumentada", null),
        MAJOR_7("7M", "1 3 5 7M", "com sétima maior", TrailQuality.MAJ7),
        MINOR_7("m7", "1 b3 5 b7", "menor com sétima", TrailQuality.M7),
        DOMINANT_7("7", "1 3 5 b7", "dominante", TrailQuality.DOM7),
        HALF_DIMINISHED("m7(b5)", "1 b3 b5 b7", "meio diminuto", null);

        private final String suffix;
        private final String degrees;
        private final String description;
        private final TrailQuality trail;

        Shape(String suffix, String degrees, String description, TrailQuality trail) {
            this.suffix = suffix;
            this.degrees = degrees;
            this.description = description;
            this.trail = trail;
        }

        ChordKey credit(int rootPc) {
            return trail == null ? null : new ChordKey(rootPc, trail);
        }
    }

    private record Scale(String phrase, String degrees) {
    }

    /** Chord built on a note of the key: semitones and letters above the tonic. */
    private record KeyChord(String roman, int offset, int step, Shape triad, Shape seventh) {
    }

    private record Stacked(int offset, int step, String degrees) {
    }

    private static final List<String> INTERVAL_DEGREES =
            List.of("b2", "2", "b3", "3", "4", "5", "b6", "6", "b7", "7M");

    private static final List<Scale> SCALES = List.of(
            new Scale("maior", "1 2 3 4 5 6 7M 8"),
            new Scale("menor", "1 2 b3 4 5 b6 b7 8"),
            new Scale("menor harmônica", "1 2 b3 4 5 b6 7M 8"),
            new Scale("em modo dórico", "1 2 b3 4 5 6 b7 8"),
            new Scale("em modo mixolídio", "1 2 3 4 5 6 b7 8"),
            new Scale("em modo lídio", "1 2 3 #4 5 6 7M 8"),
            new Scale("em modo frígio", "1 b2 b3 4 5 b6 b7 8"),
            new Scale("menor melódica", "1 2 b3 4 5 6 7M 8"),
            new Scale("de blues", "1 b3 4 b5 5 b7 8"));

    private static final List<KeyChord> DIATONIC = List.of(
            new KeyChord("I", 0, 0, Shape.MAJOR, Shape.MAJOR_7),
            new KeyChord("ii", 2, 1, Shape.MINOR, Shape.MINOR_7),
            new KeyChord("iii", 4, 2, Shape.MINOR, Shape.MINOR_7),
            new KeyChord("IV", 5, 3, Shape.MAJOR, Shape.MAJOR_7),
            new KeyChord("V", 7, 4, Shape.MAJOR, Shape.DOMINANT_7),
            new KeyChord("vi", 9, 5, Shape.MINOR, Shape.MINOR_7),
            new KeyChord("vii°", 11, 6, Shape.DIMINISHED, Shape.HALF_DIMINISHED));

    private static final List<KeyChord> BORROWED = List.of(
            new KeyChord("iv", 5, 3, Shape.MINOR, null),
            new KeyChord("bVII", 10, 6, Shape.MAJOR, null),
            new KeyChord("bVI", 8, 5, Shape.MAJOR, null),
            new KeyChord("bIII", 3, 2, Shape.MAJOR, null));

    private static final List<Stacked> STACKED = List.of(
            new Stacked(2, 1, "1 3 b7 9 #11 13"),
            new Stacked(8, 5, "1 3 b7 #9 b13"),
            new Stacked(9, 5, "1 3 b7 b9 13"),
            new Stacked(6, 3, "1 3 b7 b9 #11"));

    /** Indexes into {@link #DIATONIC}, in the order of the progression details. */
    private static final int[][] PROGRESSIONS =
            {{1, 4, 0}, {0, 4, 5, 3}, {0, 5, 3, 4}, {5, 3, 0, 4}, {2, 5, 1, 4}};

    private static final List<ExerciseKind> MIXED_KINDS = List.of(
            ExerciseKind.INTERVALS, ExerciseKind.TRIADS, ExerciseKind.INVERSIONS, ExerciseKind.SEVENTHS,
            ExerciseKind.DEGREES, ExerciseKind.FUNCTIONS, ExerciseKind.TRAIL_CHORDS, ExerciseKind.COMPOUND,
            ExerciseKind.TENSIONS, ExerciseKind.DIMINISHED, ExerciseKind.STACKED_TRIADS,
            ExerciseKind.SECONDARY_DOMINANTS, ExerciseKind.BORROWED, ExerciseKind.PROGRESSIONS);

    private final RandomGenerator random;

    public ExerciseGenerator(RandomGenerator random) {
        this.random = Objects.requireNonNull(random, "random");
    }

    /**
     * Creates a question.
     *
     * @param detail  index into {@link ExerciseKind#details()}; for most types 0 draws any of them
     * @param tonicPc tonic of the question, 0 to 11
     */
    public Exercise generate(ExerciseKind kind, int detail, int tonicPc) {
        if (!kind.acceptsDetail(detail)) {
            throw new IllegalArgumentException("Invalid detail " + detail + " for " + kind);
        }
        if (tonicPc < 0 || tonicPc > 11) {
            throw new IllegalArgumentException("Invalid tonic: " + tonicPc);
        }
        String tonic = DegreeSpeller.keyName(tonicPc);
        return switch (kind) {
            case MIXED -> generate(pick(MIXED_KINDS), 0, tonicPc);
            case NOTES -> single("Toque a nota " + tonic, "Em qualquer oitava.",
                    ExerciseStep.of(tonicPc, tonic, "1", tonic));
            case STEPS -> steps(detail, tonicPc, tonic);
            case INTERVALS -> interval(detail, tonicPc, tonic);
            case SCALES -> scale(detail, tonicPc, tonic);
            case COMPOUND -> compound(detail, tonicPc, tonic);
            case TRAIL_CHORDS -> trailChord(detail, tonicPc, tonic);
            case TRIADS -> {
                Shape shape = choose(List.of(Shape.MAJOR, Shape.MINOR, Shape.DIMINISHED, Shape.AUGMENTED), detail);
                yield chord(tonicPc, "Monte " + tonic + shape.suffix, "Tríade " + shape.description + ".",
                        shapeStep(tonicPc, tonic, shape));
            }
            case SEVENTHS -> {
                Shape shape = choose(
                        List.of(Shape.MAJOR_7, Shape.MINOR_7, Shape.DOMINANT_7, Shape.HALF_DIMINISHED), detail);
                yield chord(tonicPc, "Monte " + tonic + shape.suffix,
                        "Acorde " + shape.description + ", com quatro notas.", shapeStep(tonicPc, tonic, shape));
            }
            case INVERSIONS -> inversion(detail, tonicPc, tonic);
            case DIMINISHED -> chord(tonicPc, "Monte " + tonic + "°7", "Quatro notas, com 3 semitons entre cada uma.",
                    ExerciseStep.of(tonicPc, tonic, "1 b3 b5 6", tonic + "°7"));
            case STACKED_TRIADS -> stackedTriad(tonicPc, tonic);
            case SECONDARY_DOMINANTS -> secondaryDominant(detail, tonicPc, tonic);
            case BORROWED -> {
                KeyChord borrowed = choose(BORROWED, detail);
                yield chord(tonicPc, "Toque o " + borrowed.roman() + " de " + tonic,
                        "Tríade emprestada de " + tonic + " menor.", keyStep(tonicPc, borrowed, false));
            }
            case DEGREES -> {
                boolean seventh = detail == 1;
                ExerciseStep step = keyStep(tonicPc, pick(DIATONIC), seventh);
                yield chord(tonicPc, "Toque o " + step.roman(), "A tônica é " + tonic + " maior. "
                        + (seventh ? "Monte o acorde com sétima." : "Monte a tríade desse grau."), step);
            }
            case FUNCTIONS -> function(tonicPc, tonic);
            case TENSIONS -> tension(detail, tonicPc, tonic);
            case PROGRESSIONS -> progression(detail, tonicPc, tonic);
        };
    }

    private Exercise steps(int detail, int pc, String tonic) {
        boolean whole = detail == 0 ? random.nextBoolean() : detail == 2;
        // Measured in keys, not in letters: the neighbour of Gb is G here, never Abb.
        String semitone = tonic.endsWith("b") ? "#1" : "b2";
        return single((whole ? "Um tom" : "Um semitom") + " acima de " + tonic,
                "A nota de partida está marcada no teclado.",
                ExerciseStep.of(pc, tonic, whole ? "2" : semitone, "").withMarkedRoot());
    }

    private Exercise interval(int detail, int pc, String tonic) {
        int index = detail == 0 ? random.nextInt(INTERVAL_DEGREES.size()) : detail - 1;
        String name = ExerciseKind.INTERVALS.details().get(index + 1);
        return single(Character.toUpperCase(name.charAt(0)) + name.substring(1) + " acima de " + tonic,
                "A nota de partida está marcada no teclado.",
                ExerciseStep.of(pc, tonic, INTERVAL_DEGREES.get(index), "").withMarkedRoot());
    }

    private Exercise scale(int detail, int pc, String tonic) {
        Scale scale = choose(SCALES, detail);
        List<ExerciseStep> steps = Arrays.stream(scale.degrees().split(" "))
                .map(d -> ExerciseStep.of(pc, tonic, d, "8".equals(d) ? "1" : d)).toList();
        return new Exercise("Escala de " + tonic + " " + scale.phrase(),
                "Uma nota de cada vez, da tônica até a tônica de cima.", pc, steps, true, true, false);
    }

    private Exercise compound(int detail, int pc, String tonic) {
        List<String> details = ExerciseKind.COMPOUND.details();
        String degree = choose(details.subList(1, details.size()), detail);
        return single("Toque a " + degree + " de " + tonic,
                "Aqui a oitava conta. A tônica está marcada, e a " + degree + " fica "
                        + (DegreeSpeller.isCompound(degree) ? "acima" : "dentro") + " da primeira oitava.",
                ExerciseStep.of(pc, tonic, degree, "").withMarkedRoot().withExactOctave());
    }

    private Exercise trailChord(int detail, int pc, String tonic) {
        TrailQuality quality = choose(List.of(TrailQuality.values()), detail);
        String name = tonic + quality.suffix() + (quality.bassRequired() ? "/3" : "");
        ExerciseStep step = ExerciseStep.of(pc, tonic, quality.degrees(), name)
                .withOptional(quality.optionalDegrees()).withCredit(new ChordKey(pc, quality));
        return chord(pc, "Monte " + name,
                quality.bassRequired() ? "Acorde de 7M com a terça no baixo." : quality.vibe(),
                quality.bassRequired() ? step.withBass() : step);
    }

    private Exercise inversion(int detail, int pc, String tonic) {
        Shape shape = pick(List.of(Shape.MAJOR, Shape.MINOR));
        int inversion = detail == 0 ? 1 + random.nextInt(2) : detail;
        String[] d = shape.degrees.split(" ");
        String rotated = d[inversion] + " " + d[(inversion + 1) % 3] + " " + d[(inversion + 2) % 3];
        String name = tonic + shape.suffix;
        return chord(pc, name + " na " + (inversion == 1 ? "primeira" : "segunda") + " inversão",
                "A nota mais grave precisa ser a " + (inversion == 1 ? "terça" : "quinta") + ".",
                ExerciseStep.of(pc, tonic, rotated, name).withBass());
    }

    private Exercise stackedTriad(int pc, String tonic) {
        Stacked stacked = pick(STACKED);
        String triad = DegreeSpeller.spell(tonic, stacked.step(), (pc + stacked.offset()) % 12);
        return chord(pc, triad + " maior sobre " + tonic + "7",
                "Toque " + tonic + ", a terça e a b7, e junte a tríade de " + triad + ".",
                ExerciseStep.of(pc, tonic, stacked.degrees(), triad + " sobre " + tonic + "7").withOptional("5"));
    }

    private Exercise secondaryDominant(int detail, int pc, String tonic) {
        KeyChord target = choose(DIATONIC.subList(1, 6), detail);
        ExerciseStep resolution = keyStep(pc, target, false);
        int dominantPc = (resolution.rootPc() + 7) % 12;
        String dominantName = DegreeSpeller.spell(tonic, (target.step() + 4) % 7, dominantPc);
        String roman = "V7/" + target.roman();
        ExerciseStep dominant = shapeStep(dominantPc, dominantName, Shape.DOMINANT_7).withRoman(roman);
        return new Exercise(roman + " em " + tonic + " maior",
                "Toque o dominante que leva a " + resolution.name() + " e depois resolva nele.",
                pc, List.of(dominant, resolution), false, true, false);
    }

    private Exercise function(int pc, String tonic) {
        return switch (random.nextInt(3)) {
            case 0 -> function(pc, tonic, "a tônica", 0, "o acorde de repouso");
            case 1 -> function(pc, tonic, "a subdominante", 3, "o acorde que afasta da casa");
            default -> function(pc, tonic, "a dominante", 4, "o acorde que pede resolução");
        };
    }

    private Exercise function(int pc, String tonic, String name, int degree, String description) {
        return chord(pc, "Toque " + name + " de " + tonic,
                "No tom de " + tonic + " maior, " + description + ", com sétima.",
                keyStep(pc, DIATONIC.get(degree), true));
    }

    private Exercise tension(int detail, int pc, String tonic) {
        List<String> details = ExerciseKind.TENSIONS.details();
        String tension = choose(details.subList(1, details.size()), detail);
        Shape shape = pick(switch (tension) {
            case "9", "13" -> List.of(Shape.MAJOR_7, Shape.MINOR_7, Shape.DOMINANT_7);
            case "11" -> List.of(Shape.MINOR_7);
            case "#11" -> List.of(Shape.MAJOR_7, Shape.DOMINANT_7);
            default -> List.of(Shape.DOMINANT_7);
        });
        String[] d = shape.degrees.split(" ");
        String name = tonic + shape.suffix + "(" + tension + ")";
        ExerciseStep step = ExerciseStep.of(pc, tonic, String.join(" ", d[0], d[1], d[3], tension), name)
                .withOptional("5");
        if ("9".equals(tension) && shape != Shape.DOMINANT_7) {
            step = step.withCredit(new ChordKey(pc, shape == Shape.MAJOR_7 ? TrailQuality.MAJ9 : TrailQuality.M9));
        }
        return chord(pc, "Monte " + name, "Tônica, terça, sétima e a " + tension + ". A quinta é opcional.", step);
    }

    private Exercise progression(int detail, int pc, String tonic) {
        int index = detail == 0 ? random.nextInt(PROGRESSIONS.length) : detail - 1;
        List<ExerciseStep> steps = Arrays.stream(PROGRESSIONS[index])
                .mapToObj(i -> keyStep(pc, DIATONIC.get(i), false)).toList();
        return new Exercise(ExerciseKind.PROGRESSIONS.details().get(index + 1) + " em " + tonic,
                "Toque as tríades em ordem. Cada acerto avança.", pc, steps, false, true, false);
    }

    private static ExerciseStep shapeStep(int rootPc, String rootName, Shape shape) {
        return ExerciseStep.of(rootPc, rootName, shape.degrees, rootName + shape.suffix)
                .withCredit(shape.credit(rootPc));
    }

    private static ExerciseStep keyStep(int tonicPc, KeyChord chord, boolean seventh) {
        int rootPc = (tonicPc + chord.offset()) % 12;
        String rootName = DegreeSpeller.spell(DegreeSpeller.keyName(tonicPc), chord.step(), rootPc);
        Shape shape = seventh ? chord.seventh() : chord.triad();
        String suffix = !seventh ? "" : shape == Shape.MAJOR_7 ? "7M" : "7";
        return shapeStep(rootPc, rootName, shape).withRoman(chord.roman() + suffix);
    }

    private static Exercise single(String prompt, String subtitle, ExerciseStep step) {
        return new Exercise(prompt, subtitle, step.rootPc(), List.of(step), true, false, false);
    }

    /** One-chord question. The tonic is the key, which may differ from the root of the chord. */
    private static Exercise chord(int tonicPc, String prompt, String subtitle, ExerciseStep step) {
        return new Exercise(prompt, subtitle, tonicPc, List.of(step), false, false, false);
    }

    private <T> T choose(List<T> options, int detail) {
        return detail == 0 ? pick(options) : options.get(detail - 1);
    }

    private <T> T pick(List<T> options) {
        return options.get(random.nextInt(options.size()));
    }
}
