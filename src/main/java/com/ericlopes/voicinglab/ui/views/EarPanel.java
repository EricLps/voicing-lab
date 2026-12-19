package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordParser;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.EarChallenge;
import com.ericlopes.voicinglab.theory.NotationStyle;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioIcons;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Mode 5: Ear training supporting single notes, basic chords, and lush chords
 * with two interaction modes: Sem Input (text / piano click assembly) and Com Input (MIDI / QWERTY).
 */
@SuppressWarnings("serial")
public final class EarPanel extends JPanel implements ModeView {

    private static final int SESSION_GOAL = 8;
    private static final int SLOW_ARP_STEP_MS = 380;
    private static final int MAX_ANSWER_LENGTH = 32;

    private static final String MODE_NOTES = "notes";
    private static final String MODE_BASIC = "basic";
    private static final String MODE_LUSH = "lush";

    private static final String CARD_NO_INPUT = "NO_INPUT";
    private static final String CARD_WITH_INPUT = "WITH_INPUT";

    private final AppController controller;
    private final PianoDockPanel pianoDock;
    private final Random rng = new Random();

    private final JPanel headerSub;
    private final JComboBox<ContentItem> contentCombo;
    private final JLabel statsBadge;

    private final StudioComponents.SegmentedGroup inputModeToggle;
    private final JLabel goalLabel;
    private final JProgressBar goalBar;

    private final JButton playMysteryBtn;
    private final JButton slowArpBtn;
    private final JButton tonicBtn;
    private final JLabel mysterySymbolLabel;
    private final JLabel promptLabel;
    private final JLabel feedbackLabel;

    private final JPanel inputCardsPanel;
    private final CardLayout inputCardLayout;

    // Sem Input controls
    private final JTextField answerField;
    private final JPanel assemblyChipsPanel;

    // Com Input controls
    private final JPanel liveChipsPanel;
    private final JButton sustainBtn;

    // Bottom buttons
    private final JPanel unsolvedActions;
    private final JPanel solvedActions;

    private final TreeSet<Integer> assembledMidis = new TreeSet<>();
    private final TreeSet<Integer> liveMidis = new TreeSet<>();
    private final Timer slowArpTimer;
    private int slowArpIndex;

    private String contentMode = MODE_BASIC;
    private boolean withInputMode;
    private boolean sustainOn = true;
    private boolean solved;
    private boolean revealed;
    private boolean lastCheckWrong;
    private boolean updatingUi;

    private int streak;
    private int correctCount;
    private int attemptCount;
    private int sessionSolved;

    private EarChallenge challenge;

