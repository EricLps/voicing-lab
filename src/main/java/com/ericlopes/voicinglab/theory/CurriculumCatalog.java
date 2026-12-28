package com.ericlopes.voicinglab.theory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;

/**
 * Curated curriculum catalog: lessons, progressions, voice-leading pairs, arpeggio patterns,
 * reharmonization templates, functional grid sections, 3-tier chord trails, and ear-training generator.
 */
public final class CurriculumCatalog {

    private CurriculumCatalog() {
    }

    public record LessonChord(
            int degreeOffset,
            ChordQuality quality,
            String roman,
            String why,
            String hands,
            String where
    ) {
    }

    public record LessonModule(
            String id,
            String title,
            String diff,
            String subtitle,
            List<LessonChord> chords
    ) {
        public LessonModule {
            chords = List.copyOf(chords);
        }
    }

    public record ProgChord(int degreeOffset, ChordQuality quality, String roman, int beats) {
    }

    public record Progression(
            String id,
            String name,
            String style,
            int bpm,
            String desc,
            List<ProgChord> chords
    ) {
        public Progression {
            chords = List.copyOf(chords);
        }
    }

    public record VlPair(
            String id,
            String title,
            String tag,
            String desc,
            int fromOffset,
            ChordQuality fromQuality,
            String fromRoman,
            int toOffset,
            ChordQuality toQuality,
            String toRoman
    ) {
    }

    public record ArpStep(int toneIndex, Hand hand, int finger, double beatOffset, int durationUnits) {
    }

    public record ArpeggioPattern(
            String id,
            String name,
            String style,
            int bpm,
            String desc,
            List<ArpStep> steps
    ) {
        public ArpeggioPattern {
            steps = List.copyOf(steps);
        }
    }

    public record ReharmTemplateChord(int degreeOffset, ChordQuality quality, String roman) {
    }

    public record ReharmTemplate(
            String id,
            String name,
            String desc,
            List<ReharmTemplateChord> chords
    ) {
        public ReharmTemplate {
            chords = List.copyOf(chords);
        }
    }

    public record GridSlot(
            int degreeOffset,
            ChordQuality quality,
            String roman,
            String hint,
            List<ChordQuality> variations
    ) {
        public GridSlot {
            variations = List.copyOf(variations);
        }
    }

    public record HarmonicSection(
            HarmonicFunction function,
            String name,
            String subtitle,
            List<GridSlot> slots
    ) {
        public HarmonicSection {
            slots = List.copyOf(slots);
        }
    }

    public record TrailTier(
            String id,
            String name,
            String desc,
            List<ChordQuality> qualities
    ) {
        public TrailTier {
            qualities = List.copyOf(qualities);
        }
    }

    public record EarChallenge(
            String mode,
            int rootPc,
            ChordQuality quality,
            VoicedChord chord,
            List<ChordQuality> options,
            String prompt
    ) {
        public EarChallenge {
            options = List.copyOf(options);
        }
    }

