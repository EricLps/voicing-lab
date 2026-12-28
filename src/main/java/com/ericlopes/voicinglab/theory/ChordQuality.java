package com.ericlopes.voicinglab.theory;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The 18 core chord qualities with multi-notation suffixes, interval metadata,
 * and teacher two-hand voicing templates.
 */
public enum ChordQuality {
    MAJ(
            "maj", "", "", "",
            "1 · 3 · 5",
            new int[]{0, 4, 7},
            new String[]{"1", "3", "5"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.FIFTH},
            "Aberto, firme e direto — a base de toda cadência maior.",
            List.of("Pop", "Worship", "Balada"),
            "Tríade fundamental clara. No aberto, dobre o peso no baixo com 1 + 5.",
            new int[]{0, 7},
            new int[]{12, 16, 19},
            "Esq: 1 + 5 · Dir: tríade maior (1–3–5)"
    ),
    MIN(
            "min", "m", "m", "-",
            "1 · b3 · 5",
            new int[]{0, 3, 7},
            new String[]{"1", "b3", "5"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.FIFTH},
            "Sóbrio, íntimo e melancólico.",
            List.of("Pop", "Balada", "Trilha"),
            "A terça menor define o caráter. Deixe a mão esquerda limpa em 1 + 5.",
            new int[]{0, 7},
            new int[]{12, 15, 19},
            "Esq: 1 + 5 · Dir: tríade menor (1–b3–5)"
    ),
    DOM7(
            "dom7", "7", "7", "7",
            "1 · 3 · 5 · b7",
            new int[]{0, 4, 7, 10},
            new String[]{"1", "3", "5", "b7"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.FIFTH, ToneRole.GUIDE},
            "Tensão natural que empurra para resolução.",
            List.of("Blues", "Jazz", "MPB"),
            "O trítono entre 3 e b7 cria atração. A mão esquerda segura 1 + b7 (shell).",
            new int[]{0, 10},
            new int[]{12, 16, 19},
            "Esq: 1 + b7 (shell) · Dir: tríade maior"
    ),
    MAJ7(
            "maj7", "7M", "maj7", "Δ7",
            "1 · 3 · 5 · 7M",
            new int[]{0, 4, 7, 11},
            new String[]{"1", "3", "5", "7M"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.FIFTH, ToneRole.GUIDE},
            "Luminoso, maduro e elegante — repouso com brilho.",
            List.of("Bossa", "MPB", "Jazz", "Neo-Soul"),
            "Truque rápido: tríade menor montada sobre a 3ª maior acima de 1 + 5.",
            new int[]{0, 7},
            new int[]{16, 19, 23},
            "Esq: 1 + 5 · Dir: tríade menor no 3º grau"
    ),
    M7(
            "m7", "m7", "m7", "-7",
            "1 · b3 · 5 · b7",
            new int[]{0, 3, 7, 10},
            new String[]{"1", "b3", "5", "b7"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.FIFTH, ToneRole.GUIDE},
            "Quente, flexível e relaxado.",
            List.of("Neo-Soul", "Lo-Fi", "Jazz", "MPB"),
            "Truque rápido: tríade maior montada na b3 cria o m7 instantaneamente.",
            new int[]{0, 7},
            new int[]{15, 19, 22},
            "Esq: 1 + 5 · Dir: tríade maior na b3"
    ),
    MAJ9(
            "maj9", "7M(9)", "maj9", "Δ9",
            "1 · 3 · 5 · 7M · 9",
            new int[]{0, 4, 7, 11, 14},
            new String[]{"1", "3", "5", "7M", "9"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.FIFTH, ToneRole.GUIDE, ToneRole.EXTENSION},
            "Sonhador, sofisticado e arejado.",
            List.of("Neo-Soul", "Lo-Fi", "Bossa", "Gospel"),
            "O cluster suave de 7M + 9 + 3 dá brilho cinematográfico sem pesar.",
            new int[]{0, 7},
            new int[]{11, 14, 16},
            "Esq: 1 + 5 · Dir: 7M + 9 + 3 juntas"
    ),
    M11(
            "m11", "m11", "m11", "-11",
            "1 · b3 · b7 · 9 · 11",
            new int[]{0, 3, 10, 14, 17},
            new String[]{"1", "b3", "b7", "9", "11"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.GUIDE, ToneRole.EXTENSION, ToneRole.EXTENSION},
            "Espaçoso, flutuante e moderno.",
            List.of("Neo-Soul", "Worship", "Lo-Fi", "Gospel"),
            "Pense em uma tríade maior um tom abaixo da fundamental sobre 1 + b3.",
            new int[]{0, 3},
            new int[]{10, 14, 17},
            "Esq: 1 + b3 · Dir: tríade maior 1 tom abaixo"
    ),
    ADD9(
            "add9", "(add9)", "add9", "add9",
            "1 · 3 · 5 · 9",
            new int[]{0, 4, 7, 14},
            new String[]{"1", "3", "5", "9"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.FIFTH, ToneRole.EXTENSION},
            "Aberto, esperançoso e cristalino.",
            List.of("Worship", "Pop", "Balada"),
            "Substitui a tríade seca por brilho pop imediato sem criar sétima.",
            new int[]{0, 7},
            new int[]{14, 16, 19},
            "Esq: 1 + 5 · Dir: 9 + 3 + 5 juntas"
    ),
    MAJ7_SHARP11(
            "maj7#11", "7M(#11)", "maj7#11", "Δ7#11",
            "1 · 3 · 7M · 9 · #11",
            new int[]{0, 4, 11, 14, 18},
            new String[]{"1", "3", "7M", "9", "#11"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.GUIDE, ToneRole.EXTENSION, ToneRole.EXTENSION},
            "Lídio, amplo e cinematográfico.",
            List.of("Jazz", "Trilha", "Neo-Soul", "MPB"),
            "Perfeito para o acorde final ou IV grau. A tríade menor na 7M traz o #11.",
            new int[]{0, 4},
            new int[]{11, 14, 18},
            "Esq: 1 + 3 · Dir: tríade menor na 7M"
    ),
    DOM13(
            "13", "7(13)", "13", "13",
            "1 · 3 · b7 · 9 · 13",
            new int[]{0, 4, 10, 14, 21},
            new String[]{"1", "3", "b7", "9", "13"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.GUIDE, ToneRole.EXTENSION, ToneRole.EXTENSION},
            "Dominante aveludado e cheio de groove.",
            List.of("Jazz", "Bossa", "Gospel", "MPB"),
            "Deixe a 5ª de fora e destaque a 13ª na ponta aguda para resolver com elegância.",
            new int[]{0, 10},
            new int[]{14, 16, 21},
            "Esq: 1 + b7 (shell) · Dir: 9 + 3 + 13"
    ),
    M9(
            "m9", "m7(9)", "m9", "-9",
            "1 · b3 · 5 · b7 · 9",
            new int[]{0, 3, 7, 10, 14},
            new String[]{"1", "b3", "5", "b7", "9"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.FIFTH, ToneRole.GUIDE, ToneRole.EXTENSION},
            "Aveludado, urbano e acolhedor.",
            List.of("Neo-Soul", "Lo-Fi", "Jazz", "MPB"),
            "Um dos voicings mais versáteis do piano: 9 + b3 criam calor instantâneo.",
            new int[]{0, 10},
            new int[]{14, 15, 19},
            "Esq: 1 + b7 (shell) · Dir: 9 + b3 + 5"
    ),
    SUS9(
            "9sus4", "7(4/9)", "9sus4", "9sus4",
            "1 · 4 · 5 · b7 · 9",
            new int[]{0, 5, 7, 10, 14},
            new String[]{"1", "4", "5", "b7", "9"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.EXTENSION, ToneRole.FIFTH, ToneRole.GUIDE, ToneRole.EXTENSION},
            "Suspenso, gospel e luminoso.",
            List.of("Gospel", "Worship", "Neo-Soul", "Jazz"),
            "Tríade maior um tom abaixo sobre 1 + 5 cria a tensão elegante de dominante sus.",
            new int[]{0, 7},
            new int[]{10, 14, 17},
            "Esq: 1 + 5 · Dir: tríade maior 1 tom abaixo"
    ),
    SIX_NINE(
            "6/9", "6(9)", "6/9", "6/9",
            "1 · 3 · 5 · 6 · 9",
            new int[]{0, 4, 7, 9, 14},
            new String[]{"1", "3", "5", "6", "9"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.FIFTH, ToneRole.EXTENSION, ToneRole.EXTENSION},
            "Solar, bossa e estável sem atrito de 7M.",
            List.of("Bossa", "MPB", "Jazz"),
            "Excelente alternativa ao 7M quando a melodia repousa na tônica.",
            new int[]{0, 9},
            new int[]{14, 16, 19},
            "Esq: 1 + 6 · Dir: 9 + 3 + 5 juntas"
    ),
    ALT_7SHARP9B13(
            "7#9b13", "7(#9/b13)", "7#9b13", "7alt",
            "1 · 3 · b7 · #9 · b13",
            new int[]{0, 4, 10, 15, 20},
            new String[]{"1", "3", "b7", "#9", "b13"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.GUIDE, ToneRole.EXTENSION, ToneRole.EXTENSION},
            "Tenso, ácido e dramático — pede resolução.",
            List.of("Jazz", "Gospel", "Neo-Soul"),
            "Alterado clássico para preparar acordes menores ou criar impacto antes do I.",
            new int[]{0, 4},
            new int[]{15, 20, 22},
            "Esq: 1 + 3 · Dir: #9 + b13 + b7 (sus2)"
    ),
    DOM7_SHARP11(
            "7#11", "7(#11)", "7#11", "7#11",
            "1 · 3 · b7 · 9 · #11",
            new int[]{0, 4, 10, 14, 18},
            new String[]{"1", "3", "b7", "9", "#11"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.GUIDE, ToneRole.EXTENSION, ToneRole.EXTENSION},
            "Misterioso e flutuante — cor de substituto trítono.",
            List.of("Jazz", "Bossa", "MPB"),
            "Assinatura do bII7 resolvendo meio tom abaixo para o I7M.",
            new int[]{0, 10},
            new int[]{14, 16, 18},
            "Esq: 1 + b7 (shell) · Dir: 9 + 3 + #11 juntas"
    ),
    MIN_MAJ9(
            "m(maj9)", "m7M(9)", "m(maj9)", "-Δ9",
            "1 · b3 · 5 · 7M · 9",
            new int[]{0, 3, 7, 11, 14},
            new String[]{"1", "b3", "5", "7M", "9"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.GUIDE, ToneRole.FIFTH, ToneRole.GUIDE, ToneRole.EXTENSION},
            "Noir, cinematográfico e intenso.",
            List.of("Jazz", "Trilha", "MPB"),
            "Acorde de encerramento dramático em tom menor: tríade maior na 5ª sobre 1 + b3.",
            new int[]{0, 3},
            new int[]{7, 11, 14},
            "Esq: 1 + b3 · Dir: tríade maior no 5º grau"
    ),
    SUS2(
            "sus2", "sus2", "sus2", "sus2",
            "1 · 2 · 5 · 8",
            new int[]{0, 2, 7, 12},
            new String[]{"1", "2", "5", "8"},
            new ToneRole[]{ToneRole.ROOT, ToneRole.EXTENSION, ToneRole.FIFTH, ToneRole.ROOT},
            "Cristalino, ambíguo e arejado.",
            List.of("Worship", "Pop", "Balada"),
            "Sem terça definida, funciona como cama neutra para melodias expressivas.",
            new int[]{0, 7},
            new int[]{12, 14, 19},
            "Esq: 1 + 5 · Dir: 1 + 2 + 5 abertas"
    ),
    MAJ7_OVER_3(
            "maj7/3", "7M/3", "maj7", "Δ7",
            "3 · 5 · 7M · 1",
            new int[]{4, 7, 11, 12},
            new String[]{"3", "5", "7M", "1"},
            new ToneRole[]{ToneRole.GUIDE, ToneRole.FIFTH, ToneRole.GUIDE, ToneRole.ROOT},
            "Fluido e conectivo — o baixo caminha em grau conjunto.",
            List.of("Worship", "Gospel", "Pop", "MPB"),
            "Perfeito para ligar I até IV ou ii sem saltos pesados no baixo.",
            new int[]{4, 7},
            new int[]{11, 12, 16},
            "Esq: 3 + 5 no baixo · Dir: 7M + 1 + 3"
    );

