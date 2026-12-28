package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.ChordParser;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.EarChallenge;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.VoicingStyle;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.PianoDockPanel.MarkState;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioComponents.RoundedButton;
import com.ericlopes.voicinglab.ui.StudioIcons;
import com.ericlopes.voicinglab.ui.StudioPopover;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.Timer;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Ouvido: one sound at a time. It is answered by choosing an option, writing the name or building it on
 * the keyboard; afterwards every option can be heard for comparison.
 */
@SuppressWarnings("serial")
public final class EarPanel extends JPanel implements ModeView {

    private static final int SESSION_GOAL = 8;
    private static final int NOTE_STEP_MS = 420;
    private static final int MAX_ANSWER_LENGTH = 32;
    private static final int OPTIONS = 4;

    enum Level {
        NOTES("notes", "Notas do tom"),
        BASIC("basic", "Acordes básicos"),
        RICH("lush", "Acordes bonitos");

        private final String id;
        private final String label;

        Level(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    enum AnswerMode {
        CHOOSE("Escolher"),
        WRITE("Escrever"),
        BUILD("Tocar");

        private final String label;

        AnswerMode(String label) {
            this.label = label;
        }
    }

    /** One possible answer. {@code quality} is {@code null} for a single note. */
    private record Option(int rootPc, ChordQuality quality) {
    }

    private final AppController controller;
    private final PianoDockPanel pianoDock;
    private final Random rng;

    private final JLabel title = StudyKit.label("", StudioTheme.FONT_DISPLAY.deriveFont(34f), StudioTheme.FG);
    private final StudyKit.Paragraph message = new StudyKit.Paragraph(StudioTheme.FONT_UI.deriveFont(16f), StudioTheme.MUTED, 1);
    private final JButton listenButton;
    private final RoundedButton slowButton;
    private final JLabel streakLabel = StudyKit.label("", StudioTheme.FONT_UI_SM, StudioTheme.MUTED);
    private final StudioComponents.ProgressMarks goalMarks = StudioComponents.progressDashes(0, SESSION_GOAL);

    private final CardLayout answerCards = new CardLayout();
    private final JPanel answerPanel = new JPanel(answerCards);
    private final OptionCard[] optionCards = new OptionCard[OPTIONS];
    private final JTextField answerField = new JTextField();
    private final JLabel builtLabel = StudyKit.label("", StudioTheme.FONT_CHORD_MD, StudioTheme.FG);
    private final JButton nextButton;
    private final JPanel openActions;
    private final Timer slowTimer;

    private Level level = Level.BASIC;
    private AnswerMode answerMode = AnswerMode.CHOOSE;
    private boolean collectNotes = true;

    private EarChallenge challenge;
    private List<Option> options = List.of();
    private int chosen = -1;
    /** Option whose notes are on the keyboard after the answer. */
    private int compared = -1;
    private boolean done;
    private boolean right;
    private String hint;
    private final TreeSet<Integer> built = new TreeSet<>();

    private int streak;
    private int correctCount;
    private int attemptCount;
    private int sessionSolved;
    private int slowIndex;

    public EarPanel(AppController controller, PianoDockPanel pianoDock) {
        this(controller, pianoDock, new Random());
    }

    EarPanel(AppController controller, PianoDockPanel pianoDock, Random rng) {
        super(new BorderLayout());
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");
        this.rng = Objects.requireNonNull(rng, "rng");
        setBackground(StudioTheme.BG);

        listenButton = StudyKit.sized(StudioComponents.primaryButton("Ouvir acorde", null), 48, 26);
        listenButton.setToolTipText("Ouvir de novo (Espaço)");
        listenButton.addActionListener(e -> playQuestion());
        slowButton = StudyKit.sized(StudyKit.outlineButton("Nota por nota", null), 48, 18);
        slowButton.addActionListener(e -> playSlowly());
        RoundedButton tonicButton = StudyKit.sized(StudyKit.outlineButton("Só a tônica", null), 48, 18);
        tonicButton.addActionListener(e -> playTonic());

        RoundedButton optionsButton = StudyKit.iconButton(
                StudioIcons.vary(StudioTheme.FG), "Nível e forma de responder", StudioTheme.CONTROL_HEIGHT);
        optionsButton.addActionListener(e ->
                StudioPopover.toggle(optionsButton, optionsPanel(), StudioPopover.Align.LEFT, null));
        goalMarks.setToolTipText("Meta de " + SESSION_GOAL + " acertos");

        StudyKit.Column left = new StudyKit.Column()
                .row(title, 0)
                .row(message, 10)
                .row(new StudyKit.Line(8).left(listenButton, slowButton, tonicButton), 18)
                .row(new StudyKit.Line(8).left(StudioComponents.keyButton(controller), optionsButton), 14)
                .row(new StudyKit.Line(12).left(goalMarks, streakLabel), 18);

        JPanel grid = new JPanel(new GridLayout(0, 2, 10, 10));
        grid.setBackground(StudioTheme.BG);
        for (int i = 0; i < OPTIONS; i++) {
            final int index = i;
            optionCards[i] = new OptionCard();
            optionCards[i].addActionListener(e -> choose(index));
            grid.add(optionCards[i]);
        }

        answerPanel.setBackground(StudioTheme.BG);
        answerPanel.add(grid, AnswerMode.CHOOSE.name());
        answerPanel.add(writeCard(), AnswerMode.WRITE.name());
        answerPanel.add(buildCard(), AnswerMode.BUILD.name());

        nextButton = StudyKit.sized(StudioComponents.primaryButton("Próxima pergunta", null), 44, 24);
        nextButton.setToolTipText("Próxima pergunta (seta para a direita)");
        nextButton.addActionListener(e -> next());
        RoundedButton revealButton = StudyKit.sized(StudyKit.outlineButton("Ver a resposta", null), 44, 18);
        revealButton.addActionListener(e -> reveal());
        RoundedButton skipButton = StudyKit.sized(StudyKit.outlineButton("Pular", null), 44, 18);
        skipButton.setToolTipText("Outra pergunta, sem contar como erro");
        skipButton.addActionListener(e -> next());
        openActions = new StudyKit.Line(8).left(revealButton, skipButton);
        // Both groups share the same place, so nothing moves when the answer comes.
        JPanel actions = new JPanel(null) {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(200, 44);
            }

            @Override
            public void doLayout() {
                openActions.setBounds(0, 0, getWidth(), getHeight());
                nextButton.setBounds(0, 0, getWidth(), getHeight());
            }
        };
        actions.setBackground(StudioTheme.BG);
        actions.add(nextButton);
        actions.add(openActions);

        StudyKit.Column answers = new StudyKit.Column()
                .row(answerPanel, 0)
                .row(actions, 10);

        StudyKit.Column body = new StudyKit.Column().row(new StudyKit.Halves(left, answers, 0.5, 40), 0);
        body.setBorder(BorderFactory.createEmptyBorder(22, StudyKit.SIDE, 12, StudyKit.SIDE));
        add(body, BorderLayout.CENTER);

        slowTimer = new Timer(NOTE_STEP_MS, e -> playNextSlowNote());
        newQuestion();
    }