    private static final List<LessonModule> LESSON_MODULES = List.of(
            new LessonModule(
                    "m1-space",
                    "1. Espaço e Respiro",
                    "Iniciante",
                    "Como abrir tríades simples com 1 + 5 na esquerda e cores luminosas na direita.",
                    List.of(
                            new LessonChord(0, ChordQuality.MAJ, "I", "Fundação clara para sentir a estabilidade da tônica aberta.", "Esq: 1 + 5 · Dir: tríade maior", "Início e fechamento de frases"),
                            new LessonChord(5, ChordQuality.ADD9, "IV", "A nona adiciona brilho pop sem perder o repouso do quarto grau.", "Esq: 1 + 5 · Dir: 9 + 3 + 5", "Refrões Worship e baladas"),
                            new LessonChord(9, ChordQuality.M7, "vi", "Tríade maior na terça menor transforma o vi em acorde quente.", "Esq: 1 + 5 · Dir: tríade maior na b3", "Versos reflexivos e pontes"),
                            new LessonChord(7, ChordQuality.SUS2, "V", "Suspende a terça e evita o clichê seco de tríade dominante.", "Esq: 1 + 5 · Dir: 1 + 2 + 5", "Aberturas amplas antes do I")
                    )
            ),
            new LessonModule(
                    "m2-shells",
                    "2. Shells 1 + 7",
                    "Iniciante",
                    "A mão esquerda segura apenas a estrutura essencial enquanto a direita colore.",
                    List.of(
                            new LessonChord(2, ChordQuality.M9, "ii", "O shell 1 + b7 libera a mão direita para o cluster 9 + b3 + 5.", "Esq: 1 + b7 · Dir: 9 + b3 + 5", "Cadência ii–V–I moderna"),
                            new LessonChord(7, ChordQuality.DOM13, "V", "Elimina a quinta e projeta a décima terceira no topo.", "Esq: 1 + b7 · Dir: 9 + 3 + 13", "Resolução aveludada de jazz e MPB"),
                            new LessonChord(0, ChordQuality.MAJ7, "I", "Contraste luminoso após o shell dominante do quinto grau.", "Esq: 1 + 5 · Dir: tríade menor na 3ª", "Final de cadência maior"),
                            new LessonChord(9, ChordQuality.M7, "vi", "Retorno suave ao relativo menor com movimento contido.", "Esq: 1 + 5 · Dir: tríade maior na b3", "Turnaround de 4 compassos")
                    )
            ),
            new LessonModule(
                    "m3-maj9",
                    "3. Universo 7M(9)",
                    "Iniciante",
                    "Domine o acorde assinatura da Bossa, do Lo-Fi e do Neo-Soul.",
                    List.of(
                            new LessonChord(0, ChordQuality.MAJ9, "I", "O intervalo de segunda entre 7M e 9 cria brilho sofisticado.", "Esq: 1 + 5 · Dir: 7M + 9 + 3", "Tônica de baladas e Lo-Fi"),
                            new LessonChord(5, ChordQuality.MAJ9, "IV", "Mantém a textura arejada ao subir para o subdominante.", "Esq: 1 + 5 · Dir: 7M + 9 + 3", "Grooves Neo-Soul lentos"),
                            new LessonChord(0, ChordQuality.SIX_NINE, "I", "Alternativa solar ao 7M quando a melodia segura a fundamental.", "Esq: 1 + 6 · Dir: 9 + 3 + 5", "Bossa Nova e finais leves"),
                            new LessonChord(5, ChordQuality.MAJ7_SHARP11, "IV", "O #11 abre horizonte lídio cinematográfico sobre o IV grau.", "Esq: 1 + 3 · Dir: tríade menor na 7M", "Trilhas, MPB e encerramentos")
                    )
            ),
            new LessonModule(
                    "m4-minor-colors",
                    "4. Menores Aveludados",
                    "Intermediário",
                    "Texturas modernas para ii, iii e vi usando nona e décima primeira.",
                    List.of(
                            new LessonChord(2, ChordQuality.M9, "ii", "Equilíbrio entre calor e definição no preparo subdominante.", "Esq: 1 + b7 · Dir: 9 + b3 + 5", "Base de jazz e Neo-Soul"),
                            new LessonChord(2, ChordQuality.M11, "ii", "Tríade maior um tom abaixo entrega leveza imediata.", "Esq: 1 + b3 · Dir: tríade maior 1 tom abaixo", "Vamps modais e Worship"),
                            new LessonChord(4, ChordQuality.M7, "iii", "Ponte silenciosa que prepara o vi sem peso no baixo.", "Esq: 1 + 5 · Dir: tríade maior na b3", "Descida I–iii–vi–ii"),
                            new LessonChord(9, ChordQuality.M11, "vi", "Acorde de respiro emocional para sustentar melodias longas.", "Esq: 1 + b3 · Dir: tríade maior 1 tom abaixo", "Pontes e introduções")
                    )
            ),
            new LessonModule(
                    "m5-sus-gospel",
                    "5. Dominantes Suspensos",
                    "Intermediário",
                    "Segure a tensão elegante de 7(4/9) antes de revelar a terça.",
                    List.of(
                            new LessonChord(7, ChordQuality.SUS9, "V", "Cria expectativa aberta típica de gospel e jazz contemporâneo.", "Esq: 1 + 5 · Dir: tríade maior 1 tom abaixo", "Preparação elegante para o I"),
                            new LessonChord(7, ChordQuality.DOM13, "V", "A quarta cai para a terça maior mantendo a nona viva.", "Esq: 1 + b7 · Dir: 9 + 3 + 13", "Segundo tempo do compasso dominante"),
                            new LessonChord(0, ChordQuality.MAJ9, "I", "Chegada ampla e serena depois da resolução suspensa.", "Esq: 1 + 5 · Dir: 7M + 9 + 3", "Resolução de refrão"),
                            new LessonChord(5, ChordQuality.SUS2, "IV", "Mantém o clima aberto antes de recomeçar o ciclo.", "Esq: 1 + 5 · Dir: 1 + 2 + 5", "Retorno suave ao verso")
                    )
            ),
            new LessonModule(
                    "m6-slash-bass",
                    "6. Baixo Caminhando",
                    "Intermediário",
                    "Use inversões sobre a terça para ligar graus vizinhos sem saltos.",
                    List.of(
                            new LessonChord(0, ChordQuality.MAJ7, "I", "Estabelece a fundamental antes do movimento escalar.", "Esq: 1 + 5 · Dir: tríade menor na 3ª", "Primeiro compasso da frase"),
                            new LessonChord(0, ChordQuality.MAJ7_OVER_3, "I/3", "Leva o baixo ao terceiro grau caminhando um semitom até o IV.", "Esq: 3 + 5 · Dir: 7M + 1 + 3", "Ligação clássica do I para o IV"),
                            new LessonChord(5, ChordQuality.MAJ7, "IV", "Recebe o baixo vindo da terça sem choque harmônico.", "Esq: 1 + 5 · Dir: tríade menor na 3ª", "Expansão do refrão"),
                            new LessonChord(7, ChordQuality.SUS9, "V", "Fecha a linha ascendente do baixo preparando a volta.", "Esq: 1 + 5 · Dir: tríade maior 1 tom abaixo", "Fim de seção")
                    )
            ),
            new LessonModule(
                    "m7-borrowed",
                    "7. Empréstimo Modal",
                    "Intermediário",
                    "Cores da tonalidade menor paralela trazendo nostalgia imediata.",
                    List.of(
                            new LessonChord(0, ChordQuality.MAJ9, "I", "Define o ambiente luminoso maior antes do contraste.", "Esq: 1 + 5 · Dir: 7M + 9 + 3", "Início de balada"),
                            new LessonChord(5, ChordQuality.MAJ7, "IV", "Prepara o ouvido para o quarto grau antes da troca de modo.", "Esq: 1 + 5 · Dir: tríade menor na 3ª", "Meio da frase"),
                            new LessonChord(5, ChordQuality.M9, "iv", "O quarto menor emprestado derruba a terça para a nostalgia pura.", "Esq: 1 + b7 · Dir: 9 + b3 + 5", "Clímax emocional de filmes e pop"),
                            new LessonChord(0, ChordQuality.SIX_NINE, "I", "Acolhe a resolução do ivm7 com brilho contido.", "Esq: 1 + 6 · Dir: 9 + 3 + 5", "Desfecho suave")
                    )
            ),
            new LessonModule(
                    "m8-tritone",
                    "8. Substituto Trítono",
                    "Avançado",
                    "Troque o V7 pelo dominante meio tom acima da tônica.",
                    List.of(
                            new LessonChord(2, ChordQuality.M9, "ii", "Ponto de partida clássico em movimento cromaticamente descendente.", "Esq: 1 + b7 · Dir: 9 + b3 + 5", "Início do ii–bII–I"),
                            new LessonChord(1, ChordQuality.DOM7_SHARP11, "bII7", "Compartilha o mesmo trítono do V7 enquanto o baixo desce meio tom.", "Esq: 1 + b7 · Dir: 9 + 3 + #11", "Jazz, Bossa e MPB"),
                            new LessonChord(0, ChordQuality.MAJ9, "I", "Chegada líquida com voz cromática resolvendo na tônica.", "Esq: 1 + 5 · Dir: 7M + 9 + 3", "Resolução principal"),
                            new LessonChord(0, ChordQuality.MAJ7_SHARP11, "I", "Estende a sensação moderna com cor lídia no encerramento.", "Esq: 1 + 3 · Dir: tríade menor na 7M", "Acorde final")
                    )
            ),
            new LessonModule(
                    "m9-altered",
                    "9. Tensão Alterada",
                    "Avançado",
                    "Use #9 e b13 para preparar acordes menores ou criar impacto dramático.",
                    List.of(
                            new LessonChord(9, ChordQuality.M9, "vi", "Alvo menor preparado com tensão forte.", "Esq: 1 + b7 · Dir: 9 + b3 + 5", "Início do ciclo menor"),
                            new LessonChord(2, ChordQuality.M11, "ii", "Abre espaço moderno antes da dominante alterada.", "Esq: 1 + b3 · Dir: tríade maior 1 tom abaixo", "Preparação intermediária"),
                            new LessonChord(7, ChordQuality.ALT_7SHARP9B13, "V7alt", "Empilha #9 e b13 acima de 1 + 3 criando máxima atração.", "Esq: 1 + 3 · Dir: #9 + b13 + b7", "Clímax antes do I"),
                            new LessonChord(0, ChordQuality.MIN_MAJ9, "i", "Encerramento noir cinematográfico em tom menor.", "Esq: 1 + b3 · Dir: tríade maior na 5ª", "Finais dramáticos")
                    )
            ),
            new LessonModule(
                    "m10-turnaround",
                    "10. Turnaround Completo",
                    "Avançado",
                    "Junte cores lídias, dominantes secundários e condução mínima.",
                    List.of(
                            new LessonChord(0, ChordQuality.MAJ9, "I", "Base elegante que inicia o giro harmônico.", "Esq: 1 + 5 · Dir: 7M + 9 + 3", "Compasso 1"),
                            new LessonChord(9, ChordQuality.ALT_7SHARP9B13, "VI7alt", "Dominante alterado apontando com força para o ii.", "Esq: 1 + 3 · Dir: #9 + b13 + b7", "Compasso 2"),
                            new LessonChord(2, ChordQuality.M9, "ii", "Recebe a tensão de VI7alt sem saltos abruptos.", "Esq: 1 + b7 · Dir: 9 + b3 + 5", "Compasso 3"),
                            new LessonChord(7, ChordQuality.DOM13, "V", "Conduz de volta ao I com máxima fluidez.", "Esq: 1 + b7 · Dir: 9 + 3 + 13", "Compasso 4")
                    )
            )
    );