    private static final Map<String, ChordQuality> BY_KEY = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(ChordQuality::key, Function.identity()));

    private final String key;
    private final String brSuffix;
    private final String usSuffix;
    private final String jazzSuffix;
    private final String formula;
    private final int[] offsets;
    private final String[] labels;
    private final ToneRole[] roles;
    private final String vibe;
    private final List<String> styles;
    private final String tip;
    private final int[] lhOffsets;
    private final int[] rhOffsets;
    private final String handTrick;
    private final int pcMask;
    private final int pcCount;
    private final int[] uniquePcOffsets;

    ChordQuality(
            String key,
            String brSuffix,
            String usSuffix,
            String jazzSuffix,
            String formula,
            int[] offsets,
            String[] labels,
            ToneRole[] roles,
            String vibe,
            List<String> styles,
            String tip,
            int[] lhOffsets,
            int[] rhOffsets,
            String handTrick
    ) {
        this.key = key;
        this.brSuffix = brSuffix;
        this.usSuffix = usSuffix;
        this.jazzSuffix = jazzSuffix;
        this.formula = formula;
        this.offsets = offsets;
        this.labels = labels;
        this.roles = roles;
        this.vibe = vibe;
        this.styles = List.copyOf(styles);
        this.tip = tip;
        this.lhOffsets = lhOffsets;
        this.rhOffsets = rhOffsets;
        this.handTrick = handTrick;

        int mask = 0;
        int count = 0;
        for (int off : offsets) {
            int pc = Math.floorMod(off, 12);
            int bit = 1 << pc;
            if ((mask & bit) == 0) {
                mask |= bit;
                count++;
            }
        }
        int[] unique = new int[count];
        int write = 0;
        int seen = 0;
        for (int off : offsets) {
            int pc = Math.floorMod(off, 12);
            int bit = 1 << pc;
            if ((seen & bit) == 0) {
                seen |= bit;
                unique[write++] = pc;
            }
        }
        this.pcMask = mask;
        this.pcCount = count;
        this.uniquePcOffsets = unique;
    }

    public String key() {
        return key;
    }

    public String suffix(NotationStyle style) {
        NotationStyle safeStyle = style == null ? NotationStyle.BR : style;
        return switch (safeStyle) {
            case BR -> brSuffix;
            case US -> usSuffix;
            case JAZZ -> jazzSuffix;
        };
    }

    public String formatSymbol(int rootPc, AccidentalMode acc, NotationStyle not) {
        AccidentalMode safeAcc = acc == null ? AccidentalMode.FLAT : acc;
        return formatSymbol(NoteName.format(rootPc, safeAcc), not);
    }

    /**
     * Formats the symbol over an already spelled root, such as one from
     * {@link NoteName#rootInKey(int, int, AccidentalMode)}.
     */
    public String formatSymbol(String rootName, NotationStyle not) {
        NotationStyle safeNot = not == null ? NotationStyle.BR : not;
        if (this == MAJ7_OVER_3) {
            String baseSuffix = safeNot == NotationStyle.BR ? "7M" : suffix(safeNot);
            return rootName + baseSuffix + "/" + NoteName.spell(rootName, 2, NoteName.parseNotePc(rootName) + 4);
        }
        return rootName + suffix(safeNot);
    }

    public String formula() {
        return formula;
    }

    public int[] offsets() {
        return offsets.clone();
    }

    public int offsetCount() {
        return offsets.length;
    }

    public String[] labels() {
        return labels.clone();
    }

    public ToneRole[] roles() {
        return roles.clone();
    }

    public String vibe() {
        return vibe;
    }

    public List<String> styles() {
        return styles;
    }

    public String tip() {
        return tip;
    }

    public int[] lhOffsets() {
        return lhOffsets.clone();
    }

    public int[] rhOffsets() {
        return rhOffsets.clone();
    }

    public String handTrick() {
        return handTrick;
    }

    /**
     * Resolves degree label for an offset, checking exact match before pitch-class match.
     */
    public String labelForOffset(int targetOffset) {
        int idx = indexForOffset(targetOffset);
        return idx >= 0 ? labels[idx] : "?";
    }

    /**
     * Resolves structural role for an offset, checking exact match before pitch-class match.
     */
    public ToneRole roleForOffset(int targetOffset) {
        int idx = indexForOffset(targetOffset);
        return idx >= 0 ? roles[idx] : ToneRole.EXTENSION;
    }

    /**
     * Returns unique pitch-class offsets (0..11) belonging to this chord quality.
     */
    public int[] uniquePitchClassOffsets() {
        return uniquePcOffsets.clone();
    }

    public int pcMask() {
        return pcMask;
    }

    public int pcCount() {
        return pcCount;
    }

    int[] offsetsRaw() {
        return offsets;
    }

    int[] lhOffsetsRaw() {
        return lhOffsets;
    }

    int[] rhOffsetsRaw() {
        return rhOffsets;
    }

    int[] uniquePitchClassOffsetsRaw() {
        return uniquePcOffsets;
    }

    public static Optional<ChordQuality> fromKey(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_KEY.get(key.trim()));
    }

    private int indexForOffset(int targetOffset) {
        for (int i = 0; i < offsets.length; i++) {
            if (offsets[i] == targetOffset) {
                return i;
            }
        }
        int targetPc = Math.floorMod(targetOffset, 12);
        for (int i = 0; i < offsets.length; i++) {
            if (Math.floorMod(offsets[i], 12) == targetPc) {
                return i;
            }
        }
        return -1;
    }
}
