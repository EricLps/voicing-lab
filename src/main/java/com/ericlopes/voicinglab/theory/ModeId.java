package com.ericlopes.voicinglab.theory;

import java.util.List;

/**
 * Screens of the app with their {@link Area} and inline Portuguese guidance (goal, three steps, tip).
 * Declaration order is the order of the sibling screens inside each area.
 */
public enum ModeId {
    HOME(
            "Hoje",
            Area.HOJE,
            "Comece por aqui e pratique um pouco todo dia.",
            List.of(
                    "Veja o que o app separou para a sessão de hoje.",
                    "Clique em um item para ir direto ao exercício.",
                    "Volte de onde parou quando tiver mais tempo."
            ),
            "Quinze minutos por dia rendem mais do que duas horas no fim de semana."
    ),
    THEORY(
            "Lições",
            Area.TEORIA,
            "Aprenda do zero, uma ideia por vez.",
            List.of(
                    "Leia, toque nos exemplos e veja as notas no piano.",
                    "Em \"Sua vez\", acerte no teclado para continuar.",
                    "No fim há uma prova. Só contam acertos sem dica, e ela libera a próxima lição."
            ),
            "Troque o tom de uma lição que você já entendeu: a ideia é a mesma, as teclas mudam."
    ),
    EXERCISES(
            "Exercícios",
            Area.TEORIA,
            "O app pede, você toca.",
            List.of(
                    "As perguntas não acabam e são sorteadas. A tônica também, mas você pode fixar uma.",
                    "Responda pelo MIDI, pelas letras do PC ou clicando nas teclas.",
                    "Vale em qualquer oitava, a não ser que a pergunta fale do baixo."
            ),
            "Errou? Diga o nome das notas em voz alta antes de tentar de novo."
    ),
    LESSONS(
            "Aulas",
            Area.VOICINGS,
            "Aprenda voicings com as duas mãos.",
            List.of(
                    "Ouça e compare com a tríade simples.",
                    "Troque a abertura para sentir o peso das notas.",
                    "Esconda as notas e toque de memória."
            ),
            "Se o som embolar no grave, confira se a terça não ficou abaixo de C3."
    ),
    WORKOUT(
            "Trilhas",
            Area.VOICINGS,
            "Domine os 18 acordes nos 12 tons.",
            List.of(
                    "Escolha a trilha de uma nota ou deixe no aleatório.",
                    "Monte o acorde pedido pelo MIDI, pelas letras do PC ou clicando nas teclas.",
                    "Se travar, peça a dica. Depois monte de novo sem ela."
            ),
            "Comece pelos acordes da Base e só avance quando eles saírem sem pensar."
    ),
    EAR(
            "Ouvido",
            Area.PRATICAR,
            "Reconheça notas e acordes pelo som.",
            List.of(
                    "Ouça e cante a tônica antes de responder.",
                    "Use nota por nota se precisar.",
                    "Escolha a resposta e depois ouça as outras para comparar."
            ),
            "Associe cada tipo de acorde a uma sensação: brilho, aconchego, suspensão ou tensão."
    ),
    VOICE_LEADING(
            "Condução",
            Area.PRATICAR,
            "Ligue acordes movendo pouco os dedos.",
            List.of(
                    "Ache as notas que ficam na mesma tecla nos dois acordes.",
                    "Siga as linhas para ver para onde vai cada voz.",
                    "Alterne os dois acordes devagar. O contorno nas teclas mostra o outro."
            ),
            "Quanto menos as vozes andam, mais natural a troca soa."
    ),
    ARPEGGIO(
            "Arpejos",
            Area.PRATICAR,
            "Transforme acordes em movimento.",
            List.of(
                    "Escolha o acorde e um padrão.",
                    "Leia o desenho de baixo para cima. O número é o dedo.",
                    "Varie o padrão, peça uma ideia ou treine nota por nota."
            ),
            "Mantenha o pulso constante e dê destaque só à nota mais aguda."
    ),
    METRONOME(
            "Ritmo",
            Area.PRATICAR,
            "Troque de acorde no tempo certo.",
            List.of(
                    "Escolha uma progressão e um andamento confortável.",
                    "O acorde grande é o de agora. O contorno nas teclas mostra o próximo.",
                    "Suba o andamento só quando sair limpo."
            ),
            "Lento e regular ensina a mão mais depressa do que rápido e torto."
    ),
    REHARM(
            "Rearmonizar",
            Area.COMPOR,
            "Monte e rearmonize uma progressão.",
            List.of(
                    "Escolha um modelo ou digite a sua cifra.",
                    "Troque o estilo e compare com o original.",
                    "O + entre dois acordes insere uma passagem."
            ),
            "Troque um acorde por vez: poucas mudanças bem escolhidas soam mais musicais."
    ),
    GRID(
            "Grade",
            Area.COMPOR,
            "Monte sequências por função harmônica.",
            List.of(
                    "Clique em um grau para ouvir o acorde e ver as notas no teclado.",
                    "Use o + para juntar acordes na sua progressão.",
                    "Sorteie variações de cor sem perder a função de cada grau."
            ),
            "Comece na tônica, crie tensão no dominante e volte sem saltos."
    ),
    JAM(
            "Jam",
            Area.COMPOR,
            "Toque uma progressão em loop durante cinco minutos.",
            List.of(
                    "Escolha a progressão e aperte Iniciar.",
                    "Na primeira fase, acerte as trocas com calma.",
                    "Na segunda, o andamento sobe sozinho a cada duas voltas."
            ),
            "Quando as trocas saírem sozinhas, deixe a mão direita improvisar entre os acordes."
    ),
    INPUT(
            "Tocar livre",
            Area.LIVRE,
            "Toque e descubra o acorde.",
            List.of(
                    "Toque duas notas ou mais.",
                    "Veja o nome do acorde, a fórmula e a sensação que ele passa.",
                    "Clique em uma das continuações sugeridas para ouvir."
            ),
            "Mude só o baixo e veja a mesma tríade ganhar outro nome."
    );

    private final String label;
    private final Area area;
    private final String guideGoal;
    private final List<String> guideSteps;
    private final String guideTip;

    ModeId(String label, Area area, String guideGoal, List<String> guideSteps, String guideTip) {
        this.label = label;
        this.area = area;
        this.guideGoal = guideGoal;
        this.guideSteps = List.copyOf(guideSteps);
        this.guideTip = guideTip;
    }

    public String label() {
        return label;
    }

    public Area area() {
        return area;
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