    private static final List<Progression> PROGRESSIONS = List.of(
            new Progression(
                    "neosoul", "Neo-Soul Velvet", "Neo-Soul", 76,
                    "Quatro compassos aveludados misturando m11, 7M(9) e dominante suspenso.",
                    List.of(
                            new ProgChord(2, ChordQuality.M11, "ii", 4),
                            new ProgChord(7, ChordQuality.SUS9, "V", 4),
                            new ProgChord(0, ChordQuality.MAJ9, "I", 4),
                            new ProgChord(9, ChordQuality.M9, "vi", 4)
                    )
            ),
            new Progression(
                    "lofi", "Lo-Fi Rainy Window", "Lo-Fi", 72,
                    "Loop nostálgico de IV e iii descendo para ii e V suave.",
                    List.of(
                            new ProgChord(5, ChordQuality.MAJ9, "IV", 4),
                            new ProgChord(4, ChordQuality.M7, "iii", 4),
                            new ProgChord(2, ChordQuality.M9, "ii", 4),
                            new ProgChord(7, ChordQuality.DOM13, "V", 4)
                    )
            ),
            new Progression(
                    "worship", "Worship Open Sky", "Worship", 68,
                    "Baixo caminhando sobre I/3 com acordes amplos e cristalinos.",
                    List.of(
                            new ProgChord(0, ChordQuality.ADD9, "I", 4),
                            new ProgChord(0, ChordQuality.MAJ7_OVER_3, "I/3", 4),
                            new ProgChord(5, ChordQuality.SUS2, "IV", 4),
                            new ProgChord(9, ChordQuality.M11, "vi", 4)
                    )
            ),
            new Progression(
                    "gospel", "Gospel Talk Music", "Gospel", 74,
                    "Movimento suspenso com dominante alterado preparando o retorno.",
                    List.of(
                            new ProgChord(5, ChordQuality.MAJ9, "IV", 4),
                            new ProgChord(7, ChordQuality.SUS9, "V", 4),
                            new ProgChord(4, ChordQuality.M7, "iii", 4),
                            new ProgChord(9, ChordQuality.ALT_7SHARP9B13, "VI7alt", 4)
                    )
            ),
            new Progression(
                    "pop", "Pop Moderno", "Pop", 92,
                    "A clássica I–V–vi–IV vestida com aberturas modernas.",
                    List.of(
                            new ProgChord(0, ChordQuality.ADD9, "I", 4),
                            new ProgChord(7, ChordQuality.SUS2, "V", 4),
                            new ProgChord(9, ChordQuality.M7, "vi", 4),
                            new ProgChord(5, ChordQuality.MAJ7, "IV", 4)
                    )
            ),
            new Progression(
                    "borrowed", "Empréstimo Nostálgico", "Balada", 70,
                    "Queda do IV maior para o ivm9 antes de repousar em 6(9).",
                    List.of(
                            new ProgChord(0, ChordQuality.MAJ9, "I", 4),
                            new ProgChord(5, ChordQuality.MAJ7, "IV", 4),
                            new ProgChord(5, ChordQuality.M9, "iv", 4),
                            new ProgChord(0, ChordQuality.SIX_NINE, "I", 4)
                    )
            ),
            new Progression(
                    "tritone", "Descida Cromática", "Jazz", 84,
                    "Substituição trítono clássica ligando ii até I por meio tom.",
                    List.of(
                            new ProgChord(2, ChordQuality.M9, "ii", 4),
                            new ProgChord(1, ChordQuality.DOM7_SHARP11, "bII7", 4),
                            new ProgChord(0, ChordQuality.MAJ9, "I", 4),
                            new ProgChord(0, ChordQuality.MAJ7_SHARP11, "I#11", 4)
                    )
            ),
            new Progression(
                    "bossa", "Bossa Solar", "Bossa", 118,
                    "Cadência carioca com 6(9), II dominante lídio e ii–V leve.",
                    List.of(
                            new ProgChord(0, ChordQuality.SIX_NINE, "I", 4),
                            new ProgChord(2, ChordQuality.DOM7_SHARP11, "II7", 4),
                            new ProgChord(2, ChordQuality.M7, "ii", 4),
                            new ProgChord(7, ChordQuality.DOM13, "V", 4)
                    )
            )
    );