    private JComponent writeCard() {
        answerField.setFont(StudioTheme.FONT_CHORD_MD);
        answerField.setPreferredSize(new Dimension(200, 48));
        answerField.getAccessibleContext().setAccessibleName("Sua resposta");
        answerField.putClientProperty("JTextField.placeholderText", "Por exemplo: Dm7");
        ((AbstractDocument) answerField.getDocument()).setDocumentFilter(new LengthFilter(MAX_ANSWER_LENGTH));
        answerField.addActionListener(e -> checkWritten());
        JButton check = StudyKit.sized(StudioComponents.primaryButton("Verificar", null), 44, 24);
        check.addActionListener(e -> checkWritten());
        return new StudyKit.Column()
                .row(answerField, 0)
                .row(new StudyKit.Line(8).left(check), 10);
    }

    private JComponent buildCard() {
        JButton check = StudyKit.sized(StudioComponents.primaryButton("Verificar", null), 44, 24);
        check.addActionListener(e -> checkBuilt());
        RoundedButton clear = StudyKit.sized(StudyKit.outlineButton("Soltar as notas", null), 44, 18);
        clear.addActionListener(e -> {
            built.clear();
            hint = null;
            refresh();
        });
        builtLabel.setPreferredSize(new Dimension(200, 48));
        return new StudyKit.Column()
                .row(builtLabel, 0)
                .row(new StudyKit.Line(8).left(check, clear), 10);
    }

    // --- Mode contract ---

    @Override
    public JComponent getHeaderSubComponent() {
        return null;
    }

    @Override
    public boolean hasOwnKeyButton() {
        return true;
    }

    @Override
    public void onModeShown() {
        refresh();
    }

