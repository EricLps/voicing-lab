package com.ericlopes.voicinglab.theory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.IntFunction;

/**
 * Reharmonization rules engine supporting style transformations, substitutions,
 * passing chords, and melodic/bass connector fills inside piano range.
 */
public final class ReharmEngine {

    private ReharmEngine() {
    }

    public record ReharmBar(
            int origRootPc,
            ChordQuality origQuality,
            String origSymbol,
            int rootPc,
            ChordQuality quality,
            String reason,
            boolean passing
    ) {
    }

    public record SubstitutionOption(int rootPc, ChordQuality quality, String tag, String reason) {
    }

    public record PassingChord(int rootPc, ChordQuality quality, String tag, String reason) {
    }

    public record PassingFill(String title, String hand, String desc, int[] midis, List<String> labels) {
        public PassingFill {
            midis = Objects.requireNonNull(midis, "midis").clone();
            labels = List.copyOf(Objects.requireNonNull(labels, "labels"));
        }

        @Override
        public int[] midis() {
            return midis.clone();
        }
    }

    public static ReharmBar suggestForChord(
            int rootPc,
            ChordQuality q,
            ReharmStyle style,
            int keyPc,
            AccidentalMode acc,
            NotationStyle not
    ) {
        Objects.requireNonNull(q, "quality");
        ReharmStyle safeStyle = style == null ? ReharmStyle.ORIG : style;
        AccidentalMode safeAcc = acc == null ? AccidentalMode.FLAT : acc;
        NotationStyle safeNot = not == null ? NotationStyle.BR : not;

        int r = NoteName.wrapPc(rootPc);
        int deg = NoteName.wrapPc(r - keyPc);
        String origSymbol = q.formatSymbol(NoteName.rootInKey(keyPc, r, safeAcc), safeNot);

        if (safeStyle == ReharmStyle.ORIG) {
            return new ReharmBar(r, q, origSymbol, r, q, "Original sem alteração.", false);
        }

        return switch (safeStyle) {
            case NEOSOUL -> switch (q) {
                case MAJ, MAJ7, ADD9, SUS2 -> deg == 5
                        ? new ReharmBar(r, q, origSymbol, r, ChordQuality.MAJ9, "IV com 7M(9) aveludado.", false)
                        : new ReharmBar(r, q, origSymbol, r, ChordQuality.MAJ9, "Tônica Neo-Soul com 9ª luminosa.", false);
                case MIN, M7 -> new ReharmBar(r, q, origSymbol, r, deg == 2 ? ChordQuality.M11 : ChordQuality.M9,
                        deg == 2 ? "ii em m11 para clima espaçoso." : "Menor quente com nona.", false);
                case DOM7, DOM13 -> new ReharmBar(r, q, origSymbol, r, ChordQuality.SUS9, "Dominante suspenso elegante.", false);
                default -> new ReharmBar(r, q, origSymbol, r, q, "Extensão já alinhada ao Neo-Soul.", false);
            };
            case WORSHIP -> switch (q) {
                case MAJ, MAJ7 -> deg == 0
                        ? new ReharmBar(r, q, origSymbol, r, ChordQuality.ADD9, "Brilho aberto pop/worship sem sétima.", false)
                        : new ReharmBar(r, q, origSymbol, r, ChordQuality.SUS2, "IV suspenso amplo para sustentar melodia.", false);
                case MIN, M7 -> new ReharmBar(r, q, origSymbol, r, ChordQuality.M11, "Acorde menor aberto com 11ª.", false);
                case DOM7, DOM13 -> new ReharmBar(r, q, origSymbol, r, ChordQuality.SUS9, "Elimina atrito de trítono mantendo tensão suave.", false);
                default -> new ReharmBar(r, q, origSymbol, r, q, "Cor ampla mantida.", false);
            };
            case JAZZ -> switch (q) {
                case MAJ, MAJ7 -> deg == 5
                        ? new ReharmBar(r, q, origSymbol, r, ChordQuality.MAJ7_SHARP11, "Cor lídia moderna sobre o IV grau.", false)
                        : new ReharmBar(r, q, origSymbol, r, ChordQuality.SIX_NINE, "Tônica 6(9) equilibrada para condução.", false);
                case MIN, M7 -> new ReharmBar(r, q, origSymbol, r, ChordQuality.M9, "Menor com nona clássico de jazz.", false);
                case DOM7 -> deg == 7
                        ? new ReharmBar(r, q, origSymbol, NoteName.wrapPc(r + 6), ChordQuality.DOM7_SHARP11, "Substituto trítono bII7(#11) resolvendo por semitom.", false)
                        : new ReharmBar(r, q, origSymbol, r, ChordQuality.ALT_7SHARP9B13, "Dominante alterado para preparar resolução.", false);
                case DOM13 -> new ReharmBar(r, q, origSymbol, NoteName.wrapPc(r + 6), ChordQuality.DOM7_SHARP11, "Troca o V13 pelo bII7(#11) cromático.", false);
                default -> new ReharmBar(r, q, origSymbol, r, q, "Voicing avançado preservado.", false);
            };
            case ORIG -> new ReharmBar(r, q, origSymbol, r, q, "Original sem alteração.", false);
        };
    }