    private static final List<VlPair> VL_PAIRS = List.of(
            new VlPair("ii-v", "ii9 para V13", "Essencial", "A nona e a quinta do ii conduzem diretamente às extensões do V13.", 2, ChordQuality.M9, "ii", 7, ChordQuality.DOM13, "V"),
            new VlPair("v-i", "V13 para I7M(9)", "Resolução", "A 13ª cai suave para a 9ª enquanto 3 e b7 resolvem por grau conjunto.", 7, ChordQuality.DOM13, "V", 0, ChordQuality.MAJ9, "I"),
            new VlPair("vi-ii", "vi7 para ii9", "Ciclo", "Queda de quinta mantendo notas em comum na mão direita.", 9, ChordQuality.M7, "vi", 2, ChordQuality.M9, "ii"),
            new VlPair("i-i3", "I7M para I7M/3", "Baixo", "O acorde permanece luminoso enquanto o baixo sobe até a terça.", 0, ChordQuality.MAJ7, "I", 0, ChordQuality.MAJ7_OVER_3, "I/3"),
            new VlPair("iv-v", "IV7M para V7(4/9)", "Suspenso", "Pequenos ajustes na direita elevam o subdominante ao dominante sus.", 5, ChordQuality.MAJ7, "IV", 7, ChordQuality.SUS9, "V"),
            new VlPair("iii-vi", "iii7 para vi9", "Suave", "Descida conectiva muito usada em baladas e Neo-Soul.", 4, ChordQuality.M7, "iii", 9, ChordQuality.M9, "vi"),
            new VlPair("ivm-i", "ivm9 para I6(9)", "Modal", "Resolução plagal menor cheia de notas âncora em comum.", 5, ChordQuality.M9, "iv", 0, ChordQuality.SIX_NINE, "I"),
            new VlPair("bii-i", "bII7(#11) para I7M(9)", "Trítono", "O baixo desce meio tom enquanto as guias deslizam por semitom.", 1, ChordQuality.DOM7_SHARP11, "bII7", 0, ChordQuality.MAJ9, "I")
    );