    @Override
    public void onModeHidden() {
        slowTimer.stop();
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (repeat) {
            return false;
        }
        if (keyCode == KeyEvent.VK_SPACE) {
            playQuestion();
            return true;
        }
        if (keyCode == KeyEvent.VK_RIGHT && done) {
            next();
            return true;
        }
        if (keyCode == KeyEvent.VK_ENTER && answerMode == AnswerMode.BUILD && !done) {
            checkBuilt();
            return true;
        }
        return false;
    }

    @Override
    public void onMidiNoteOn(int midi, int velocity) {
        if (done || answerMode != AnswerMode.BUILD) {
            return;
        }
        if (!collectNotes || !built.remove(midi)) {
            built.add(midi);
        }
        hint = null;
        refresh();
    }

    @Override
    public void onMidiNoteOff(int midi) {
        if (!done && answerMode == AnswerMode.BUILD && !collectNotes && built.remove(midi)) {
            refresh();
        }
    }

    // --- Question ---

    void configure(Level level, AnswerMode answerMode) {
        boolean newLevel = this.level != level;
        this.level = level;
        this.answerMode = answerMode;
        built.clear();
        hint = null;
        if (newLevel || done) {
            newQuestion();
        }
        refresh();
    }

    private void newQuestion() {
        slowTimer.stop();
        challenge = CurriculumCatalog.generateEarChallenge(level.id, controller.getKeyPc(),
                controller.getAccidentalMode(), controller.getNotationStyle(), rng);
        List<Option> list = new ArrayList<>();
        if (challenge.quality() == null) {
            List<Integer> degrees = new ArrayList<>(List.of(0, 2, 4, 5, 7, 9, 11));
            Collections.shuffle(degrees, rng);
            int answer = NoteName.wrapPc(challenge.rootPc() - controller.getKeyPc());
            degrees.remove(Integer.valueOf(answer));
            degrees = new ArrayList<>(degrees.subList(0, OPTIONS - 1));
            degrees.add(answer);
            Collections.sort(degrees);
            for (int degree : degrees) {
                list.add(new Option(NoteName.wrapPc(controller.getKeyPc() + degree), null));
            }
        } else {
            for (ChordQuality quality : challenge.options()) {
                list.add(new Option(challenge.rootPc(), quality));
            }
        }
        options = list;
        done = false;
        right = false;
        chosen = -1;
        compared = -1;
        hint = null;
        built.clear();
        answerField.setText("");
    }

    private void next() {
        newQuestion();
        refresh();
        playQuestion();
    }

    /** Before the answer an option is a guess; afterwards it is something to compare with. */
    private void choose(int index) {
        if (done) {
            compared = index;
            refresh();
            play(options.get(index));
            return;
        }
        chosen = index;
        attemptCount++;
        finish(index == answerIndex());
        play(options.get(index));
    }

    private void checkWritten() {
        if (done) {
            return;
        }
        String text = answerField.getText();
        if (text.isBlank()) {
            hint = "Escreva a cifra ou a nota antes de verificar.";
            refresh();
            return;
        }
        attempt(ChordParser.matchesTypedAnswer(text, challenge.rootPc(), challenge.quality()),
                "Ainda não. Ouça de novo e tente outra resposta.");
    }

    private void checkBuilt() {
        if (done) {
            return;
        }
        if (built.isEmpty()) {
            hint = "Toque as notas que você ouviu antes de verificar.";
            refresh();
            return;
        }
        Set<Integer> played = new TreeSet<>();
        built.forEach(m -> played.add(NoteName.wrapPc(m)));
        attempt(played.equals(answerPitchClasses()), "Ainda não. Ouça de novo e ajuste as notas.");
    }

    private void attempt(boolean ok, String retry) {
        attemptCount++;
        if (ok) {
            chosen = answerIndex();
            finish(true);
        } else {
            streak = 0;
            hint = retry;
            refresh();
        }
    }

    private void reveal() {
        finish(false);
        playQuestion();
    }

    private void finish(boolean ok) {
        slowTimer.stop();
        done = true;
        right = ok;
        hint = null;
        compared = chosen >= 0 ? chosen : answerIndex();
        if (ok) {
            streak++;
            correctCount++;
            sessionSolved++;
        } else {
            streak = 0;
        }
        refresh();
    }

    private int answerIndex() {
        for (int i = 0; i < options.size(); i++) {
            Option o = options.get(i);
            if (o.rootPc() == challenge.rootPc() && o.quality() == challenge.quality()) {
                return i;
            }
        }
        return 0;
    }

    private Set<Integer> answerPitchClasses() {
        Set<Integer> out = new TreeSet<>();
        if (challenge.quality() == null) {
            out.add(NoteName.wrapPc(challenge.rootPc()));
        } else {
            for (int offset : challenge.quality().uniquePitchClassOffsets()) {
                out.add(NoteName.wrapPc(challenge.rootPc() + offset));
            }
        }
        return out;
    }