    public static List<ReharmBar> fromTemplate(
            CurriculumCatalog.ReharmTemplate template,
            int keyPc,
            ReharmStyle style,
            AccidentalMode acc,
            NotationStyle not
    ) {
        Objects.requireNonNull(template, "template");
        List<ReharmBar> bars = new ArrayList<>(template.chords().size());
        for (CurriculumCatalog.ReharmTemplateChord tc : template.chords()) {
            int root = NoteName.wrapPc(keyPc + tc.degreeOffset());
            bars.add(suggestForChord(root, tc.quality(), style, keyPc, acc, not));
        }
        return bars;
    }

    public static List<ReharmBar> fromCifra(
            String raw,
            int keyPc,
            ReharmStyle style,
            AccidentalMode acc,
            NotationStyle not
    ) {
        List<ChordParser.ParsedChord> parsed = ChordParser.parseProgression(raw);
        if (parsed.isEmpty()) {
            return List.of();
        }
        List<ReharmBar> bars = new ArrayList<>(parsed.size());
        for (ChordParser.ParsedChord pc : parsed) {
            bars.add(suggestForChord(pc.rootPc(), pc.quality(), style, keyPc, acc, not));
        }
        return bars;
    }

    /**
     * Reapplies a new stylistic target while preserving any inserted passing chords verbatim.
     */
    public static List<ReharmBar> reapplyStyle(
            List<ReharmBar> current,
            int keyPc,
            ReharmStyle newStyle,
            AccidentalMode acc,
            NotationStyle not
    ) {
        if (current == null || current.isEmpty()) {
            return List.of();
        }
        List<ReharmBar> updated = new ArrayList<>(current.size());
        for (ReharmBar bar : current) {
            if (bar.passing()) {
                updated.add(bar);
            } else {
                updated.add(suggestForChord(bar.origRootPc(), bar.origQuality(), newStyle, keyPc, acc, not));
            }
        }
        return updated;
    }