    private static final List<ArpeggioPattern> ARPEGGIO_PATTERNS = List.of(
            new ArpeggioPattern(
                    "worship-flow", "Worship Flow", "Worship", 70,
                    "Ondulação ampla em colcheias sustentadas com pedal limpo.",
                    List.of(
                            new ArpStep(0, Hand.LH, 5, 0.0, 2),
                            new ArpStep(1, Hand.LH, 1, 0.5, 2),
                            new ArpStep(2, Hand.RH, 1, 1.0, 1),
                            new ArpStep(3, Hand.RH, 2, 1.5, 1),
                            new ArpStep(4, Hand.RH, 5, 2.0, 2),
                            new ArpStep(3, Hand.RH, 2, 2.5, 1),
                            new ArpStep(2, Hand.RH, 1, 3.0, 1),
                            new ArpStep(1, Hand.LH, 1, 3.5, 1)
                    )
            ),
            new ArpeggioPattern(
                    "neosoul-roll", "Neo-Soul Roll", "Neo-Soul", 76,
                    "Rolo curto da esquerda para a direita destacando o cluster agudo.",
                    List.of(
                            new ArpStep(0, Hand.LH, 5, 0.0, 2),
                            new ArpStep(1, Hand.LH, 2, 0.25, 2),
                            new ArpStep(2, Hand.RH, 1, 0.5, 2),
                            new ArpStep(3, Hand.RH, 2, 0.75, 2),
                            new ArpStep(4, Hand.RH, 5, 1.0, 3),
                            new ArpStep(3, Hand.RH, 2, 2.5, 1),
                            new ArpStep(4, Hand.RH, 5, 3.0, 2),
                            new ArpStep(2, Hand.RH, 1, 3.5, 1)
                    )
            ),
            new ArpeggioPattern(
                    "ballad-wave", "Ballad Wave", "Balada", 66,
                    "Arpejo de acompanhamento clássico subindo e descendo com respiro.",
                    List.of(
                            new ArpStep(0, Hand.LH, 5, 0.0, 4),
                            new ArpStep(2, Hand.RH, 1, 0.5, 1),
                            new ArpStep(1, Hand.LH, 1, 1.0, 2),
                            new ArpStep(3, Hand.RH, 2, 1.5, 1),
                            new ArpStep(4, Hand.RH, 5, 2.0, 2),
                            new ArpStep(3, Hand.RH, 2, 2.5, 1),
                            new ArpStep(2, Hand.RH, 1, 3.0, 1),
                            new ArpStep(3, Hand.RH, 2, 3.5, 1)
                    )
            ),
            new ArpeggioPattern(
                    "pop-bounce", "Pop Bounce", "Pop", 96,
                    "Pulso rítmico firme alternando baixo e bloco quebrado na direita.",
                    List.of(
                            new ArpStep(0, Hand.LH, 5, 0.0, 1),
                            new ArpStep(2, Hand.RH, 1, 0.5, 1),
                            new ArpStep(4, Hand.RH, 5, 1.0, 1),
                            new ArpStep(1, Hand.LH, 1, 1.5, 1),
                            new ArpStep(3, Hand.RH, 2, 2.0, 1),
                            new ArpStep(2, Hand.RH, 1, 2.5, 1),
                            new ArpStep(4, Hand.RH, 5, 3.0, 1),
                            new ArpStep(3, Hand.RH, 2, 3.5, 1)
                    )
            ),
            new ArpeggioPattern(
                    "lofi-broken", "Lo-Fi Broken", "Lo-Fi", 74,
                    "Notas quebradas com espaço entre os ataques para clima intimista.",
                    List.of(
                            new ArpStep(0, Hand.LH, 5, 0.0, 3),
                            new ArpStep(3, Hand.RH, 2, 0.75, 2),
                            new ArpStep(1, Hand.LH, 1, 1.5, 2),
                            new ArpStep(4, Hand.RH, 5, 2.0, 2),
                            new ArpStep(2, Hand.RH, 1, 2.75, 1),
                            new ArpStep(3, Hand.RH, 2, 3.5, 1)
                    )
            ),
            new ArpeggioPattern(
                    "passing-asc", "Escada de Passagem", "Gospel", 80,
                    "Subida limpa de cinco notas ideal para conectar o final do compasso.",
                    List.of(
                            new ArpStep(0, Hand.LH, 5, 0.0, 1),
                            new ArpStep(1, Hand.LH, 1, 0.5, 1),
                            new ArpStep(2, Hand.RH, 1, 1.0, 1),
                            new ArpStep(3, Hand.RH, 2, 1.5, 1),
                            new ArpStep(4, Hand.RH, 5, 2.0, 2),
                            new ArpStep(2, Hand.RH, 1, 3.0, 1),
                            new ArpStep(4, Hand.RH, 5, 3.5, 1)
                    )
            )
    );

