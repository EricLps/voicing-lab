package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ChordTone;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.LessonChord;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.LessonModule;
import com.ericlopes.voicinglab.theory.Hand;
import com.ericlopes.voicinglab.theory.HarmonicFunction;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.NotationStyle;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.VoicingStyle;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioIcons;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Mode 1: Guided voicing lessons with Antes/Depois comparison, voicing ladder,
 * reveal/challenge toggle, and persisted module completion.
 */
@SuppressWarnings("serial")
public final class LessonsPanel extends JPanel implements ModeView {

    private static final VoicingStyle[] VOICINGS = VoicingStyle.values();

    private final AppController controller;
    private final PianoDockPanel pianoDock;
    private final Consumer<ModeId> navigate;
    private final List<LessonModule> modules;

    private final JPanel headerSub;
    private final JComboBox<LessonModule> moduleCombo;

    private final JPanel stepPillsPanel;
    private final StudioComponents.SegmentedGroup compareToggle;
    private final JLabel moduleSubtitleLabel;
    private final JLabel diffBadgeLabel;
    private final JLabel chordSymbolLabel;
    private final JLabel chordFormulaLabel;
    private final JLabel chordVibeLabel;

    private final JLabel whyLabel;
    private final JLabel handsLabel;
    private final JLabel handTrickPill;
    private final JLabel whereLabel;

    private final StudioComponents.SegmentedGroup voicingSelector;
    private final JButton prevBtn;
    private final JButton listenBtn;
    private final JButton revealBtn;
    private final JButton nextOrProgBtn;

    private final JPanel ladderList;
    private final JLabel beforeSymbolLabel;
    private final JLabel beforeFormulaLabel;
    private final JLabel afterSymbolLabel;
    private final JLabel afterFormulaLabel;
    private final JLabel progressCounterLabel;
    private final JProgressBar progressBar;
    private final JButton completeBtn;

    private int moduleIndex;
    private int chordIndex;
    private boolean showAfter = true;
    private boolean revealed = true;
    private VoicingStyle voicingStyle = VoicingStyle.ABERTO;
    private boolean updatingUi;

    public LessonsPanel(AppController controller, PianoDockPanel pianoDock, Consumer<ModeId> navigate) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");
        this.navigate = navigate;
        this.modules = CurriculumCatalog.lessonModules();

        setLayout(new BorderLayout(0, 12));
        setBackground(StudioTheme.CONTENT);
        setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        // --- Header Sub-component ---
        headerSub = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        headerSub.setBackground(StudioTheme.SIDEBAR);
        moduleCombo = new JComboBox<>(new DefaultComboBoxModel<>(modules.toArray(new LessonModule[0])));
        moduleCombo.setFont(StudioTheme.FONT_UI_SM);
        moduleCombo.setBackground(StudioTheme.CARD);
        moduleCombo.setForeground(StudioTheme.FG);
        moduleCombo.setFocusable(false);
        moduleCombo.setPreferredSize(new Dimension(260, 28));
        moduleCombo.setRenderer(new ModuleComboRenderer());
        moduleCombo.addActionListener(e -> {
            if (!updatingUi) {
                int idx = moduleCombo.getSelectedIndex();
                if (idx >= 0 && idx < modules.size()) {
                    moduleIndex = idx;
                    chordIndex = 0;
                    revealed = true;
                    showAfter = true;
                    refresh();
                }
            }
        });
        headerSub.add(moduleCombo);

        // --- Top module info strip ---
        JPanel topStrip = new JPanel(new BorderLayout(12, 6));
        topStrip.setBackground(StudioTheme.CONTENT);

        JPanel titleRow = new JPanel(new BorderLayout(10, 0));
        titleRow.setBackground(StudioTheme.CONTENT);
        moduleSubtitleLabel = new JLabel();
        moduleSubtitleLabel.setFont(StudioTheme.FONT_UI);
        moduleSubtitleLabel.setForeground(StudioTheme.MUTED);
        titleRow.add(moduleSubtitleLabel, BorderLayout.CENTER);