    // --- Sound ---

    private void playQuestion() {
        play(options.get(answerIndex()));
    }

    private void play(Option option) {
        slowTimer.stop();
        if (option.quality() == null) {
            controller.playNote(noteMidi(option.rootPc()), 1.4);
        } else {
            controller.playChord(chordOf(option));
        }
    }

    private void playSlowly() {
        slowTimer.stop();
        slowIndex = 0;
        playNextSlowNote();
        slowTimer.start();
    }

    private void playNextSlowNote() {
        int[] midis = questionMidis();
        if (slowIndex < midis.length) {
            controller.playNote(midis[slowIndex++], 1.4);
        }
        if (slowIndex >= midis.length) {
            slowTimer.stop();
        }
    }

    private int[] questionMidis() {
        Option answer = options.get(answerIndex());
        return answer.quality() == null ? new int[]{noteMidi(answer.rootPc())} : chordOf(answer).midiNotes();
    }

    private void playTonic() {
        slowTimer.stop();
        controller.playNote(noteMidi(controller.getKeyPc()), 1.2);
    }

    private static int noteMidi(int pc) {
        return 60 + NoteName.wrapPc(pc);
    }

    /** Built on demand, so names follow the current notation. */
    private VoicedChord chordOf(Option option) {
        return VoicingEngine.applyVoicing(nameOf(option.rootPc()), option.quality(), VoicingStyle.ABERTO,
                controller.getNotationStyle(), "", null);
    }

    private String nameOf(int pc) {
        return NoteName.rootInKey(controller.getKeyPc(), pc, controller.getAccidentalMode());
    }

    private String symbolOf(Option option) {
        return option.quality() == null ? nameOf(option.rootPc()) : chordOf(option).symbol();
    }

    // --- Rendering ---

    @Override
    public void refresh() {
        boolean note = challenge.quality() == null;
        String answer = symbolOf(options.get(answerIndex()));
        title.setText(!done ? (note ? "Que nota é esta?" : "Que acorde é este?")
                : right ? "Isso, " + answer : "Era " + answer);
        message.setText(hint != null ? hint
                : !done ? "Ouça quantas vezes quiser antes de responder."
                : right && !note ? chordOf(options.get(answerIndex())).vibe()
                : "Toque nas opções para ouvir a diferença.");
        listenButton.setText(note ? "Ouvir nota" : "Ouvir acorde");
        slowButton.setEnabled(!note);
        goalMarks.setProgress(Math.min(sessionSolved, SESSION_GOAL), SESSION_GOAL);
        streakLabel.setText(attemptCount == 0 ? "" : correctCount + " de " + attemptCount + " certas"
                + (streak > 1 ? ", " + streak + " seguidas" : ""));

        for (int i = 0; i < OPTIONS; i++) {
            Option option = options.get(i);
            String caption = !done ? ""
                    : i == answerIndex() ? "Resposta certa"
                    : i == chosen ? "Sua resposta"
                    : note ? "" : chordOf(option).vibe();
            optionCards[i].show(symbolOf(option), caption, done && i == answerIndex(), done && i == compared);
        }
        answerCards.show(answerPanel, (done ? AnswerMode.CHOOSE : answerMode).name());
        builtLabel.setText(built.isEmpty() ? "Toque as notas no teclado" : namesOf(built));
        builtLabel.setForeground(built.isEmpty() ? StudioTheme.MUTED : StudioTheme.FG);
        nextButton.setVisible(done);
        openActions.setVisible(!done);
        showNotes();
        revalidate();
        repaint();
    }

    private String namesOf(Set<Integer> midis) {
        List<String> names = new ArrayList<>();
        midis.forEach(m -> names.add(nameOf(m)));
        return String.join("  ", names);
    }

    private void showNotes() {
        if (done) {
            Option option = options.get(compared);
            if (option.quality() == null) {
                pianoDock.showMarks(List.of(new Mark(noteMidi(option.rootPc()), null, nameOf(option.rootPc()),
                        MarkState.RIGHT)), Set.of());
            } else {
                VoicedChord chord = chordOf(option);
                pianoDock.setActiveChord(chord, chord.symbol());
            }
        } else {
            List<Mark> marks = new ArrayList<>();
            for (int midi : built) {
                marks.add(new Mark(midi, null, nameOf(midi),
                        midi < PianoDockPanel.HAND_SPLIT ? MarkState.LEFT : MarkState.RIGHT));
            }
            pianoDock.showMarks(marks, Set.of());
        }
    }