    private static final List<ReharmTemplate> REHARM_TEMPLATES = List.of(
            new ReharmTemplate("2516", "ii–V–I–vi", "Cadência fundamental de jazz, MPB e Neo-Soul.", List.of(
                    new ReharmTemplateChord(2, ChordQuality.M7, "ii"),
                    new ReharmTemplateChord(7, ChordQuality.DOM7, "V"),
                    new ReharmTemplateChord(0, ChordQuality.MAJ7, "I"),
                    new ReharmTemplateChord(9, ChordQuality.M7, "vi")
            )),
            new ReharmTemplate("1564", "I–V–vi–IV", "A progressão mais versátil do pop e worship.", List.of(
                    new ReharmTemplateChord(0, ChordQuality.MAJ, "I"),
                    new ReharmTemplateChord(7, ChordQuality.MAJ, "V"),
                    new ReharmTemplateChord(9, ChordQuality.MIN, "vi"),
                    new ReharmTemplateChord(5, ChordQuality.MAJ, "IV")
            )),
            new ReharmTemplate("4536", "IV–V–iii–vi", "Clássica japonesa/pop cheia de movimento emotivo.", List.of(
                    new ReharmTemplateChord(5, ChordQuality.MAJ7, "IV"),
                    new ReharmTemplateChord(7, ChordQuality.DOM7, "V"),
                    new ReharmTemplateChord(4, ChordQuality.M7, "iii"),
                    new ReharmTemplateChord(9, ChordQuality.M7, "vi")
            )),
            new ReharmTemplate("1645", "I–vi–IV–V", "Base atemporal de baladas e gospel.", List.of(
                    new ReharmTemplateChord(0, ChordQuality.MAJ, "I"),
                    new ReharmTemplateChord(9, ChordQuality.MIN, "vi"),
                    new ReharmTemplateChord(5, ChordQuality.MAJ, "IV"),
                    new ReharmTemplateChord(7, ChordQuality.DOM7, "V")
            )),
            new ReharmTemplate("1451", "I–IV–V–I", "Cadência direta ideal para testar substituições radicais.", List.of(
                    new ReharmTemplateChord(0, ChordQuality.MAJ, "I"),
                    new ReharmTemplateChord(5, ChordQuality.MAJ, "IV"),
                    new ReharmTemplateChord(7, ChordQuality.DOM7, "V"),
                    new ReharmTemplateChord(0, ChordQuality.MAJ, "I")
            ))
    );