    private record ContentItem(String id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    public EarPanel(AppController controller, PianoDockPanel pianoDock) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");

        slowArpTimer = new Timer(SLOW_ARP_STEP_MS, e -> tickSlowArp());
        slowArpTimer.setRepeats(true);

        setLayout(new BorderLayout(0, 12));
        setBackground(StudioTheme.CONTENT);
        setBorder(BorderFactory.createEmptyBorder(14, 20, 16, 20));

        // --- Header sub-component ---
        headerSub = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        headerSub.setBackground(StudioTheme.SIDEBAR);

        contentCombo = new JComboBox<>(new ContentItem[]{
                new ContentItem(MODE_NOTES, "Notas Básicas"),
                new ContentItem(MODE_BASIC, "Acordes Básicos"),
                new ContentItem(MODE_LUSH, "Acordes Bonitos")
        });
        contentCombo.setSelectedIndex(1);
        contentCombo.setFont(StudioTheme.FONT_UI_SM);
        contentCombo.setBackground(StudioTheme.CARD);
        contentCombo.setForeground(StudioTheme.FG);
        contentCombo.setFocusable(false);
        contentCombo.setRenderer(new MatteRenderer());
        contentCombo.addActionListener(e -> {
            if (!updatingUi && contentCombo.getSelectedItem() instanceof ContentItem item) {
                contentMode = item.id();
                generateNextChallenge(false);
            }
        });
        headerSub.add(contentCombo);

        statsBadge = new JLabel("SEQ 0 · 0/0");
        statsBadge.setFont(StudioTheme.FONT_MONO_BOLD);
        statsBadge.setForeground(StudioTheme.CHART3);
        statsBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                BorderFactory.createEmptyBorder(3, 8, 3, 8)
        ));
        headerSub.add(statsBadge);

        // --- Top Strip: Input mode segmented + session goal ---
        JPanel topStrip = new JPanel(new BorderLayout(12, 0));
        topStrip.setBackground(StudioTheme.CARD);
        topStrip.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)
        ));

        inputCardLayout = new CardLayout();
        inputCardsPanel = new JPanel(inputCardLayout);
        inputCardsPanel.setBackground(StudioTheme.CARD);
        inputCardsPanel.setAlignmentX(Component.CENTER_ALIGNMENT);

        inputModeToggle = StudioComponents.segmentedGroup(
                List.of("Sem Input (Tela / Digitar)", "Com Input (MIDI / QWERTY)"),
                0,
                idx -> {
                    withInputMode = (idx == 1);
                    inputCardLayout.show(inputCardsPanel, withInputMode ? CARD_WITH_INPUT : CARD_NO_INPUT);
                    lastCheckWrong = false;
                    refreshDockAndChips();
                }
        );
        topStrip.add(inputModeToggle, BorderLayout.WEST);

        JPanel goalWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        goalWrap.setBackground(StudioTheme.CARD);
        goalLabel = new JLabel("Meta 0/" + SESSION_GOAL);
        goalLabel.setFont(StudioTheme.FONT_MONO_BOLD);
        goalLabel.setForeground(StudioTheme.FG);
        goalWrap.add(goalLabel);

        goalBar = new JProgressBar(0, SESSION_GOAL);
        goalBar.setPreferredSize(new Dimension(110, 6));
        goalBar.setBackground(StudioTheme.BG);
        goalBar.setForeground(StudioTheme.SUCCESS);
        goalBar.setBorderPainted(false);
        goalWrap.add(goalBar);
        topStrip.add(goalWrap, BorderLayout.EAST);

        add(topStrip, BorderLayout.NORTH);

        // --- Center Card ---
        JPanel centerCard = new JPanel();
        centerCard.setLayout(new BoxLayout(centerCard, BoxLayout.Y_AXIS));
        centerCard.setBackground(StudioTheme.CARD);
        centerCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(20, 24, 20, 24)
        ));

        // Playback buttons row
        JPanel playRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        playRow.setBackground(StudioTheme.CARD);

        slowArpBtn = StudioComponents.studioButton("Arpejo lento", StudioIcons.play(StudioTheme.FG));
        slowArpBtn.addActionListener(e -> playSlowArpeggio());
        playRow.add(slowArpBtn);

        playMysteryBtn = new CirclePlayButton();
        playMysteryBtn.setToolTipText("Ouvir desafio (Espaço)");
        playMysteryBtn.addActionListener(e -> playMysterySound());
        playRow.add(playMysteryBtn);

        tonicBtn = StudioComponents.studioButton("Tônica (C)", StudioIcons.vol(StudioTheme.CHART3));
        tonicBtn.addActionListener(e -> playTonicReference());
        playRow.add(tonicBtn);

        playRow.setAlignmentX(Component.CENTER_ALIGNMENT);
        centerCard.add(playRow);
        centerCard.add(Box.createVerticalStrut(14));

        // Mystery symbol & feedback
        mysterySymbolLabel = new JLabel("?", SwingConstants.CENTER);
        mysterySymbolLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        centerCard.add(mysterySymbolLabel);
        centerCard.add(Box.createVerticalStrut(4));

        promptLabel = new JLabel("", SwingConstants.CENTER);
        promptLabel.setFont(StudioTheme.FONT_UI);
        promptLabel.setForeground(StudioTheme.MUTED);
        promptLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        centerCard.add(promptLabel);
        centerCard.add(Box.createVerticalStrut(6));

        feedbackLabel = new JLabel(" ", SwingConstants.CENTER);
        feedbackLabel.setFont(StudioTheme.FONT_UI_BOLD);
        feedbackLabel.setForeground(StudioTheme.MUTED);
        feedbackLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        centerCard.add(feedbackLabel);
        centerCard.add(Box.createVerticalStrut(16));

        // Input Mode Cards (Sem Input vs Com Input)
        // Card 1: Sem Input (2-column hairline panel)
        JPanel noInputGrid = new JPanel(new GridLayout(1, 2, 12, 0));
        noInputGrid.setBackground(StudioTheme.CARD);

        // Left: Escrever o nome
        JPanel typePanel = new JPanel();
        typePanel.setLayout(new BoxLayout(typePanel, BoxLayout.Y_AXIS));
        typePanel.setBackground(StudioTheme.BG);
        typePanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)
        ));
        JLabel typeTitle = new JLabel("ESCREVER O NOME");
        typeTitle.setFont(StudioTheme.FONT_MONO_BOLD);
        typeTitle.setForeground(StudioTheme.PRIMARY);
        typeTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        typePanel.add(typeTitle);
        typePanel.add(Box.createVerticalStrut(6));

        JLabel typeHint = new JLabel("Aceita notação BR, US, Jazz e enarmônicas (ex.: C7M, Bbm7, F#).");
        typeHint.setFont(StudioTheme.FONT_UI_SM);
        typeHint.setForeground(StudioTheme.MUTED);
        typeHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        typePanel.add(typeHint);
        typePanel.add(Box.createVerticalStrut(8));

        JPanel fieldRow = new JPanel(new BorderLayout(6, 0));
        fieldRow.setBackground(StudioTheme.BG);
        fieldRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        fieldRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

        answerField = new JTextField();
        if (answerField.getDocument() instanceof AbstractDocument doc) {
            doc.setDocumentFilter(new AnswerLengthFilter(MAX_ANSWER_LENGTH));
        }
        answerField.setFont(StudioTheme.FONT_MONO_BOLD);
        answerField.setBackground(StudioTheme.CARD);
        answerField.setForeground(StudioTheme.FG);
        answerField.setCaretColor(StudioTheme.FG);
        answerField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)
        ));
        answerField.addActionListener(e -> checkTypedAnswer());
        fieldRow.add(answerField, BorderLayout.CENTER);

        JButton okBtn = StudioComponents.primaryButton("OK", null);
        okBtn.addActionListener(e -> checkTypedAnswer());
        fieldRow.add(okBtn, BorderLayout.EAST);
        typePanel.add(fieldRow);

        noInputGrid.add(typePanel);

        // Right: Montar no Piano
        JPanel buildPanel = new JPanel(new BorderLayout(0, 8));
        buildPanel.setBackground(StudioTheme.BG);
        buildPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)
        ));

        JPanel buildTop = new JPanel();
        buildTop.setLayout(new BoxLayout(buildTop, BoxLayout.Y_AXIS));
        buildTop.setBackground(StudioTheme.BG);
        JLabel buildTitle = new JLabel("MONTAR NO PIANO");
        buildTitle.setFont(StudioTheme.FONT_MONO_BOLD);
        buildTitle.setForeground(StudioTheme.CHART3);
        buildTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        buildTop.add(buildTitle);
        buildTop.add(Box.createVerticalStrut(4));
        JLabel buildHint = new JLabel("Clique nas teclas do teclado abaixo para montar a resposta.");
        buildHint.setFont(StudioTheme.FONT_UI_SM);
        buildHint.setForeground(StudioTheme.MUTED);
        buildHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        buildTop.add(buildHint);
        buildPanel.add(buildTop, BorderLayout.NORTH);

        assemblyChipsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        assemblyChipsPanel.setBackground(StudioTheme.BG);
        buildPanel.add(assemblyChipsPanel, BorderLayout.CENTER);

        JPanel buildBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buildBtns.setBackground(StudioTheme.BG);
        JButton clearAsmBtn = StudioComponents.studioButton("Limpar", StudioIcons.close(StudioTheme.MUTED));
        clearAsmBtn.setFont(StudioTheme.FONT_UI_SM);
        clearAsmBtn.addActionListener(e -> {
            assembledMidis.clear();
            lastCheckWrong = false;
            refreshDockAndChips();
        });
        JButton verifyAsmBtn = StudioComponents.primaryButton("Verificar montagem", StudioIcons.check(StudioTheme.PRIMARY_FG));
        verifyAsmBtn.setFont(StudioTheme.FONT_UI_SM);
        verifyAsmBtn.addActionListener(e -> checkNotesSet(assembledMidis));
        buildBtns.add(clearAsmBtn);
        buildBtns.add(verifyAsmBtn);
        buildPanel.add(buildBtns, BorderLayout.SOUTH);

        noInputGrid.add(buildPanel);
        inputCardsPanel.add(noInputGrid, CARD_NO_INPUT);

        // Card 2: Com Input (MIDI / QWERTY)
        JPanel withInputBox = new JPanel(new BorderLayout(0, 10));
        withInputBox.setBackground(StudioTheme.BG);
        withInputBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));

        JLabel liveTitle = new JLabel("TOQUE NO TECLADO MIDI, TECLADO DO PC OU PIANO ABAIXO");
        liveTitle.setFont(StudioTheme.FONT_MONO_BOLD);
        liveTitle.setForeground(StudioTheme.PRIMARY);
        withInputBox.add(liveTitle, BorderLayout.NORTH);

        liveChipsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        liveChipsPanel.setBackground(StudioTheme.BG);
        withInputBox.add(liveChipsPanel, BorderLayout.CENTER);

        JPanel liveBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        liveBtns.setBackground(StudioTheme.BG);

        sustainBtn = StudioComponents.studioButton("Sustain", null);
        sustainBtn.setFont(StudioTheme.FONT_UI_SM);
        StudioComponents.setToggleOn(sustainBtn, sustainOn);
        sustainBtn.addActionListener(e -> {
            sustainOn = !sustainOn;
            StudioComponents.setToggleOn(sustainBtn, sustainOn);
            if (!sustainOn && !solved) {
                liveMidis.clear();
                refreshDockAndChips();
            }
        });

        JButton clearLiveBtn = StudioComponents.studioButton("Limpar", StudioIcons.close(StudioTheme.MUTED));
        clearLiveBtn.setFont(StudioTheme.FONT_UI_SM);
        clearLiveBtn.addActionListener(e -> {
            liveMidis.clear();
            lastCheckWrong = false;
            pianoDock.clearPressedKeys();
            refreshDockAndChips();
        });

        JButton verifyLiveBtn = StudioComponents.primaryButton("Verificar", StudioIcons.check(StudioTheme.PRIMARY_FG));
        verifyLiveBtn.setFont(StudioTheme.FONT_UI_SM);
        verifyLiveBtn.addActionListener(e -> checkNotesSet(liveMidis));

        liveBtns.add(sustainBtn);
        liveBtns.add(clearLiveBtn);
        liveBtns.add(verifyLiveBtn);
        withInputBox.add(liveBtns, BorderLayout.SOUTH);

        inputCardsPanel.add(withInputBox, CARD_WITH_INPUT);
        centerCard.add(inputCardsPanel);
        centerCard.add(Box.createVerticalStrut(16));

        // Bottom actions
        unsolvedActions = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        unsolvedActions.setBackground(StudioTheme.CARD);
        unsolvedActions.setAlignmentX(Component.CENTER_ALIGNMENT);
        JButton revealBtn = StudioComponents.studioButton("Revelar", StudioIcons.eye(StudioTheme.MUTED));
        revealBtn.addActionListener(e -> revealAnswer());
        JButton skipBtn = StudioComponents.studioButton("Pular", StudioIcons.chevR(StudioTheme.MUTED));
        skipBtn.setHorizontalTextPosition(SwingConstants.LEFT);
        skipBtn.addActionListener(e -> generateNextChallenge(true));
        unsolvedActions.add(revealBtn);
        unsolvedActions.add(skipBtn);
        centerCard.add(unsolvedActions);

        solvedActions = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        solvedActions.setBackground(StudioTheme.CARD);
        solvedActions.setAlignmentX(Component.CENTER_ALIGNMENT);
        JButton nextBtn = StudioComponents.primaryButton("Próximo desafio", StudioIcons.chevR(StudioTheme.PRIMARY_FG));
        nextBtn.setHorizontalTextPosition(SwingConstants.LEFT);
        nextBtn.addActionListener(e -> generateNextChallenge(true));
        solvedActions.add(nextBtn);
        centerCard.add(solvedActions);

        add(centerCard, BorderLayout.CENTER);

        challenge = CurriculumCatalog.generateEarChallenge(
                contentMode, controller.getKeyPc(), controller.getAccidentalMode(), controller.getNotationStyle(), rng
        );
    }

    private static final class AnswerLengthFilter extends DocumentFilter {
        private final int maxLength;

        private AnswerLengthFilter(int maxLength) {
            this.maxLength = maxLength;
        }

        @Override
        public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr)
                throws BadLocationException {
            if (string == null) {
                return;
            }
            int remaining = maxLength - fb.getDocument().getLength();
            if (remaining <= 0) {
                return;
            }
            super.insertString(fb, offset, string.length() > remaining ? string.substring(0, remaining) : string, attr);
        }

        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                throws BadLocationException {
            if (text == null) {
                super.replace(fb, offset, length, null, attrs);
                return;
            }
            int remaining = maxLength - (fb.getDocument().getLength() - length);
            if (remaining <= 0) {
                return;
            }
            super.replace(fb, offset, length, text.length() > remaining ? text.substring(0, remaining) : text, attrs);
        }
    }

    @Override
    public JComponent getHeaderSubComponent() {
        return headerSub;
    }

    @Override
    public void onModeShown() {
        refresh();
    }

    @Override
    public void onModeHidden() {
        slowArpTimer.stop();
    }

    @Override
    public void onMidiNoteOn(int midi, int velocity) {
        if (midi < 0 || midi > 127 || solved) {
            return;
        }
        if (withInputMode) {
            if (sustainOn && liveMidis.contains(midi)) {
                liveMidis.remove(midi);
            } else {
                liveMidis.add(midi);
            }
        } else {
            if (assembledMidis.contains(midi)) {
                assembledMidis.remove(midi);
            } else {
                assembledMidis.add(midi);
            }
        }
        lastCheckWrong = false;
        refreshDockAndChips();
    }

    @Override
    public void onMidiNoteOff(int midi) {
        if (withInputMode && !sustainOn && !solved) {
            liveMidis.remove(midi);
            refreshDockAndChips();
        }
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (repeat) {
            return false;
        }
        if (keyCode == KeyEvent.VK_SPACE) {
            playMysterySound();
            return true;
        }
        return false;
    }

    @Override
    public void refresh() {
        updatingUi = true;
        try {
            AccidentalMode acc = controller.getAccidentalMode();
            String tonicName = NoteName.format(controller.getKeyPc(), acc);
            tonicBtn.setText("Tônica (" + tonicName + ")");

            statsBadge.setText("SEQ " + streak + " · " + correctCount + "/" + attemptCount);
            goalLabel.setText("Meta " + Math.min(sessionSolved, SESSION_GOAL) + "/" + SESSION_GOAL);
            goalBar.setValue(Math.min(sessionSolved, SESSION_GOAL));

            boolean isChord = challenge != null && challenge.quality() != null;
            slowArpBtn.setVisible(isChord);

            inputModeToggle.setActiveIndex(withInputMode ? 1 : 0);
            inputCardLayout.show(inputCardsPanel, withInputMode ? CARD_WITH_INPUT : CARD_NO_INPUT);

            if (solved || revealed) {
                String sym = formatChallengeSymbol();
                mysterySymbolLabel.setText(StudioComponents.formatChordHtml(sym, 40));
            } else {
                mysterySymbolLabel.setText(StudioComponents.formatChordHtml("?", 40));
            }
            promptLabel.setText(challenge == null ? "" : challenge.prompt());

            unsolvedActions.setVisible(!solved && !revealed);
            solvedActions.setVisible(solved || revealed);

            refreshDockAndChips();
        } finally {
            updatingUi = false;
        }
    }

    private void handleNoteClick(int midi) {
        if (solved) {
            return;
        }
        if (withInputMode) {
            if (sustainOn && liveMidis.contains(midi)) {
                liveMidis.remove(midi);
            } else {
                liveMidis.add(midi);
            }
        } else {
            if (assembledMidis.contains(midi)) {
                assembledMidis.remove(midi);
            } else {
                assembledMidis.add(midi);
            }
        }
        lastCheckWrong = false;
        refreshDockAndChips();
    }

    private void checkTypedAnswer() {
        if (challenge == null || solved) {
            return;
        }
        String raw = answerField.getText();
        if (raw == null || raw.isBlank()) {
            feedbackLabel.setText("Digite uma cifra ou nota antes de verificar.");
            feedbackLabel.setForeground(StudioTheme.MUTED);
            return;
        }
        attemptCount++;
        boolean ok = ChordParser.matchesTypedAnswer(raw, challenge.rootPc(), challenge.quality());
        if (ok) {
            markSolved("Acertou! Era " + formatChallengeSymbol() + ".");
        } else {
            streak = 0;
            lastCheckWrong = true;
            feedbackLabel.setText("Ainda não. Tente ouvir novamente ou confira no piano.");
            feedbackLabel.setForeground(StudioTheme.ERROR);
            refresh();
        }
    }

    private void checkNotesSet(TreeSet<Integer> midis) {
        if (challenge == null || solved) {
            return;
        }
        if (midis.isEmpty()) {
            feedbackLabel.setText("Selecione pelo menos uma nota antes de verificar.");
            feedbackLabel.setForeground(StudioTheme.MUTED);
            return;
        }

        Set<Integer> targetPcs = targetPitchClasses();
        Set<Integer> userPcs = new HashSet<>();
        for (int m : midis) {
            userPcs.add(NoteName.wrapPc(m));
        }

        attemptCount++;
        if (userPcs.equals(targetPcs)) {
            markSolved("Excelente ouvido! Resposta correta: " + formatChallengeSymbol() + ".");
        } else {
            streak = 0;
            lastCheckWrong = true;
            feedbackLabel.setText("As notas não batem ainda. Ouça novamente e ajuste.");
            feedbackLabel.setForeground(StudioTheme.ERROR);
            refresh();
        }
    }

    private void markSolved(String message) {
        solved = true;
        revealed = false;
        lastCheckWrong = false;
        streak++;
        correctCount++;
        sessionSolved++;
        controller.playSuccessChime();
        feedbackLabel.setText(message);
        feedbackLabel.setForeground(StudioTheme.SUCCESS);
        refresh();
    }

    private void revealAnswer() {
        if (challenge == null || solved) {
            return;
        }
        revealed = true;
        streak = 0;
        lastCheckWrong = false;
        feedbackLabel.setText("Resposta revelada: " + formatChallengeSymbol());
        feedbackLabel.setForeground(StudioTheme.WARNING);
        refresh();
    }

    private void generateNextChallenge(boolean autoPlay) {
        slowArpTimer.stop();
        solved = false;
        revealed = false;
        lastCheckWrong = false;
        assembledMidis.clear();
        liveMidis.clear();
        answerField.setText("");
        pianoDock.clearPressedKeys();
        feedbackLabel.setText(" ");
        feedbackLabel.setForeground(StudioTheme.MUTED);

        challenge = CurriculumCatalog.generateEarChallenge(
                contentMode, controller.getKeyPc(), controller.getAccidentalMode(), controller.getNotationStyle(), rng
        );
        refresh();
        if (autoPlay) {
            playMysterySound();
        }
    }

    private void playMysterySound() {
        slowArpTimer.stop();
        if (challenge == null) {
            return;
        }
        if (challenge.quality() == null) {
            int[] m = challenge.chord().midiNotes();
            if (m.length > 0) {
                controller.playNote(m[0], 1.4);
            }
        } else {
            controller.playChord(challenge.chord());
        }
    }

    private void playSlowArpeggio() {
        slowArpTimer.stop();
        if (challenge == null || challenge.quality() == null) {
            playMysterySound();
            return;
        }
        int[] midis = challenge.chord().midiNotes();
        if (midis.length == 0) {
            return;
        }
        slowArpIndex = 0;
        controller.playNote(midis[0], 1.4);
        slowArpIndex = 1;
        if (midis.length > 1) {
            slowArpTimer.start();
        }
    }

    private void tickSlowArp() {
        if (challenge == null) {
            slowArpTimer.stop();
            return;
        }
        int[] midis = challenge.chord().midiNotes();
        if (slowArpIndex >= midis.length) {
            slowArpTimer.stop();
            return;
        }
        controller.playNote(midis[slowArpIndex++], 1.4);
    }

    private void playTonicReference() {
        int tonicMidi = 60 + NoteName.wrapPc(controller.getKeyPc());
        controller.playNote(tonicMidi, 1.2);
    }

    private void refreshDockAndChips() {
        AccidentalMode acc = controller.getAccidentalMode();
        TreeSet<Integer> activeSet = withInputMode ? liveMidis : assembledMidis;
        JPanel targetPanel = withInputMode ? liveChipsPanel : assemblyChipsPanel;

        targetPanel.removeAll();
        if (activeSet.isEmpty()) {
            JLabel empty = new JLabel(withInputMode ? "Nenhuma nota tocada." : "Nenhuma nota montada.");
            empty.setFont(StudioTheme.FONT_UI_SM);
            empty.setForeground(StudioTheme.MUTED);
            targetPanel.add(empty);
        } else {
            for (int midi : activeSet) {
                JLabel chip = new JLabel(NoteName.midiToLabel(midi, acc));
                chip.setFont(StudioTheme.FONT_MONO_BOLD);
                chip.setForeground(StudioTheme.FG);
                chip.setBackground(StudioTheme.ACCENT);
                chip.setOpaque(true);
                chip.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                solved ? StudioTheme.SUCCESS : (lastCheckWrong ? StudioTheme.ERROR : StudioTheme.PRIMARY), 1
                        ),
                        BorderFactory.createEmptyBorder(2, 7, 2, 7)
                ));
                targetPanel.add(chip);
            }
        }
        targetPanel.revalidate();
        targetPanel.repaint();

        Map<Integer, PianoDockPanel.KeyColor> colorMap = new HashMap<>();
        if (solved || revealed) {
            if (challenge != null) {
                for (int m : challenge.chord().midiNotes()) {
                    colorMap.put(m, new PianoDockPanel.KeyColor(StudioTheme.SUCCESS, null));
                }
            }
        } else {
            Color c = lastCheckWrong ? StudioTheme.ERROR : StudioTheme.PRIMARY;
            for (int m : activeSet) {
                colorMap.put(m, new PianoDockPanel.KeyColor(c, null));
            }
        }

        String readout = (solved || revealed)
                ? "Resposta: " + formatChallengeSymbol()
                : (activeSet.isEmpty() ? "Ouça e identifique o som" : "Notas selecionadas: " + activeSet.size());
        pianoDock.setState(
                null,
                readout,
                "ear",
                colorMap,
                Collections.emptySet(),
                Collections.emptySet(),
                controller.isShowPianoQwerty()
        );
    }

    private Set<Integer> targetPitchClasses() {
        Set<Integer> pcs = new HashSet<>();
        if (challenge == null) {
            return pcs;
        }
        if (challenge.quality() == null) {
            pcs.add(NoteName.wrapPc(challenge.rootPc()));
        } else {
            for (int off : challenge.quality().uniquePitchClassOffsets()) {
                pcs.add(NoteName.wrapPc(challenge.rootPc() + off));
            }
        }
        return pcs;
    }

    private String formatChallengeSymbol() {
        if (challenge == null) {
            return "";
        }
        AccidentalMode acc = controller.getAccidentalMode();
        NotationStyle not = controller.getNotationStyle();
        if (challenge.quality() == null) {
            return NoteName.format(challenge.rootPc(), acc);
        }
        return challenge.quality().formatSymbol(challenge.rootPc(), acc, not);
    }

    @SuppressWarnings("serial")
    private static final class CirclePlayButton extends JButton {
        private static final int SIZE = 56;
        private boolean hovered;

        private CirclePlayButton() {
            setPreferredSize(new Dimension(SIZE, SIZE));
            setMinimumSize(new Dimension(SIZE, SIZE));
            setMaximumSize(new Dimension(SIZE, SIZE));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseEntered(java.awt.event.MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int w = getWidth();
                int h = getHeight();
                g2.setColor(hovered ? StudioTheme.PRIMARY_HOVER : StudioTheme.PRIMARY);
                g2.fillOval(1, 1, w - 2, h - 2);
                g2.setColor(StudioTheme.BORDER_STRONG);
                g2.setStroke(StudioTheme.STROKE_1);
                g2.drawOval(1, 1, w - 2, h - 2);

                var icon = StudioIcons.playLg(StudioTheme.PRIMARY_FG);
                int ix = (w - icon.getIconWidth()) / 2 + 2;
                int iy = (h - icon.getIconHeight()) / 2;
                icon.paintIcon(this, g2, ix, iy);
            } finally {
                g2.dispose();
            }
        }
    }

    @SuppressWarnings("serial")
    private static final class MatteRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus
        ) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            setFont(StudioTheme.FONT_UI_SM);
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            setBackground(isSelected ? StudioTheme.ACCENT : StudioTheme.CARD);
            setForeground(StudioTheme.FG);
            return this;
        }
    }
}