        diffBadgeLabel = new JLabel();
        diffBadgeLabel.setFont(StudioTheme.FONT_MONO_BOLD);
        diffBadgeLabel.setForeground(StudioTheme.CHART3);
        diffBadgeLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                BorderFactory.createEmptyBorder(2, 8, 2, 8)
        ));
        titleRow.add(diffBadgeLabel, BorderLayout.EAST);
        topStrip.add(titleRow, BorderLayout.NORTH);

        stepPillsPanel = new JPanel(new GridLayout(1, 4, 8, 0));
        stepPillsPanel.setBackground(StudioTheme.CONTENT);
        topStrip.add(stepPillsPanel, BorderLayout.CENTER);
        add(topStrip, BorderLayout.NORTH);

        // --- 2-Column Main Split ---
        JPanel split = new JPanel(new GridBagLayout());
        split.setBackground(StudioTheme.CONTENT);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        // Left column: Chord hero + teaching cards + voicing selector + actions
        JPanel leftCol = new JPanel();
        leftCol.setLayout(new BoxLayout(leftCol, BoxLayout.Y_AXIS));
        leftCol.setBackground(StudioTheme.CONTENT);

        // Hero card
        JPanel heroCard = new JPanel(new BorderLayout(0, 8));
        heroCard.setBackground(StudioTheme.CARD);
        heroCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));

        JPanel heroTop = new JPanel(new BorderLayout(10, 0));
        heroTop.setBackground(StudioTheme.CARD);
        JLabel heroEyebrow = new JLabel("VOICING EM ESTUDO");
        heroEyebrow.setFont(StudioTheme.FONT_MONO_BOLD);
        heroEyebrow.setForeground(StudioTheme.MUTED);
        heroTop.add(heroEyebrow, BorderLayout.WEST);

        compareToggle = StudioComponents.segmentedGroup(
                List.of("Antes", "Depois"),
                1,
                idx -> {
                    if (!updatingUi) {
                        showAfter = (idx == 1);
                        refresh();
                        playCurrentChord();
                    }
                }
        );
        heroTop.add(compareToggle, BorderLayout.EAST);
        heroCard.add(heroTop, BorderLayout.NORTH);

        JPanel heroCenter = new JPanel();
        heroCenter.setLayout(new BoxLayout(heroCenter, BoxLayout.Y_AXIS));
        heroCenter.setBackground(StudioTheme.CARD);

        chordSymbolLabel = new JLabel();
        chordSymbolLabel.setFont(StudioTheme.FONT_CHORD_LG);
        chordSymbolLabel.setForeground(StudioTheme.FG);
        chordSymbolLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        heroCenter.add(chordSymbolLabel);
        heroCenter.add(Box.createVerticalStrut(4));

        chordFormulaLabel = new JLabel();
        chordFormulaLabel.setFont(StudioTheme.FONT_MONO);
        chordFormulaLabel.setForeground(StudioTheme.CHART3);
        chordFormulaLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        heroCenter.add(chordFormulaLabel);
        heroCenter.add(Box.createVerticalStrut(6));

        chordVibeLabel = new JLabel();
        chordVibeLabel.setFont(StudioTheme.FONT_UI);
        chordVibeLabel.setForeground(StudioTheme.MUTED);
        chordVibeLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        heroCenter.add(chordVibeLabel);
        heroCard.add(heroCenter, BorderLayout.CENTER);

        heroCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        leftCol.add(heroCard);
        leftCol.add(Box.createVerticalStrut(10));

        // Teaching cards
        JPanel whyCard = StudioComponents.sectionCard("POR QUE SOA BONITO", StudioTheme.PRIMARY);
        whyLabel = wrapLabel("");
        whyCard.add(whyLabel, BorderLayout.CENTER);
        whyCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        leftCol.add(whyCard);
        leftCol.add(Box.createVerticalStrut(8));

        JPanel handsCard = StudioComponents.sectionCard("COMO MONTAR NAS MÃOS", StudioTheme.SUCCESS);
        JPanel handsInner = new JPanel();
        handsInner.setLayout(new BoxLayout(handsInner, BoxLayout.Y_AXIS));
        handsInner.setBackground(StudioTheme.CARD);
        handsLabel = wrapLabel("");
        handsLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        handsInner.add(handsLabel);
        handsInner.add(Box.createVerticalStrut(6));
        handTrickPill = new JLabel();
        handTrickPill.setFont(StudioTheme.FONT_MONO);
        handTrickPill.setForeground(StudioTheme.FG);
        handTrickPill.setBackground(StudioTheme.BG);
        handTrickPill.setOpaque(true);
        handTrickPill.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)
        ));
        handTrickPill.setAlignmentX(Component.LEFT_ALIGNMENT);
        handsInner.add(handTrickPill);
        handsCard.add(handsInner, BorderLayout.CENTER);
        handsCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        leftCol.add(handsCard);
        leftCol.add(Box.createVerticalStrut(8));

        JPanel whereCard = StudioComponents.sectionCard("ONDE USAR", StudioTheme.WARNING);
        whereLabel = wrapLabel("");
        whereCard.add(whereLabel, BorderLayout.CENTER);
        whereCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        leftCol.add(whereCard);
        leftCol.add(Box.createVerticalStrut(10));

        // 5-voicing selector
        JPanel voicingRow = new JPanel(new BorderLayout(8, 0));
        voicingRow.setBackground(StudioTheme.CONTENT);
        JLabel voicingTitle = new JLabel("VOICING");
        voicingTitle.setFont(StudioTheme.FONT_MONO_BOLD);
        voicingTitle.setForeground(StudioTheme.MUTED);
        voicingRow.add(voicingTitle, BorderLayout.WEST);

        List<String> vLabels = new ArrayList<>(VOICINGS.length);
        for (VoicingStyle vs : VOICINGS) {
            vLabels.add(vs.label());
        }
        voicingSelector = StudioComponents.segmentedGroup(
                vLabels,
                0,
                idx -> {
                    if (!updatingUi && idx >= 0 && idx < VOICINGS.length) {
                        voicingStyle = VOICINGS[idx];
                        refresh();
                    }
                }
        );
        voicingRow.add(voicingSelector, BorderLayout.CENTER);
        voicingRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        leftCol.add(voicingRow);
        leftCol.add(Box.createVerticalStrut(10));

        // Action row
        JPanel actionsRow = new JPanel(new BorderLayout(8, 0));
        actionsRow.setBackground(StudioTheme.CONTENT);

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        leftActions.setBackground(StudioTheme.CONTENT);
        prevBtn = StudioComponents.studioButton("Anterior", StudioIcons.chevL(StudioTheme.FG));
        prevBtn.addActionListener(e -> stepChord(-1));
        listenBtn = StudioComponents.primaryButton("Ouvir", StudioIcons.play(StudioTheme.PRIMARY_FG));
        listenBtn.addActionListener(e -> playCurrentChord());
        revealBtn = StudioComponents.studioButton("Ocultar", StudioIcons.eyeOff(StudioTheme.MUTED));
        revealBtn.addActionListener(e -> toggleReveal());
        leftActions.add(prevBtn);
        leftActions.add(listenBtn);
        leftActions.add(revealBtn);
        actionsRow.add(leftActions, BorderLayout.WEST);

        nextOrProgBtn = StudioComponents.primaryButton("Próximo", StudioIcons.chevR(StudioTheme.PRIMARY_FG));
        nextOrProgBtn.setHorizontalTextPosition(SwingConstants.LEFT);
        nextOrProgBtn.addActionListener(e -> handleNextOrProgression());
        actionsRow.add(nextOrProgBtn, BorderLayout.EAST);
        actionsRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        leftCol.add(actionsRow);

        gc.gridx = 0;
        gc.weightx = 0.58;
        gc.insets = new Insets(0, 0, 0, 12);
        split.add(leftCol, gc);

        // Right column: Voicing Ladder + Antes -> Depois highlight + Completion footer
        JPanel rightCol = new JPanel(new BorderLayout(0, 10));
        rightCol.setBackground(StudioTheme.CONTENT);

        JPanel ladderCard = StudioComponents.sectionCard("ESCADA DE NOTAS (AGUDO -> GRAVE)", StudioTheme.CHART3);
        ladderList = new JPanel();
        ladderList.setLayout(new BoxLayout(ladderList, BoxLayout.Y_AXIS));
        ladderList.setBackground(StudioTheme.CARD);
        ladderCard.add(ladderList, BorderLayout.CENTER);
        rightCol.add(ladderCard, BorderLayout.CENTER);

        // Antes -> Depois highlight + progress footer stacked SOUTH
        JPanel rightBottom = new JPanel();
        rightBottom.setLayout(new BoxLayout(rightBottom, BoxLayout.Y_AXIS));
        rightBottom.setBackground(StudioTheme.CONTENT);

        JPanel diffCard = StudioComponents.sectionCard("ANTES -> DEPOIS", StudioTheme.PRIMARY);
        JPanel diffGrid = new JPanel(new GridLayout(1, 2, 8, 0));
        diffGrid.setBackground(StudioTheme.CARD);

        JPanel beforeBox = new JPanel();
        beforeBox.setLayout(new BoxLayout(beforeBox, BoxLayout.Y_AXIS));
        beforeBox.setBackground(StudioTheme.BG);
        beforeBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
        ));
        JLabel bTag = new JLabel("TRÍADE BÁSICA");
        bTag.setFont(StudioTheme.FONT_MONO);
        bTag.setForeground(StudioTheme.MUTED);
        bTag.setAlignmentX(Component.LEFT_ALIGNMENT);
        beforeSymbolLabel = new JLabel();
        beforeSymbolLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        beforeFormulaLabel = new JLabel();
        beforeFormulaLabel.setFont(StudioTheme.FONT_MONO);
        beforeFormulaLabel.setForeground(StudioTheme.MUTED);
        beforeFormulaLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton playBeforeBtn = StudioComponents.ghostButton("Ouvir Antes", StudioIcons.play(StudioTheme.MUTED));
        playBeforeBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        playBeforeBtn.addActionListener(e -> {
            showAfter = false;
            refresh();
            playCurrentChord();
        });
        beforeBox.add(bTag);
        beforeBox.add(Box.createVerticalStrut(4));
        beforeBox.add(beforeSymbolLabel);
        beforeBox.add(Box.createVerticalStrut(2));
        beforeBox.add(beforeFormulaLabel);
        beforeBox.add(Box.createVerticalStrut(4));
        beforeBox.add(playBeforeBtn);

        JPanel afterBox = new JPanel();
        afterBox.setLayout(new BoxLayout(afterBox, BoxLayout.Y_AXIS));
        afterBox.setBackground(StudioTheme.surfaceTint(StudioTheme.CARD, StudioTheme.PRIMARY, 0.14f));
        afterBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.PRIMARY, 1),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
        ));
        JLabel aTag = new JLabel("VOICING DA AULA");
        aTag.setFont(StudioTheme.FONT_MONO_BOLD);
        aTag.setForeground(StudioTheme.PRIMARY);
        aTag.setAlignmentX(Component.LEFT_ALIGNMENT);
        afterSymbolLabel = new JLabel();
        afterSymbolLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        afterFormulaLabel = new JLabel();
        afterFormulaLabel.setFont(StudioTheme.FONT_MONO);
        afterFormulaLabel.setForeground(StudioTheme.CHART3);
        afterFormulaLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton playAfterBtn = StudioComponents.ghostButton("Ouvir Depois", StudioIcons.play(StudioTheme.PRIMARY));
        playAfterBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        playAfterBtn.addActionListener(e -> {
            showAfter = true;
            refresh();
            playCurrentChord();
        });
        afterBox.add(aTag);
        afterBox.add(Box.createVerticalStrut(4));
        afterBox.add(afterSymbolLabel);
        afterBox.add(Box.createVerticalStrut(2));
        afterBox.add(afterFormulaLabel);
        afterBox.add(Box.createVerticalStrut(4));
        afterBox.add(playAfterBtn);

        diffGrid.add(beforeBox);
        diffGrid.add(afterBox);
        diffCard.add(diffGrid, BorderLayout.CENTER);
        diffCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        rightBottom.add(diffCard);
        rightBottom.add(Box.createVerticalStrut(10));

        // Completion card
        JPanel footerCard = new JPanel(new BorderLayout(10, 6));
        footerCard.setBackground(StudioTheme.CARD);
        footerCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        JPanel counterWrap = new JPanel(new BorderLayout(0, 4));
        counterWrap.setBackground(StudioTheme.CARD);
        progressCounterLabel = new JLabel("0/10 concluídas");
        progressCounterLabel.setFont(StudioTheme.FONT_MONO_BOLD);
        progressCounterLabel.setForeground(StudioTheme.FG);
        counterWrap.add(progressCounterLabel, BorderLayout.NORTH);

        progressBar = new JProgressBar(0, modules.size());
        progressBar.setPreferredSize(new Dimension(120, 6));
        progressBar.setBackground(StudioTheme.BG);
        progressBar.setForeground(StudioTheme.SUCCESS);
        progressBar.setBorderPainted(false);
        counterWrap.add(progressBar, BorderLayout.CENTER);
        footerCard.add(counterWrap, BorderLayout.CENTER);

        completeBtn = StudioComponents.studioButton("Concluir", StudioIcons.check(StudioTheme.FG));
        completeBtn.addActionListener(e -> {
            LessonModule mod = currentModule();
            controller.toggleLessonCompleted(mod.id());
            boolean done = controller.getCompletedLessons().contains(mod.id());
            controller.showToast(done ? "Módulo marcado como concluído." : "Módulo reaberto para estudo.");
        });
        footerCard.add(completeBtn, BorderLayout.EAST);
        footerCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        rightBottom.add(footerCard);

        rightCol.add(rightBottom, BorderLayout.SOUTH);

        gc.gridx = 1;
        gc.weightx = 0.42;
        gc.insets = new Insets(0, 0, 0, 0);
        split.add(rightCol, gc);

        add(split, BorderLayout.CENTER);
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
        // No local timers in LessonsPanel.
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (repeat) {
            return false;
        }
        return switch (keyCode) {
            case KeyEvent.VK_SPACE -> {
                playCurrentChord();
                yield true;
            }
            case KeyEvent.VK_LEFT -> {
                stepChord(-1);
                yield true;
            }
            case KeyEvent.VK_RIGHT -> {
                stepChord(1);
                yield true;
            }
            case KeyEvent.VK_V -> {
                cycleVoicing();
                yield true;
            }
            case KeyEvent.VK_R -> {
                toggleReveal();
                yield true;
            }
            default -> false;
        };
    }

    @Override
    public void refresh() {
        updatingUi = true;
        try {
            if (moduleCombo.getSelectedIndex() != moduleIndex) {
                moduleCombo.setSelectedIndex(moduleIndex);
            }
            moduleCombo.repaint();

            LessonModule mod = currentModule();
            LessonChord lessonChord = currentLessonChord();
            int keyPc = controller.getKeyPc();
            AccidentalMode acc = controller.getAccidentalMode();
            NotationStyle not = controller.getNotationStyle();
            int rootPc = NoteName.wrapPc(keyPc + lessonChord.degreeOffset());

            VoicedChord afterChord = VoicingEngine.applyVoicing(
                    rootPc, lessonChord.quality(), voicingStyle, acc, not, lessonChord.roman(), null
            );
            ChordQuality plainQuality = isMinorQuality(lessonChord.quality()) ? ChordQuality.MIN : ChordQuality.MAJ;
            VoicedChord beforeChord = VoicingEngine.applyVoicing(
                    rootPc, plainQuality, VoicingStyle.FECHADO, acc, not, lessonChord.roman(), null
            );
            VoicedChord activeChord = showAfter ? afterChord : beforeChord;

            moduleSubtitleLabel.setText(mod.subtitle());
            diffBadgeLabel.setText(mod.diff());
            compareToggle.setActiveIndex(showAfter ? 1 : 0);
            voicingSelector.setActiveIndex(voicingStyle.ordinal());

            // Step pills
            stepPillsPanel.removeAll();
            for (int i = 0; i < mod.chords().size(); i++) {
                final int idx = i;
                LessonChord lc = mod.chords().get(i);
                int cRoot = NoteName.wrapPc(keyPc + lc.degreeOffset());
                String cSym = lc.quality().formatSymbol(cRoot, acc, not);
                boolean active = (i == chordIndex);

                JButton pill = new JButton();
                pill.setLayout(new BorderLayout(6, 0));
                pill.setFocusPainted(false);
                pill.setOpaque(true);
                pill.setContentAreaFilled(true);
                pill.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                pill.setBackground(active ? StudioTheme.surfaceTint(StudioTheme.CARD, StudioTheme.PRIMARY, 0.24f) : StudioTheme.CARD);
                pill.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(active ? StudioTheme.PRIMARY : StudioTheme.BORDER, 1),
                        BorderFactory.createEmptyBorder(7, 10, 7, 10)
                ));

                JLabel romanLbl = new JLabel(lc.roman());
                romanLbl.setFont(StudioTheme.FONT_MONO_BOLD);
                romanLbl.setForeground(active ? StudioTheme.PRIMARY : StudioTheme.MUTED);
                pill.add(romanLbl, BorderLayout.WEST);

                JLabel symLbl = new JLabel(revealed ? StudioComponents.formatChordHtml(cSym, 14) : "?");
                symLbl.setFont(StudioTheme.FONT_CHORD_SM);
                symLbl.setForeground(StudioTheme.FG);
                symLbl.setHorizontalAlignment(SwingConstants.RIGHT);
                pill.add(symLbl, BorderLayout.CENTER);

                pill.addActionListener(e -> {
                    chordIndex = idx;
                    showAfter = true;
                    refresh();
                    playCurrentChord();
                });
                stepPillsPanel.add(pill);
            }
            stepPillsPanel.revalidate();
            stepPillsPanel.repaint();

            // Hero chord
            if (revealed) {
                chordSymbolLabel.setText(StudioComponents.formatChordHtml(activeChord.symbol(), 34));
                chordFormulaLabel.setText(activeChord.formula() + "  ·  " + activeChord.voicingStyle().label());
                chordVibeLabel.setText(activeChord.vibe());
            } else {
                chordSymbolLabel.setText(StudioComponents.formatChordHtml("?", 34));
                chordFormulaLabel.setText("Modo desafio ativo — ouça e tente identificar as notas");
                chordVibeLabel.setText("Pressione R ou clique em Revelar para conferir o acorde.");
            }

            // Teaching cards
            whyLabel.setText(htmlParagraph(lessonChord.why()));
            handsLabel.setText(htmlParagraph(lessonChord.hands()));
            handTrickPill.setText(revealed ? afterChord.handTrick() : "Oculto no modo desafio");
            whereLabel.setText(htmlParagraph(lessonChord.where()));

            // Reveal toggle button
            revealBtn.setText(revealed ? "Ocultar" : "Revelar");
            revealBtn.setIcon(revealed ? StudioIcons.eyeOff(StudioTheme.MUTED) : StudioIcons.eye(StudioTheme.PRIMARY));
            StudioComponents.setToggleOn(revealBtn, !revealed);

            // Prev / Next or Progression
            prevBtn.setEnabled(chordIndex > 0);
            boolean lastStep = chordIndex >= mod.chords().size() - 1;
            if (lastStep) {
                nextOrProgBtn.setText("Progressão");
                nextOrProgBtn.setIcon(StudioIcons.arrowUR(StudioTheme.PRIMARY_FG));
            } else {
                nextOrProgBtn.setText("Próximo");
                nextOrProgBtn.setIcon(StudioIcons.chevR(StudioTheme.PRIMARY_FG));
            }

            // Voicing ladder (high -> low)
            rebuildLadder(activeChord);

            // Antes -> Depois comparison
            beforeSymbolLabel.setText(revealed ? StudioComponents.formatChordHtml(beforeChord.symbol(), 18) : "?");
            beforeFormulaLabel.setText(revealed ? beforeChord.formula() : "---");
            afterSymbolLabel.setText(revealed ? StudioComponents.formatChordHtml(afterChord.symbol(), 18) : "?");
            afterFormulaLabel.setText(revealed ? afterChord.formula() : "---");

            // Completion counter
            List<String> completed = controller.getCompletedLessons();
            int doneCount = 0;
            for (LessonModule m : modules) {
                if (completed.contains(m.id())) {
                    doneCount++;
                }
            }
            progressCounterLabel.setText(doneCount + "/" + modules.size() + " concluídas");
            progressBar.setValue(doneCount);

            boolean thisDone = completed.contains(mod.id());
            completeBtn.setText(thisDone ? "Feito" : "Concluir");
            completeBtn.setIcon(StudioIcons.check(thisDone ? StudioTheme.SUCCESS : StudioTheme.FG));
            StudioComponents.setToggleOn(completeBtn, thisDone);

            // Bottom PianoDock sync
            if (revealed) {
                String readout = activeChord.symbol() + "  ·  " + activeChord.formula()
                        + (showAfter ? "  ·  Depois" : "  ·  Antes");
                pianoDock.setActiveChord(activeChord, readout);
            } else {
                pianoDock.setState(
                        null,
                        "Modo desafio — ouça e descubra o voicing",
                        "roles",
                        Collections.emptyMap(),
                        Collections.emptySet(),
                        Collections.emptySet(),
                        controller.isShowPianoQwerty()
                );
            }
        } finally {
            updatingUi = false;
        }
    }

    private void rebuildLadder(VoicedChord chord) {
        ladderList.removeAll();
        if (!revealed) {
            JLabel hidden = new JLabel("Voicing oculto — clique em Revelar para ver as notas.");
            hidden.setFont(StudioTheme.FONT_UI);
            hidden.setForeground(StudioTheme.MUTED);
            hidden.setBorder(BorderFactory.createEmptyBorder(16, 4, 16, 4));
            hidden.setAlignmentX(Component.LEFT_ALIGNMENT);
            ladderList.add(hidden);
            ladderList.revalidate();
            ladderList.repaint();
            return;
        }

        List<ChordTone> sorted = new ArrayList<>(chord.tones());
        sorted.sort(Comparator.comparingInt(ChordTone::midi).reversed());

        for (int i = 0; i < sorted.size(); i++) {
            ChordTone t = sorted.get(i);
            Color roleColor = StudioTheme.colorForRole(t.role());

            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setBackground(StudioTheme.BG);
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(6, 10, 6, 10)
            ));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);

            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            left.setBackground(StudioTheme.BG);

            JPanel swatch = new JPanel();
            swatch.setBackground(roleColor);
            swatch.setPreferredSize(new Dimension(10, 14));
            swatch.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1));
            left.add(swatch);

            JLabel noteLbl = new JLabel(t.fullName());
            noteLbl.setFont(StudioTheme.FONT_MONO_BOLD);
            noteLbl.setForeground(StudioTheme.FG);
            noteLbl.setPreferredSize(new Dimension(38, 18));
            left.add(noteLbl);

            JLabel intLbl = new JLabel(t.label());
            intLbl.setFont(StudioTheme.FONT_MONO);
            intLbl.setForeground(roleColor);
            intLbl.setPreferredSize(new Dimension(34, 18));
            left.add(intLbl);

            JLabel roleLbl = new JLabel(t.role().label());
            roleLbl.setFont(StudioTheme.FONT_UI_SM);
            roleLbl.setForeground(StudioTheme.MUTED);
            left.add(roleLbl);

            row.add(left, BorderLayout.CENTER);

            JLabel handLbl = new JLabel(t.hand() == Hand.LH ? "LH" : "RH");
            handLbl.setFont(StudioTheme.FONT_MONO_BOLD);
            handLbl.setForeground(t.hand() == Hand.LH ? StudioTheme.PRIMARY : StudioTheme.CHART3);
            handLbl.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                    BorderFactory.createEmptyBorder(1, 6, 1, 6)
            ));
            row.add(handLbl, BorderLayout.EAST);

            ladderList.add(row);
            if (i < sorted.size() - 1) {
                ladderList.add(Box.createVerticalStrut(5));
            }
        }
        ladderList.revalidate();
        ladderList.repaint();
    }

    private void stepChord(int delta) {
        LessonModule mod = currentModule();
        int next = chordIndex + delta;
        if (next >= 0 && next < mod.chords().size()) {
            chordIndex = next;
            showAfter = true;
            refresh();
            playCurrentChord();
        }
    }

    private void handleNextOrProgression() {
        LessonModule mod = currentModule();
        if (chordIndex < mod.chords().size() - 1) {
            stepChord(1);
            return;
        }
        // Send module progression to Metrônomo custom chords and navigate.
        List<SavedChordEntry> entries = new ArrayList<>(mod.chords().size());
        for (LessonChord lc : mod.chords()) {
            HarmonicFunction fn = CurriculumCatalog.detectHarmonicFunction(lc.degreeOffset(), lc.quality());
            entries.add(new SavedChordEntry(lc.degreeOffset(), lc.quality().key(), voicingStyle.name(), fn.name()));
        }
        controller.setCustomMetroChords(entries);
        controller.showToast("Progressão da aula enviada ao Metrônomo.");
        if (navigate != null) {
            navigate.accept(ModeId.METRONOME);
        } else {
            controller.switchMode(ModeId.METRONOME);
        }
    }

    private void cycleVoicing() {
        int next = (voicingStyle.ordinal() + 1) % VOICINGS.length;
        voicingStyle = VOICINGS[next];
        refresh();
        playCurrentChord();
    }

    private void toggleReveal() {
        revealed = !revealed;
        refresh();
    }

    private void playCurrentChord() {
        LessonChord lc = currentLessonChord();
        int rootPc = NoteName.wrapPc(controller.getKeyPc() + lc.degreeOffset());
        ChordQuality q = showAfter ? lc.quality() : (isMinorQuality(lc.quality()) ? ChordQuality.MIN : ChordQuality.MAJ);
        VoicingStyle vs = showAfter ? voicingStyle : VoicingStyle.FECHADO;
        VoicedChord chord = VoicingEngine.applyVoicing(
                rootPc, q, vs, controller.getAccidentalMode(), controller.getNotationStyle(), lc.roman(), null
        );
        controller.playChord(chord);
    }

    private LessonModule currentModule() {
        int safe = Math.max(0, Math.min(modules.size() - 1, moduleIndex));
        return modules.get(safe);
    }

    private LessonChord currentLessonChord() {
        LessonModule mod = currentModule();
        int safe = Math.max(0, Math.min(mod.chords().size() - 1, chordIndex));
        return mod.chords().get(safe);
    }

    private static boolean isMinorQuality(ChordQuality q) {
        return switch (q) {
            case MIN, M7, M9, M11, MIN_MAJ9 -> true;
            default -> false;
        };
    }

    private static JLabel wrapLabel(String html) {
        JLabel l = new JLabel(html);
        l.setFont(StudioTheme.FONT_UI);
        l.setForeground(StudioTheme.FG);
        l.setVerticalAlignment(SwingConstants.TOP);
        return l;
    }

    private static String htmlParagraph(String text) {
        return "<html><body style='width:380px'>" + StudioComponents.escapeHtml(text) + "</body></html>";
    }

    @SuppressWarnings("serial")
    private final class ModuleComboRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus
        ) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            setFont(StudioTheme.FONT_UI_SM);
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            if (value instanceof LessonModule mod) {
                int idx = modules.indexOf(mod) + 1;
                String num = idx < 10 ? "0" + idx : String.valueOf(idx);
                boolean done = controller.getCompletedLessons().contains(mod.id());
                String title = mod.title().replaceFirst("^\\d+\\.\\s*", "");
                setText(num + " · " + title + (done ? " (Concluído)" : ""));
                setIcon(done ? StudioIcons.check(StudioTheme.SUCCESS) : null);
                setIconTextGap(6);
            }
            setBackground(isSelected ? StudioTheme.ACCENT : StudioTheme.CARD);
            setForeground(StudioTheme.FG);
            return this;
        }
    }
}