    private JComponent optionsPanel() {
        StudyKit.Column panel = new StudyKit.Column() {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(440, heightFor(440));
            }
        };
        panel.setBackground(StudioTheme.CARD);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));
        StudyKit.Chips[] chips = new StudyKit.Chips[2];
        chips[0] = new StudyKit.Chips(List.of(Level.NOTES.label, Level.BASIC.label, Level.RICH.label),
                level.ordinal(), true, i -> {
            chips[0].setChosen(i);
            configure(Level.values()[i], answerMode);
        });
        chips[1] = new StudyKit.Chips(List.of(AnswerMode.CHOOSE.label, AnswerMode.WRITE.label, AnswerMode.BUILD.label),
                answerMode.ordinal(), true, i -> {
            chips[1].setChosen(i);
            configure(level, AnswerMode.values()[i]);
        });
        chips[0].setBackground(StudioTheme.CARD);
        chips[1].setBackground(StudioTheme.CARD);
        JCheckBox collect = new JCheckBox("Ao tocar, somar as notas uma a uma", collectNotes);
        collect.setFont(StudioTheme.FONT_UI);
        collect.setBackground(StudioTheme.CARD);
        collect.setForeground(StudioTheme.FG);
        collect.setToolTipText("Desligado, só contam as teclas que você está segurando");
        collect.setPreferredSize(new Dimension(300, StudioTheme.CONTROL_HEIGHT));
        collect.addActionListener(e -> {
            collectNotes = collect.isSelected();
            built.clear();
            refresh();
        });
        return panel
                .row(StudyKit.label("Nível", StudioTheme.FONT_UI_SM, StudioTheme.MUTED), 0)
                .row(chips[0], 4)
                .row(StudyKit.label("Como responder", StudioTheme.FONT_UI_SM, StudioTheme.MUTED), 14)
                .row(chips[1], 4)
                .row(collect, 8);
    }

    // --- Pieces ---

    /** Large answer with a caption that only appears after the answer; its size never changes. */
    private static final class OptionCard extends RoundedButton {
        private String symbol = "";
        private String caption = "";
        private boolean correct;
        private boolean active;

        private OptionCard() {
            setBackground(StudioTheme.CARD);
            setOutlineColor(null);
            setArc(StudioTheme.CARD_ARC);
            setPreferredSize(new Dimension(180, 88));
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        }

        private void show(String symbol, String caption, boolean correct, boolean active) {
            this.symbol = symbol;
            this.caption = caption;
            this.correct = correct;
            this.active = active;
            getAccessibleContext().setAccessibleName(caption.isEmpty() ? symbol : symbol + ", " + caption);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int arc = StudioTheme.CARD_ARC;
                g2.setColor(correct ? StudioTheme.FG : active ? StudioTheme.MUTED
                        : getModel().isRollover() ? StudioTheme.BORDER_STRONG : StudioTheme.BORDER);
                g2.setStroke(StudioTheme.STROKE_2);
                g2.draw(new RoundRectangle2D.Float(1, 1, getWidth() - 2f, getHeight() - 2f, arc, arc));
                StudyKit.RichText name = new StudyKit.RichText()
                        .add(symbol, StudioTheme.FONT_DISPLAY.deriveFont(25f), StudioTheme.FG);
                int h = name.getIconHeight();
                int y = caption.isEmpty() ? (getHeight() - h) / 2 : getHeight() / 2 - h + 1;
                name.paintIcon(this, g2, 18, y);
                if (!caption.isEmpty()) {
                    g2.setFont(StudioTheme.FONT_UI_SM);
                    g2.setColor(StudioTheme.MUTED);
                    g2.drawString(StudyKit.fitClauses(caption, g2.getFontMetrics(), getWidth() - 32), 18, getHeight() / 2 + 22);
                }
                StudioComponents.paintFocusRing(g2, this, arc);
            } finally {
                g2.dispose();
            }
        }
    }

    private static final class LengthFilter extends DocumentFilter {
        private final int maxLength;

        private LengthFilter(int maxLength) {
            this.maxLength = maxLength;
        }

        @Override
        public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr) throws BadLocationException {
            replace(fb, offset, 0, text, attr);
        }

        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                throws BadLocationException {
            int room = Math.max(0, maxLength - (fb.getDocument().getLength() - length));
            String safe = text == null ? "" : text;
            super.replace(fb, offset, length, safe.length() > room ? safe.substring(0, room) : safe, attrs);
        }
    }
}
