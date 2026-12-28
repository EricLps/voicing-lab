package com.ericlopes.voicinglab.theory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Catalogue of one-bar arpeggio patterns, their variations, and the rules that place them on a voiced chord.
 *
 * <p>Steps point at chord tones from the lowest (0) to the highest (4); {@link #OCTAVE_TONE} is the bass an
 * octave up. Starts and durations are in beats.
 */
public final class ArpeggioCatalog {

    /** Tone index for the lowest note played an octave higher by the left hand. */
    public static final int OCTAVE_TONE = 5;

    private static final double EPSILON = 1e-6;
    private static final int[][] LEFT_FINGERS = {{5}, {5, 1}, {5, 2, 1}, {5, 3, 2, 1}, {5, 4, 3, 2, 1}};
    private static final int[][] RIGHT_FINGERS = {{1}, {1, 5}, {1, 3, 5}, {1, 2, 3, 5}, {1, 2, 3, 4, 5}};

    private ArpeggioCatalog() {
    }

    public enum Category {
        BALADA("Balada"),
        GROOVE("Groove"),
        BRASIL("Brasil"),
        WORSHIP_GOSPEL("Worship e Gospel"),
        CLASSICO("Clássico"),
        ESTUDO("Estudo");

        private final String label;

        Category(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum Variation {
        ORIGINAL("Original"),
        AO_CONTRARIO("Ao contrário"),
        MAIS_ESPACO("Mais espaço"),
        SO_ESQUERDA("Só esquerda"),
        SO_DIREITA("Só direita");

        private final String label;

        Variation(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record Step(int toneIndex, Hand hand, int finger, double start, double duration) {
        public Step {
            Objects.requireNonNull(hand, "hand");
        }

        public double end() {
            return start + duration;
        }
    }

    public record Pattern(
            String id,
            String name,
            int bpm,
            String desc,
            int beats,
            Category category,
            List<String> styles,
            List<Step> steps
    ) {
        public Pattern {
            Objects.requireNonNull(category, "category");
            styles = List.copyOf(styles);
            steps = List.copyOf(steps);
        }

        /** Main style, the one shown next to the name. */
        public String style() {
            return styles.get(0);
        }
    }

    /** A step placed on a real chord: the tone that sounds and the finger that plays it. */
    public record PlayedNote(ChordTone tone, int finger, double start, double duration) {
        public Hand hand() {
            return tone.hand();
        }

        public double end() {
            return start + duration;
        }
    }

    // The first six come from the curriculum, so both catalogues always describe the same patterns.
    private static final Map<String, Category> CORE_CATEGORIES = Map.of(
            "worship-flow", Category.WORSHIP_GOSPEL,
            "neosoul-roll", Category.GROOVE,
            "ballad-wave", Category.BALADA,
            "pop-bounce", Category.GROOVE,
            "lofi-broken", Category.GROOVE,
            "passing-asc", Category.WORSHIP_GOSPEL
    );

    // Notation of the others: "start:tones", where 0 and 1 are the left hand, 2 to 4 the right, 5 the octave bass.
    private static final List<Pattern> EXTRA_PATTERNS = List.of(
            pattern("ondas-em-semicolcheias", "Ondas em semicolcheias", 64, "Sobe e desce sem parar, duas ondas por compasso.",
                    4, Category.BALADA, List.of("Balada"),
                    "0:0 0.25:1 0.5:2 0.75:3 1:4 1.25:3 1.5:2 1.75:1 2:0 2.25:1 2.5:2 2.75:3 3:4 3.25:3 3.5:2 3.75:1"),
            pattern("baixo-e-bloco", "Baixo e bloco", 72, "Baixo nos tempos 1 e 3, acorde inteiro nos tempos 2 e 4.",
                    4, Category.BALADA, List.of("Balada", "Pop"),
                    "0:0 1:234 2:1 3:234"),
            pattern("doze-por-oito", "Doze por oito", 58, "Três notas por tempo, o balanço das baladas antigas.",
                    4, Category.BALADA, List.of("Balada", "Blues"),
                    "0:0 0.3333:1 0.6667:2 1:3 1.3333:4 1.6667:3 2:0 2.3333:1 2.6667:2 3:3 3.3333:4 3.6667:3"),
            pattern("rolado-com-resposta", "Rolado com resposta", 74, "Acorde rolado rápido, silêncio e uma resposta curta.",
                    4, Category.GROOVE, List.of("Neo-Soul", "Lo-Fi"),
                    "0:0 0.125:1 0.25:2 0.375:3 0.5:4 2.5:234 3.5:3"),
            pattern("contratempo", "Contratempo", 92, "A direita só entra no contratempo.",
                    4, Category.GROOVE, List.of("Pop", "Neo-Soul"),
                    "0:0 0.5:234 1.5:234 2:1 2.5:234 3.5:234"),
            pattern("semicolcheia-quebrada", "Semicolcheia quebrada", 84, "Ataques deslocados que deixam o compasso respirar.",
                    4, Category.GROOVE, List.of("Lo-Fi", "Neo-Soul", "Jazz"),
                    "0:0 0.75:2 1:34 1.75:1 2.5:234 3.25:3 3.5:4"),
            pattern("bossa-simples", "Bossa simples", 100, "Baixo alternado com acordes antecipados.",
                    4, Category.BRASIL, List.of("Bossa", "MPB", "Jazz"),
                    "0:0 0.5:234 1.5:1234 2:1 3:234 3.5:0"),
            pattern("samba-cancao", "Samba-canção", 76, "Dedilhado calmo com duas notas juntas nos tempos fracos.",
                    4, Category.BRASIL, List.of("MPB", "Bossa"),
                    "0:0 0.5:2 1:34 1.5:2 2:1 2.5:2 3:34 3.5:2"),
            pattern("choro-corrido", "Choro corrido", 80, "Semicolcheias que giram na direita sobre o baixo.",
                    4, Category.BRASIL, List.of("MPB"),
                    "0:0 0.25:2 0.5:3 0.75:4 1:3 1.25:2 1.5:3 1.75:4 2:1 2.25:2 2.5:3 2.75:4 3:3 3.25:2 3.5:3 3.75:4"),
            pattern("baiao", "Baião", 96, "Acentos em 3 + 3 + 2, duas vezes por compasso.",
                    4, Category.BRASIL, List.of("MPB"),
                    "0:0 0.75:1 1.5:234 2:0 2.75:1 3.5:234"),
            pattern("acorde-que-abre", "Acorde que abre", 66, "As duas mãos seguram o baixo e a cor aparece nota por nota.",
                    4, Category.WORSHIP_GOSPEL, List.of("Worship"),
                    "0:01 1:2 2:3 3:4"),
            pattern("pergunta-e-resposta", "Pergunta e resposta", 78, "Acorde cheio no tempo 1 e resposta quebrada na segunda metade.",
                    4, Category.WORSHIP_GOSPEL, List.of("Gospel", "Worship"),
                    "0:0234 1:1 1.5:2 2:34 3:2 3.5:4"),
            pattern("baixo-de-alberti", "Baixo de Alberti", 96, "Grave, agudo, meio, agudo: o acompanhamento do período clássico.",
                    4, Category.CLASSICO, List.of("Balada", "Trilha"),
                    "0:02 0.5:4 1:3 1.5:4 2:12 2.5:4 3:3 3.5:4"),
            pattern("preludio", "Prelúdio", 66, "Cinco notas subindo e as três de cima repetidas.",
                    4, Category.CLASSICO, List.of("Trilha", "Balada"),
                    "0:0 0.25:1 0.5:2 0.75:3 1:4 1.25:2 1.5:3 1.75:4 2:0 2.25:1 2.5:2 2.75:3 3:4 3.25:2 3.5:3 3.75:4"),
            pattern("valsa", "Valsa", 108, "Compasso de 3 tempos: baixo, acorde, acorde.",
                    3, Category.CLASSICO, List.of("Trilha", "MPB", "Jazz"),
                    "0:0 1:234 2:234"),
            pattern("noturno", "Noturno", 56, "Melodia longa em cima e tercinas embaixo.",
                    4, Category.CLASSICO, List.of("Trilha", "Balada"),
                    "0:04 0.3333:1 0.6667:2 1:3 1.3333:2 1.6667:1 2:04 2.3333:1 2.6667:2 3:3 3.3333:2 3.6667:1"),
            pattern("maos-alternadas", "Mãos alternadas", 72, "Esquerda e direita trocam a cada semicolcheia.",
                    4, Category.ESTUDO, List.of("Jazz"),
                    "0:0 0.25:4 0.5:1 0.75:3 1:0 1.25:2 1.5:1 1.75:3 2:0 2.25:4 2.5:1 2.75:3 3:0 3.25:2 3.5:1 3.75:3"),
            pattern("grupos-de-tres", "Grupos de três", 70, "A direita repete 3 notas sobre 4 semicolcheias por tempo.",
                    4, Category.ESTUDO, List.of("Jazz", "Neo-Soul"),
                    "0:02 0.25:3 0.5:4 0.75:2 1:13 1.25:4 1.5:2 1.75:3 2:04 2.25:2 2.5:3 2.75:4 3:12 3.25:3 3.5:4 3.75:2"),
            pattern("oitava-no-baixo", "Oitava no baixo", 80, "A esquerda abre até a oitava antes de a direita entrar.",
                    4, Category.ESTUDO, List.of("Pop", "Worship"),
                    "0:0 0.5:1 1:5 1.5:2 2:3 2.5:4 3:3 3.5:2"),
            pattern("descida-em-cascata", "Descida em cascata", 76, "Começa no agudo e desce até o baixo, duas vezes.",
                    4, Category.ESTUDO, List.of("Jazz", "Trilha"),
                    "0:4 0.5:3 1:2 1.5:1 2:0 2.5:4 3:3 3.5:2")
    );

    private static final List<Pattern> PATTERNS = buildPatterns();

    public static List<Pattern> patterns() {
        return PATTERNS;
    }

    public static Optional<Pattern> byId(String id) {
        return PATTERNS.stream().filter(p -> p.id().equals(id)).findFirst();
    }

    /** Patterns of one category, or all of them for {@code null}. */
    public static List<Pattern> inCategory(Category category) {
        return category == null ? PATTERNS : PATTERNS.stream().filter(p -> p.category() == category).toList();
    }

    /** A pattern fits a chord when they share at least one style. */
    public static boolean fits(Pattern pattern, ChordQuality quality) {
        return !Collections.disjoint(pattern.styles(), quality.styles());
    }

    public static List<Pattern> fitting(ChordQuality quality) {
        return PATTERNS.stream().filter(p -> fits(p, quality)).toList();
    }

    public static List<Step> steps(Pattern pattern, Variation variation) {
        return switch (variation == null ? Variation.ORIGINAL : variation) {
            case ORIGINAL -> pattern.steps();
            case AO_CONTRARIO -> reversed(pattern);
            case MAIS_ESPACO -> {
                List<List<Step>> groups = group(pattern.steps());
                List<Step> kept = new ArrayList<>();
                for (int i = 0; i < groups.size(); i += 2) {
                    kept.addAll(groups.get(i));
                }
                yield List.copyOf(kept);
            }
            case SO_ESQUERDA -> pattern.steps().stream().filter(s -> s.hand() == Hand.LH).toList();
            case SO_DIREITA -> pattern.steps().stream().filter(s -> s.hand() == Hand.RH).toList();
        };
    }

    /** Groups steps that start together, in playing order. */
    public static List<List<Step>> group(List<Step> steps) {
        List<List<Step>> groups = new ArrayList<>();
        for (Step step : steps) {
            if (groups.isEmpty() || Math.abs(groups.getLast().getFirst().start() - step.start()) > EPSILON) {
                groups.add(new ArrayList<>());
            }
            groups.getLast().add(step);
        }
        return groups.stream().map(List::copyOf).toList();
    }

    /** Places steps that start together on a chord. Steps that land on the same key sound once. */
    public static List<PlayedNote> hits(VoicedChord chord, List<Step> together) {
        List<PlayedNote> notes = new ArrayList<>(together.size());
        for (Step step : together) {
            PlayedNote note = place(chord.tones(), step);
            if (notes.stream().noneMatch(n -> n.tone().midi() == note.tone().midi())) {
                notes.add(note);
            }
        }
        return List.copyOf(notes);
    }

    /**
     * Places a whole bar on a chord. A finger releases its note when it is needed again, which matters on
     * chords with fewer than five tones, where several steps share a key.
     */
    public static List<PlayedNote> play(Pattern pattern, Variation variation, VoicedChord chord) {
        List<PlayedNote> bar = new ArrayList<>();
        for (List<Step> together : group(steps(pattern, variation))) {
            bar.addAll(hits(chord, together));
        }
        for (int i = 0; i < bar.size(); i++) {
            PlayedNote note = bar.get(i);
            double end = note.end();
            for (PlayedNote later : bar.subList(i + 1, bar.size())) {
                boolean sameFinger = later.hand() == note.hand() && later.finger() == note.finger();
                if (sameFinger || later.tone().midi() == note.tone().midi()) {
                    end = Math.min(end, later.start());
                    break;
                }
            }
            bar.set(i, new PlayedNote(note.tone(), note.finger(), note.start(), end - note.start()));
        }
        return List.copyOf(bar);
    }

    private static PlayedNote place(List<ChordTone> tones, Step step) {
        List<ChordTone> left = tones.stream().filter(t -> t.hand() == Hand.LH).toList();
        List<ChordTone> right = tones.stream().filter(t -> t.hand() == Hand.RH).toList();
        if (step.toneIndex() == OCTAVE_TONE) {
            ChordTone bass = tones.getFirst();
            int octave = bass.midi() + 12;
            int limit = right.stream().mapToInt(ChordTone::midi).min().orElse(NoteName.PIANO_MAX + 1);
            if (octave >= limit) {
                return new PlayedNote(bass, 5, step.start(), step.duration());
            }
            ChordTone raised = new ChordTone(octave, bass.pc(), bass.offset(), bass.label(), bass.role(),
                    bass.name(), NoteName.withOctave(bass.name(), octave), bass.hand());
            return new PlayedNote(raised, 1, step.start(), step.duration());
        }
        ChordTone tone = tones.get(Math.min(step.toneIndex(), tones.size() - 1));
        int finger = step.finger();
        if (tones.size() != 5 || left.size() != 2) {
            // Written fingers assume 2 + 3 notes; other layouts get the usual fingering for their size.
            List<ChordTone> hand = tone.hand() == Hand.LH ? left : right;
            int[][] table = tone.hand() == Hand.LH ? LEFT_FINGERS : RIGHT_FINGERS;
            finger = table[hand.size() - 1][hand.indexOf(tone)];
        }
        return new PlayedNote(tone, finger, step.start(), step.duration());
    }

    /** Plays the groups backwards over the original rhythm. */
    private static List<Step> reversed(Pattern pattern) {
        List<List<Step>> groups = group(pattern.steps());
        List<Step> steps = new ArrayList<>(pattern.steps().size());
        for (int i = 0; i < groups.size(); i++) {
            double start = groups.get(i).getFirst().start();
            for (Step s : groups.get(groups.size() - 1 - i)) {
                steps.add(new Step(s.toneIndex(), s.hand(), s.finger(), start, 0));
            }
        }
        return sustain(steps, pattern.beats());
    }

    /** Holds every note until its finger plays again or the bar ends, as a resting hand would. */
    private static List<Step> sustain(List<Step> steps, int beats) {
        List<Step> held = new ArrayList<>(steps.size());
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            double end = steps.subList(i + 1, steps.size()).stream()
                    .filter(n -> n.hand() == s.hand() && n.finger() == s.finger())
                    .mapToDouble(Step::start).findFirst().orElse(beats);
            held.add(new Step(s.toneIndex(), s.hand(), s.finger(), s.start(), end - s.start()));
        }
        return List.copyOf(held);
    }

    private static List<Pattern> buildPatterns() {
        List<Pattern> all = new ArrayList<>();
        for (CurriculumCatalog.ArpeggioPattern p : CurriculumCatalog.arpeggioPatterns()) {
            List<Step> steps = p.steps().stream()
                    .map(s -> new Step(s.toneIndex(), s.hand(), s.finger(), s.beatOffset(), s.durationUnits() * 0.5))
                    .toList();
            all.add(new Pattern(p.id(), p.name(), p.bpm(), p.desc(), 4,
                    CORE_CATEGORIES.get(p.id()), List.of(p.style()), steps));
        }
        all.addAll(EXTRA_PATTERNS);
        return List.copyOf(all);
    }

    private static Pattern pattern(
            String id, String name, int bpm, String desc, int beats,
            Category category, List<String> styles, String notation
    ) {
        boolean octaveBass = notation.contains(":" + OCTAVE_TONE);
        List<Step> steps = new ArrayList<>();
        for (String token : notation.split(" ")) {
            int colon = token.indexOf(':');
            double start = Double.parseDouble(token.substring(0, colon));
            for (int i = colon + 1; i < token.length(); i++) {
                int tone = token.charAt(i) - '0';
                int finger = switch (tone) {
                    case 0, 4 -> 5;
                    case 1 -> octaveBass ? 2 : 1;
                    case 3 -> 2;
                    default -> 1;
                };
                Hand hand = tone < 2 || tone == OCTAVE_TONE ? Hand.LH : Hand.RH;
                steps.add(new Step(tone, hand, finger, start, 0));
            }
        }
        return new Pattern(id, name, bpm, desc, beats, category, styles, sustain(steps, beats));
    }
}