    private static final List<HarmonicSection> HARMONIC_SECTIONS = List.of(
            new HarmonicSection(
                    HarmonicFunction.TONIC,
                    "Tônica",
                    "Repouso, casa e ponto de resolução.",
                    List.of(
                            new GridSlot(0, ChordQuality.MAJ9, "I", "Casa luminosa", List.of(ChordQuality.MAJ, ChordQuality.MAJ7, ChordQuality.MAJ9, ChordQuality.SIX_NINE, ChordQuality.MAJ7_SHARP11, ChordQuality.MAJ7_OVER_3)),
                            new GridSlot(9, ChordQuality.M9, "vi", "Relativo menor", List.of(ChordQuality.MIN, ChordQuality.M7, ChordQuality.M9, ChordQuality.M11)),
                            new GridSlot(4, ChordQuality.M7, "iii", "Ponte suave", List.of(ChordQuality.MIN, ChordQuality.M7, ChordQuality.M9))
                    )
            ),
            new HarmonicSection(
                    HarmonicFunction.SUBDOMINANT,
                    "Subdominante",
                    "Movimento, abertura e afastamento da casa.",
                    List.of(
                            new GridSlot(5, ChordQuality.MAJ9, "IV", "Abertura principal", List.of(ChordQuality.MAJ, ChordQuality.ADD9, ChordQuality.MAJ7, ChordQuality.MAJ9, ChordQuality.MAJ7_SHARP11, ChordQuality.SUS2)),
                            new GridSlot(2, ChordQuality.M9, "ii", "Preparo clássico", List.of(ChordQuality.MIN, ChordQuality.M7, ChordQuality.M9, ChordQuality.M11)),
                            new GridSlot(5, ChordQuality.M9, "iv", "Empréstimo nostálgico", List.of(ChordQuality.MIN, ChordQuality.M7, ChordQuality.M9, ChordQuality.MIN_MAJ9))
                    )
            ),
            new HarmonicSection(
                    HarmonicFunction.DOMINANT,
                    "Dominante",
                    "Tensão controlada que empurra de volta para casa.",
                    List.of(
                            new GridSlot(7, ChordQuality.DOM13, "V", "Tensão principal", List.of(ChordQuality.DOM7, ChordQuality.DOM13, ChordQuality.SUS9, ChordQuality.ALT_7SHARP9B13, ChordQuality.DOM7_SHARP11)),
                            new GridSlot(7, ChordQuality.SUS9, "Vsus", "Dominante aberto", List.of(ChordQuality.SUS9, ChordQuality.SUS2, ChordQuality.DOM13)),
                            new GridSlot(1, ChordQuality.DOM7_SHARP11, "bII7", "Substituto trítono", List.of(ChordQuality.DOM7, ChordQuality.DOM7_SHARP11, ChordQuality.ALT_7SHARP9B13))
                    )
            )
    );

    private static final List<TrailTier> TRAIL_TIERS = List.of(
            new TrailTier(
                    "base", "Base", "Seis estruturas essenciais para tocar qualquer música com clareza.",
                    List.of(ChordQuality.MAJ, ChordQuality.MIN, ChordQuality.DOM7, ChordQuality.MAJ7, ChordQuality.M7, ChordQuality.SUS2)
            ),
            new TrailTier(
                    "bonitos", "Bonitos", "Cores modernas de 9ª, 11ª, 6(9) e inversão de baixo suave.",
                    List.of(ChordQuality.ADD9, ChordQuality.MAJ9, ChordQuality.M9, ChordQuality.M11, ChordQuality.SIX_NINE, ChordQuality.MAJ7_OVER_3)
            ),
            new TrailTier(
                    "avancados", "Avançados", "Extensões lídias, dominantes alterados e sonoridades cinematográficas.",
                    List.of(ChordQuality.MAJ7_SHARP11, ChordQuality.DOM13, ChordQuality.SUS9, ChordQuality.DOM7_SHARP11, ChordQuality.ALT_7SHARP9B13, ChordQuality.MIN_MAJ9)
            )
    );

    public static List<LessonModule> lessonModules() {
        return LESSON_MODULES;
    }

    public static List<Progression> progressions() {
        return PROGRESSIONS;
    }

    public static List<VlPair> vlPairs() {
        return VL_PAIRS;
    }

    public static List<ArpeggioPattern> arpeggioPatterns() {
        return ARPEGGIO_PATTERNS;
    }

    public static List<ReharmTemplate> reharmTemplates() {
        return REHARM_TEMPLATES;
    }

    public static List<HarmonicSection> harmonicSections() {
        return HARMONIC_SECTIONS;
    }

    public static List<TrailTier> trailTiers() {
        return TRAIL_TIERS;
    }

    public static HarmonicFunction detectHarmonicFunction(int offset, ChordQuality q) {
        int off = NoteName.wrapPc(offset);
        if (off == 7 || off == 11) {
            return HarmonicFunction.DOMINANT;
        }
        if (off == 1 && (q == ChordQuality.DOM7 || q == ChordQuality.DOM7_SHARP11 || q == ChordQuality.ALT_7SHARP9B13)) {
            return HarmonicFunction.DOMINANT;
        }
        if (off == 2 || off == 5) {
            return HarmonicFunction.SUBDOMINANT;
        }
        if (off == 0 || off == 4 || off == 9) {
            return HarmonicFunction.TONIC;
        }
        return HarmonicFunction.PASSING;
    }

    public static List<ReharmEngine.PassingChord> suggestPassingIdeasForBuilder(
            int fromOffset,
            ChordQuality fromQ,
            int toOffset,
            ChordQuality toQ,
            int keyPc
    ) {
        int fromRoot = NoteName.wrapPc(keyPc + fromOffset);
        int toRoot = NoteName.wrapPc(keyPc + toOffset);
        return ReharmEngine.passingChordsBetween(fromRoot, fromQ, toRoot, toQ);
    }