    public static List<SubstitutionOption> substitutionOptions(int rootPc, ChordQuality q, int keyPc) {
        Objects.requireNonNull(q, "quality");
        int r = NoteName.wrapPc(rootPc);
        int deg = NoteName.wrapPc(r - keyPc);
        List<SubstitutionOption> opts = new ArrayList<>(4);

        switch (q) {
            case DOM7, DOM13, SUS9, ALT_7SHARP9B13, DOM7_SHARP11 -> {
                opts.add(new SubstitutionOption(NoteName.wrapPc(r + 6), ChordQuality.DOM7_SHARP11, "Trítono", "Mesmo trítono (3ª/b7) com baixo meio tom acima do alvo."));
                opts.add(new SubstitutionOption(r, ChordQuality.SUS9, "Suspenso", "Segura a tensão com 4ª e 9ª antes de resolver."));
                opts.add(new SubstitutionOption(r, ChordQuality.ALT_7SHARP9B13, "Alterado", "Adiciona #9 e b13 para impacto dramático."));
                opts.add(new SubstitutionOption(r, ChordQuality.DOM13, "Veludo", "Substitui a 5ª pela 13ª brilhante no topo."));
            }
            case MIN, M7, M9, M11, MIN_MAJ9 -> {
                opts.add(new SubstitutionOption(NoteName.wrapPc(r + 3), ChordQuality.MAJ7, "Relativo maior", "Abre o acorde menor usando o relativo maior."));
                opts.add(new SubstitutionOption(r, ChordQuality.M11, "Cor m11", "Traz abertura flutuante moderna."));
                opts.add(new SubstitutionOption(r, ChordQuality.M9, "Cor m7(9)", "Adiciona calor aveludado na mão direita."));
                opts.add(new SubstitutionOption(r, ChordQuality.MIN_MAJ9, "Noir", "Troca b7 por 7M criando cor cinematográfica."));
            }
            default -> {
                opts.add(new SubstitutionOption(NoteName.wrapPc(r + 9), ChordQuality.M9, "Relativo menor", "Mesmas notas guias com base mais introspectiva."));
                opts.add(new SubstitutionOption(r, ChordQuality.MAJ7_OVER_3, "Inversão /3", "Move o baixo para a terça para condução escalar."));
                opts.add(new SubstitutionOption(r, deg == 5 ? ChordQuality.MAJ7_SHARP11 : ChordQuality.MAJ9, deg == 5 ? "Lídio #11" : "Cor 7M(9)", "Adiciona cor de extensão sem mudar a função."));
                if (deg == 5) {
                    opts.add(new SubstitutionOption(r, ChordQuality.M9, "Empréstimo ivm", "Troca o IV maior pelo quarto menor nostálgico."));
                } else {
                    opts.add(new SubstitutionOption(r, ChordQuality.SIX_NINE, "Bossa 6(9)", "Substitui a 7M pela 6ª + 9ª luminosas."));
                }
            }
        }
        return opts;
    }

    public static List<PassingChord> passingChordsBetween(
            int fromRootPc,
            ChordQuality fromQ,
            int toRootPc,
            ChordQuality toQ
    ) {
        int target = NoteName.wrapPc(toRootPc);
        int domOfTarget = NoteName.wrapPc(target + 7);
        int tritoneOfTarget = NoteName.wrapPc(target + 1);
        int chromBelow = NoteName.wrapPc(target - 1);
        int subdomOfTarget = NoteName.wrapPc(target + 5);

        List<PassingChord> list = new ArrayList<>(4);
        list.add(new PassingChord(domOfTarget, ChordQuality.DOM13, "V7 / alvo", "Dominante secundário que prepara diretamente o próximo acorde."));
        list.add(new PassingChord(tritoneOfTarget, ChordQuality.DOM7_SHARP11, "bII7 / alvo", "Aproximação cromática descendente com trítono compartilhado."));
        if (toQ == ChordQuality.MIN || toQ == ChordQuality.M7 || toQ == ChordQuality.M9 || toQ == ChordQuality.M11) {
            list.add(new PassingChord(domOfTarget, ChordQuality.ALT_7SHARP9B13, "V7alt / alvo", "Tensão alterada ideal para chegar em acorde menor."));
        } else {
            list.add(new PassingChord(chromBelow, ChordQuality.MAJ7_OVER_3, "Baixo asc.", "Inversão preparando a chegada por semitom."));
        }
        if (NoteName.wrapPc(fromRootPc) != subdomOfTarget) {
            list.add(new PassingChord(subdomOfTarget, ChordQuality.SUS9, "Susp. ponte", "Alívio suspenso criando ponte fluida antes do alvo."));
        }
        return list;
    }

    public static List<PassingFill> passingFillsBetween(
            int fromRootPc,
            ChordQuality fromQ,
            int toRootPc,
            ChordQuality toQ,
            AccidentalMode acc
    ) {
        AccidentalMode safeAcc = acc == null ? AccidentalMode.FLAT : acc;
        return passingFills(fromRootPc, fromQ, toRootPc, toQ, pc -> NoteName.format(pc, safeAcc));
    }

    /** Same phrases, with roots and bass notes spelled inside a key: in D the bass walks to F#, never to Gb. */
    public static List<PassingFill> passingFillsInKey(
            int fromRootPc,
            ChordQuality fromQ,
            int toRootPc,
            ChordQuality toQ,
            int keyPc,
            AccidentalMode acc
    ) {
        AccidentalMode safeAcc = acc == null ? AccidentalMode.FLAT : acc;
        return passingFills(fromRootPc, fromQ, toRootPc, toQ, pc -> NoteName.rootInKey(keyPc, pc, safeAcc));
    }

