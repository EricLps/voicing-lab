package com.ericlopes.voicinglab.theory;

import java.util.List;

/**
 * Top-level study and studio modes with inline Portuguese guidance text.
 */
public enum ModeId {
    LESSONS(
            "Aulas",
            1,
            "Construa fluência em voicings abertos com 2 notas na mão esquerda e 3 na direita.",
            List.of(
                    "Escolha um módulo e toque cada acorde mantendo o pulso estável.",
                    "Compare o papel das guias (3ª e 7ª) com as extensões de cor (9ª, 11ª, 13ª).",
                    "Transponha o mesmo módulo pelo ciclo de quintas antes de avançar."
            ),
            "Se o som embolar no grave, confira se a terça não ficou abaixo de C3."
    ),
    GRID(
            "Grade",
            1,
            "Combine acordes por função harmônica (Tônica, Subdominante e Dominante) para montar sequências.",
            List.of(
                    "Clique em um grau para ouvir e ver o voicing aberto no teclado.",
                    "Troque a variação de cor sem perder a função do compasso.",
                    "Alterne entre estilos de abertura para sentir o peso das notas."
            ),
            "Comece resolvendo em Tônica, crie tensão no Dominante e volte sem saltos bruscos."
    ),
    METRONOME(
            "Metrônomo",
            1,
            "Trave o groove e pratique trocas de acordes no tempo exato.",
            List.of(
                    "Defina um andamento confortável e ligue o acento do primeiro tempo.",
                    "Mude o acorde apenas na cabeça do compasso seguinte.",
                    "Suba o BPM em blocos de 5 somente quando três voltas saírem limpas."
            ),
            "Andamento lento com som equilibrado ensina a mão mais rápido que velocidade."
    ),
    INPUT(
            "Detector",
            1,
            "Descubra qual acorde você está tocando e veja três continuações naturais.",
            List.of(
                    "Acione notas no teclado ou via MIDI para identificar o acorde em tempo real.",
                    "Confira a fórmula intervalar e a sensação harmônica sugerida.",
                    "Teste as três continuações recomendadas para ouvir o caminho harmônico."
            ),
            "Tocar a mesma tríade com baixo diferente transforma o acorde em inversão expressiva."
    ),
    EAR(
            "Ouvido",
            1,
            "Treine reconhecimento auditivo de notas isoladas, tríades e acordes estendidos.",
            List.of(
                    "Escolha o nível entre Notas, Básicos ou Ricos.",
                    "Ouça o desafio com calma e cante a fundamental antes de responder.",
                    "Confirme pela cifra digitada ou pelas opções de múltipla escolha."
            ),
            "Associe cada qualidade a uma sensação física: brilho, aconchego, suspensão ou tensão."
    ),
    ARPEGGIO(
            "Arpejos",
            2,
            "Transforme voicings parados em texturas contínuas com dedilhado confortável.",
            List.of(
                    "Selecione um padrão adequado ao estilo desejado.",
                    "Observe a alternância entre mão esquerda e direita em cada subdivisão.",
                    "Pratique com pedal de sustain leve para não misturar acordes diferentes."
            ),
            "Mantenha o pulso constante e dê destaque suave apenas à nota mais aguda."
    ),
    VOICE_LEADING(
            "Condução",
            2,
            "Ligue acordes vizinhos mantendo notas em comum e movendo os dedos o mínimo possível.",
            List.of(
                    "Compare as notas âncora que permanecem na mesma tecla entre A e B.",
                    "Observe as linhas de conexão da mão direita e da mão esquerda.",
                    "Pratique alternando A e B devagar até enxergar o movimento antes de tocar."
            ),
            "Quanto menor o deslocamento das vozes, mais elegante e profissional o piano soa."
    ),
    REHARM(
            "Rearmonizar",
            2,
            "Enriqueça progressões simples com substituições, cores modais e acordes de passagem.",
            List.of(
                    "Carregue um modelo ou digite uma cifra para gerar a base.",
                    "Compare Original, Neo-Soul, Worship e Jazz preservando os acordes de passagem inseridos.",
                    "Experimente substituições pontuais e fills conectores entre compassos."
            ),
            "Troque um acorde por vez: menos mudanças bem escolhidas soam mais musicais."
    ),
    JAM(
            "Jam",
            2,
            "Toque progressões completas em loop para improvisar melodias e acompanhamentos.",
            List.of(
                    "Escolha uma progressão de estilo e ajuste o andamento.",
                    "Ouça os acordes base e cante pequenas frases sobre as notas guias.",
                    "Mude o tom para dominar o mesmo vocabulário em qualquer região."
            ),
            "Deixe espaço de silêncio entre frases; pausa também faz parte da harmonia."
    ),
    WORKOUT(
            "Treino",
            2,
            "Consolide os 18 acordes da trilha em três níveis pelo ciclo de quintas.",
            List.of(
                    "Comece pela trilha Base, siga para Bonitos e avance até Avançados.",
                    "Tente montar cada voicing de memória antes de conferir o teclado.",
                    "Marque apenas os acordes que você já toca nos tons vizinhos sem hesitar."
            ),
            "Cinco minutos diários nos tons mais difíceis valem mais que uma sessão longa rara."
    );

    private final String label;
    private final int group;
    private final String guideGoal;
    private final List<String> guideSteps;
    private final String guideTip;

    ModeId(String label, int group, String guideGoal, List<String> guideSteps, String guideTip) {
        this.label = label;
        this.group = group;
        this.guideGoal = guideGoal;
        this.guideSteps = List.copyOf(guideSteps);
        this.guideTip = guideTip;
    }

    public String label() {
        return label;
    }

    public int group() {
        return group;
    }

    public String guideGoal() {
        return guideGoal;
    }

    public List<String> guideSteps() {
        return guideSteps;
    }

    public String guideTip() {
        return guideTip;
    }
}