    public static ArpeggioPattern suggestArpPatternForBuilder(ChordQuality q) {
        Objects.requireNonNull(q, "quality");
        return switch (q) {
            case ADD9, SUS2, MAJ7_OVER_3 -> ARPEGGIO_PATTERNS.get(0); // worship-flow
            case MAJ9, M9, M11 -> ARPEGGIO_PATTERNS.get(1); // neosoul-roll
            case MAJ, MIN, SIX_NINE -> ARPEGGIO_PATTERNS.get(2); // ballad-wave
            case DOM7, SUS9, ALT_7SHARP9B13 -> ARPEGGIO_PATTERNS.get(5); // passing-asc
            case M7, MAJ7 -> ARPEGGIO_PATTERNS.get(4); // lofi-broken
            default -> ARPEGGIO_PATTERNS.get(3); // pop-bounce
        };
    }

    public static List<ChordQuality> filteredLushQualities(String style) {
        if (style == null || style.isBlank() || style.equalsIgnoreCase("Todos")) {
            return List.of(ChordQuality.values());
        }
        String needle = style.trim().toLowerCase(Locale.ROOT);
        List<ChordQuality> matched = new ArrayList<>();
        for (ChordQuality q : ChordQuality.values()) {
            for (String s : q.styles()) {
                if (s.toLowerCase(Locale.ROOT).contains(needle)) {
                    matched.add(q);
                    break;
                }
            }
        }
        return matched.isEmpty() ? List.of(ChordQuality.values()) : List.copyOf(matched);
    }

    public static EarChallenge generateEarChallenge(
            String mode,
            int keyPc,
            AccidentalMode acc,
            NotationStyle not,
            Random rng
    ) {
        AccidentalMode safeAcc = acc == null ? AccidentalMode.FLAT : acc;
        NotationStyle safeNot = not == null ? NotationStyle.BR : not;
        Random safeRng = rng == null ? new Random() : rng;
        String safeMode = (mode == null || mode.isBlank()) ? "basic" : mode.trim().toLowerCase(Locale.ROOT);

        List<ChordQuality> pool = switch (safeMode) {
            case "notes" -> List.of(ChordQuality.MAJ);
            case "lush" -> List.of(
                    ChordQuality.MAJ9, ChordQuality.M9, ChordQuality.M11,
                    ChordQuality.MAJ7_SHARP11, ChordQuality.DOM13, ChordQuality.SUS9,
                    ChordQuality.SIX_NINE, ChordQuality.ALT_7SHARP9B13,
                    ChordQuality.DOM7_SHARP11, ChordQuality.MIN_MAJ9
            );
            default -> List.of(
                    ChordQuality.MAJ, ChordQuality.MIN, ChordQuality.DOM7,
                    ChordQuality.MAJ7, ChordQuality.M7, ChordQuality.SUS2, ChordQuality.ADD9
            );
        };

        int rootPc;
        if ("notes".equals(safeMode)) {
            int[] diatonic = {0, 2, 4, 5, 7, 9, 11};
            rootPc = NoteName.wrapPc(keyPc + diatonic[safeRng.nextInt(diatonic.length)]);
            ChordQuality q = ChordQuality.MAJ;
            int midi = VoicingEngine.clampMidi(60 + rootPc);
            String noteName = NoteName.rootInKey(keyPc, rootPc, safeAcc);
            String fullName = NoteName.withOctave(noteName, midi);
            ChordTone tone = new ChordTone(midi, rootPc, 0, "1", ToneRole.ROOT, noteName, fullName, Hand.RH);
            VoicedChord single = new VoicedChord(
                    rootPc, q, VoicingStyle.FECHADO, noteName, "Nota única",
                    "Reconhecimento de altura absoluta/relativa no tom.",
                    List.of("Ouvido"), "Cante a nota antes de responder.",
                    "Compare com a tônica do tom atual.", "",
                    List.of(tone), new int[]{midi}, new int[]{rootPc}, List.of(noteName)
            );
            return new EarChallenge("notes", rootPc, null, single, List.of(), "Identifique a nota tocada.");
        }

        int[] roots = {0, 2, 4, 5, 7, 9, 11};
        rootPc = NoteName.wrapPc(keyPc + roots[safeRng.nextInt(roots.length)]);
        ChordQuality answer = pool.get(safeRng.nextInt(pool.size()));
        VoicedChord chord = VoicingEngine.applyVoicing(
                NoteName.rootInKey(keyPc, rootPc, safeAcc), answer, VoicingStyle.ABERTO, safeNot, "", null
        );

        List<ChordQuality> options = new ArrayList<>(4);
        options.add(answer);
        while (options.size() < Math.min(4, pool.size())) {
            ChordQuality candidate = pool.get(safeRng.nextInt(pool.size()));
            if (!options.contains(candidate)) {
                options.add(candidate);
            }
        }
        // Deterministic shuffle using the provided rng.
        for (int i = options.size() - 1; i > 0; i--) {
            int j = safeRng.nextInt(i + 1);
            ChordQuality tmp = options.get(i);
            options.set(i, options.get(j));
            options.set(j, tmp);
        }

        String prompt = "lush".equals(safeMode)
                ? "Identifique o acorde estendido ouvido."
                : "Identifique a qualidade do acorde.";
        return new EarChallenge(safeMode, rootPc, answer, chord, options, prompt);
    }
}