    private static List<PassingFill> passingFills(
            int fromRootPc,
            ChordQuality fromQ,
            int toRootPc,
            ChordQuality toQ,
            IntFunction<String> speller
    ) {
        int fromR = NoteName.wrapPc(fromRootPc);
        int toR = NoteName.wrapPc(toRootPc);

        // 1. Chromatic or scalar bass walk in LH strictly inside [41..76].
        int startBass = clampRange(48 + fromR, NoteName.PIANO_MIN, 55);
        int targetBass = clampRange(48 + toR, NoteName.PIANO_MIN, 59);
        int diff = targetBass - startBass;
        if (diff > 6) {
            targetBass -= 12;
        } else if (diff < -6) {
            targetBass += 12;
        }
        targetBass = VoicingEngine.clampMidi(targetBass);

        int[] bassWalk = buildStepWalk(startBass, targetBass);
        List<String> bassLabels = new ArrayList<>(bassWalk.length);
        for (int m : bassWalk) {
            bassLabels.add(NoteName.withOctave(speller.apply(NoteName.wrapPc(m)), m));
        }

        // 2. RH connector arpeggio linking upper tones of fromQ to toQ.
        int[] fromOff = fromQ.uniquePitchClassOffsetsRaw();
        int[] toOff = toQ.uniquePitchClassOffsetsRaw();
        int n1 = clampRange(60 + fromR + fromOff[fromOff.length - 1], 56, 74);
        int n2 = clampRange(60 + fromR + fromOff[Math.min(1, fromOff.length - 1)] + 12, 58, 76);
        int n3 = clampRange(60 + toR + toOff[Math.min(2, toOff.length - 1)], 56, 74);
        int n4 = clampRange(60 + toR + toOff[0] + 12, 58, 76);

        int[] rhFill = new int[]{
                VoicingEngine.clampMidi(n1),
                VoicingEngine.clampMidi(n2),
                VoicingEngine.clampMidi(n3),
                VoicingEngine.clampMidi(n4)
        };
        List<String> rhLabels = new ArrayList<>(rhFill.length);
        String fromName = speller.apply(fromR);
        String toName = speller.apply(toR);
        for (int i = 0; i < rhFill.length; i++) {
            boolean leaving = i < 2;
            int root = leaving ? fromR : toR;
            ChordQuality q = leaving ? fromQ : toQ;
            String degree = q.labelForOffset(NoteName.wrapPc(rhFill[i] - root));
            String name = NoteName.spellDegree(leaving ? fromName : toName, degree, rhFill[i]);
            rhLabels.add(NoteName.withOctave(name, rhFill[i]));
        }

        return List.of(
                new PassingFill(
                        "Caminhada no baixo",
                        "LH",
                        "Linha curta na mão esquerda conectando as fundamentais sem saltos.",
                        bassWalk,
                        bassLabels
                ),
                new PassingFill(
                        "Arpejo de ligação",
                        "RH",
                        "Frase leve de quatro notas preparando o topo do próximo acorde.",
                        rhFill,
                        rhLabels
                )
        );
    }

    private static int[] buildStepWalk(int start, int end) {
        if (start == end) {
            return new int[]{
                    VoicingEngine.clampMidi(start),
                    VoicingEngine.clampMidi(start + 2),
                    VoicingEngine.clampMidi(start + 1),
                    VoicingEngine.clampMidi(end)
            };
        }
        int step = end > start ? 1 : -1;
        int dist = Math.abs(end - start);
        int len = Math.min(4, dist + 1);
        int[] walk = new int[len];
        walk[0] = VoicingEngine.clampMidi(start);
        walk[len - 1] = VoicingEngine.clampMidi(end);
        for (int i = 1; i < len - 1; i++) {
            int raw = start + Math.round((end - start) * (i / (float) (len - 1)));
            if (raw == walk[i - 1]) {
                raw += step;
            }
            walk[i] = VoicingEngine.clampMidi(raw);
        }
        return walk;
    }

    private static int clampRange(int midi, int min, int max) {
        int m = midi;
        while (m < min) {
            m += 12;
        }
        while (m > max) {
            m -= 12;
        }
        return VoicingEngine.clampMidi(m);
    }
}
