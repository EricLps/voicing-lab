package com.ericlopes.voicinglab.theory.lessons;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Exercise types with the labels and the detail filters offered for each one. Detail 0 is the first option. */
public enum ExerciseKind {

    NOTES("notas", "Notas", "Ache a tecla pedida"),
    STEPS("semitom", "Tom e semitom", "Ande pela régua", "Os dois", "Semitom", "Tom"),
    INTERVALS("intervalos", "Intervalos", "Suba da tônica", "Todos",
            "segunda menor", "segunda maior", "terça menor", "terça maior", "quarta justa",
            "quinta justa", "sexta menor", "sexta maior", "sétima menor", "sétima maior"),
    SCALES("escalas", "Escalas", "Uma nota por vez", "Todas",
            "Maior", "Menor natural", "Menor harmônica", "Dórico", "Mixolídio", "Lídio", "Frígio",
            "Menor melódica", "Blues"),
    TRIADS("triades", "Tríades", "Monte com três notas", "Todas", "Maior", "Menor", "Diminuta", "Aumentada"),
    INVERSIONS("inversoes", "Inversões", "Cuide do baixo", "Todas", "Primeira", "Segunda"),
    SEVENTHS("setimas", "Sétimas", "Acordes de quatro notas", "Todas", "7M", "m7", "7", "m7(b5)"),
    DEGREES("graus", "Graus do tom", "I, ii, iii e os outros", "Tríades", "Com sétima"),
    FUNCTIONS("funcoes", "Funções", "Tônica, subdominante, dominante"),
    TRAIL_CHORDS("voicings", "Acordes da Trilha", "Os 18 do mapa", trailLabels()),
    COMPOUND("compostos", "2 ou 9, 4 ou 11", "A oitava importa", "Todas",
            "2", "9", "4", "11", "6", "13", "b9", "#9", "#11", "b13"),
    DIMINISHED("diminutos", "Diminutos", "Quatro notas iguais em distância"),
    STACKED_TRIADS("sobrepostas", "Tríades sobrepostas", "Tríade sobre dominante"),
    SECONDARY_DOMINANTS("secundarias", "Dominantes secundários", "O V7 de cada grau", "Todos",
            "V7/ii", "V7/iii", "V7/IV", "V7/V", "V7/vi"),
    BORROWED("emprestimo", "Empréstimo modal", "Acordes do tom menor", "Todos", "iv", "bVII", "bVI", "bIII"),
    TENSIONS("tensoes", "Tensões", "9, 11, 13 e alteradas", "Todas", "9", "b9", "#9", "11", "#11", "13", "b13"),
    PROGRESSIONS("progressoes", "Progressões", "Vários acordes em sequência", "Todas",
            "ii V I", "I V vi IV", "I vi IV V", "vi IV I V", "iii vi ii V"),
    MIXED("misto", "Misturado", "Um pouco de tudo");

    private final String id;
    private final String label;
    private final String description;
    private final List<String> details;

    ExerciseKind(String id, String label, String description, String... details) {
        this.id = id;
        this.label = label;
        this.description = description;
        this.details = List.of(details);
    }

    private static String[] trailLabels() {
        List<String> labels = new ArrayList<>(List.of("Todos"));
        Arrays.stream(TrailQuality.values()).map(TrailQuality::label).forEach(labels::add);
        return labels.toArray(String[]::new);
    }

    /** Identifier used in the lesson file. */
    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    /** Detail options, or an empty list when the type has none. */
    public List<String> details() {
        return details;
    }

    public boolean hasDetails() {
        return !details.isEmpty();
    }

    public boolean acceptsDetail(int detail) {
        return detail == 0 || (detail > 0 && detail < details.size());
    }

    public static Optional<ExerciseKind> fromId(String id) {
        return Arrays.stream(values()).filter(k -> k.id.equals(id)).findFirst();
    }
}
