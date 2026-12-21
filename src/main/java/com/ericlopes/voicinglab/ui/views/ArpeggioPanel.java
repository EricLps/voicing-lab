package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ChordTone;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.Hand;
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
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.border.Border;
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
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Mode 6: Arpeggio patterns lab supporting continuous loop playback and live MIDI/QWERTY step training.
 */
@SuppressWarnings("serial")
public final class ArpeggioPanel extends JPanel implements ModeView {

    private static final int SRC_SINGLE = 0;
    private static final int SRC_PROG = 1;
    private static final int SRC_CUSTOM = 2;

    private static final int MIN_BPM = 50;
    private static final int MAX_BPM = 130;

    private static final Color BG_ACTIVE = StudioTheme.surfaceTint(StudioTheme.BG, StudioTheme.PRIMARY, 0.24f);
    private static final Color BG_DONE = StudioTheme.surfaceTint(StudioTheme.BG, StudioTheme.SUCCESS, 0.14f);
    private static final Border BORDER_ACTIVE = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(StudioTheme.PRIMARY, 2),
            BorderFactory.createEmptyBorder(10, 8, 10, 8)
    );
    private static final Border BORDER_DONE = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(StudioTheme.SUCCESS, 1),
            BorderFactory.createEmptyBorder(10, 8, 10, 8)
    );
    private static final Border BORDER_IDLE = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
            BorderFactory.createEmptyBorder(10, 8, 10, 8)
    );

    private record StepCellRef(JPanel panel, JLabel beatLbl, JLabel noteLbl, JLabel handLbl) {
    }

    private final AppController controller;
    private final PianoDockPanel pianoDock;

    // Header sub-component
    private final JPanel headerSub;
    private final JComboBox<PatternItem> patternCombo;

    // Top bar controls
    private final StudioComponents.SegmentedGroup modeGroup;
    private final JComboBox<String> sourceCombo;
    private final JComboBox<QualityItem> qualityCombo;
    private final JPanel loopControls;
    private final JButton playBtn;
    private final JSlider bpmSlider;
    private final JLabel bpmLabel;
    private final JPanel inputControls;
    private final JButton demoBtn;

    // Hero readout
    private final JLabel chordSymbolLabel;
    private final JLabel chordMetaLabel;
    private final JLabel barBadgeLabel;
    private final JLabel stepTitleLabel;
    private final JLabel stepDetailLabel;
    private final JLabel feedbackLabel;
    private final JLabel cyclesValueLabel;
    private final JLabel patternDescLabel;

    // Horizontal step strip
    private final JPanel stepStrip;
    private StepCellRef[] stepCellRefs = new StepCellRef[0];
    private int cachedPatternIndex = -1;

    // State
    private boolean inputMode;
    private boolean updatingUi;
    private int sourceIndex = SRC_SINGLE;
    private int singleRootOffset;
    private ChordQuality singleQuality = ChordQuality.MAJ9;
    private int patternIndex;
    private int bpm = 72;
    private int barIndex;
    private int stepIndex;
    private int cycles;
    private boolean loopRunning;
    private boolean demoRunning;

    private List<VoicedChord> currentBars = List.of();
    private Timer loopTimer;
    private Timer demoTimer;
    private int demoStepIndex;

    public ArpeggioPanel(AppController controller, PianoDockPanel pianoDock) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");

        setLayout(new BorderLayout(0, 14));
        setBackground(StudioTheme.CONTENT);
        setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        // --- Header sub-component ---
        headerSub = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        headerSub.setBackground(StudioTheme.SIDEBAR);
        patternCombo = new JComboBox<>(buildPatternItems());
        patternCombo.setFont(StudioTheme.FONT_UI_SM);
        patternCombo.setBackground(StudioTheme.CARD);
        patternCombo.setForeground(StudioTheme.FG);
        patternCombo.setFocusable(false);
        patternCombo.setRenderer(new MatteRenderer());
        patternCombo.setPreferredSize(new Dimension(210, 28));
        headerSub.add(patternCombo);

        // --- Top toolbar ---
        JPanel topBar = new JPanel(new BorderLayout(12, 8));
        topBar.setBackground(StudioTheme.CARD);
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        JPanel leftControls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftControls.setBackground(StudioTheme.CARD);

        modeGroup = StudioComponents.segmentedGroup(
                List.of("Loop (Ouvir)", "Treinar (Input)"),
                0,
                this::onModeToggle
        );
        leftControls.add(modeGroup);

        sourceCombo = new JComboBox<>(new String[]{"Acorde único", "Progressão (4x)", "Minha Progressão"});
        sourceCombo.setFont(StudioTheme.FONT_UI_SM);
        sourceCombo.setBackground(StudioTheme.BG);
        sourceCombo.setForeground(StudioTheme.FG);
        sourceCombo.setFocusable(false);
        sourceCombo.setRenderer(new MatteRenderer());
        leftControls.add(sourceCombo);

        qualityCombo = new JComboBox<>(buildQualityItems());
        qualityCombo.setFont(StudioTheme.FONT_UI_SM);
        qualityCombo.setBackground(StudioTheme.BG);
        qualityCombo.setForeground(StudioTheme.FG);
        qualityCombo.setFocusable(false);
        qualityCombo.setRenderer(new MatteRenderer());
        qualityCombo.setPreferredSize(new Dimension(112, 28));
        selectQualityInCombo(singleQuality);
        leftControls.add(qualityCombo);

        topBar.add(leftControls, BorderLayout.WEST);

        // Right controls: Loop OR Input
        JPanel rightWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightWrap.setBackground(StudioTheme.CARD);

        loopControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        loopControls.setBackground(StudioTheme.CARD);
        playBtn = StudioComponents.primaryButton("Play", StudioIcons.play(StudioTheme.PRIMARY_FG));
        playBtn.addActionListener(e -> toggleLoop());
        loopControls.add(playBtn);

        bpmSlider = new JSlider(MIN_BPM, MAX_BPM, bpm);
        bpmSlider.setPreferredSize(new Dimension(116, 24));
        bpmSlider.setBackground(StudioTheme.CARD);
        bpmSlider.setFocusable(false);
        loopControls.add(bpmSlider);

        bpmLabel = new JLabel(bpm + " BPM");
        bpmLabel.setFont(StudioTheme.FONT_MONO_BOLD);
        bpmLabel.setForeground(StudioTheme.FG);
        bpmLabel.setPreferredSize(new Dimension(62, 22));
        bpmLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        loopControls.add(bpmLabel);

        inputControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        inputControls.setBackground(StudioTheme.CARD);
        demoBtn = StudioComponents.studioButton("Demo", StudioIcons.play(StudioTheme.FG));
        demoBtn.addActionListener(e -> toggleDemo());
        JButton resetBtn = StudioComponents.studioButton("Reset", StudioIcons.reset(StudioTheme.MUTED));
        resetBtn.addActionListener(e -> onResetInput());
        inputControls.add(demoBtn);
        inputControls.add(resetBtn);

        rightWrap.add(loopControls);
        rightWrap.add(inputControls);
        topBar.add(rightWrap, BorderLayout.EAST);

        // --- Hero row ---
        JPanel heroCard = new JPanel(new GridBagLayout());
        heroCard.setBackground(StudioTheme.CARD);
        heroCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)
        ));

        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.BOTH;
        gc.gridy = 0;
        gc.weighty = 1.0;

        // Left: Chord + bar pill
        JPanel heroLeft = new JPanel();
        heroLeft.setBackground(StudioTheme.CARD);
        heroLeft.setLayout(new BoxLayout(heroLeft, BoxLayout.Y_AXIS));

        barBadgeLabel = new JLabel("Compasso 1/1");
        barBadgeLabel.setFont(StudioTheme.FONT_MONO_BOLD);
        barBadgeLabel.setForeground(StudioTheme.PRIMARY);
        barBadgeLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                BorderFactory.createEmptyBorder(2, 8, 2, 8)
        ));
        barBadgeLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        chordSymbolLabel = new JLabel();
        chordSymbolLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        chordMetaLabel = new JLabel(" ");
        chordMetaLabel.setFont(StudioTheme.FONT_UI_SM);
        chordMetaLabel.setForeground(StudioTheme.MUTED);
        chordMetaLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        heroLeft.add(barBadgeLabel);
        heroLeft.add(Box.createVerticalStrut(8));
        heroLeft.add(chordSymbolLabel);
        heroLeft.add(Box.createVerticalStrut(4));
        heroLeft.add(chordMetaLabel);

        gc.gridx = 0;
        gc.weightx = 0.36;
        gc.insets = new Insets(0, 0, 0, 16);
        heroCard.add(heroLeft, gc);

        // Center: Current / target step
        JPanel heroCenter = new JPanel();
        heroCenter.setBackground(StudioTheme.BG);
        heroCenter.setLayout(new BoxLayout(heroCenter, BoxLayout.Y_AXIS));
        heroCenter.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)
        ));

        stepTitleLabel = new JLabel("Nota atual");
        stepTitleLabel.setFont(StudioTheme.FONT_UI_SM);
        stepTitleLabel.setForeground(StudioTheme.MUTED);
        stepTitleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        stepDetailLabel = new JLabel("--");
        stepDetailLabel.setFont(StudioTheme.FONT_CHORD_MD);
        stepDetailLabel.setForeground(StudioTheme.FG);
        stepDetailLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        feedbackLabel = new JLabel(" ");
        feedbackLabel.setFont(StudioTheme.FONT_UI_SM);
        feedbackLabel.setForeground(StudioTheme.MUTED);
        feedbackLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        heroCenter.add(stepTitleLabel);
        heroCenter.add(Box.createVerticalStrut(6));
        heroCenter.add(stepDetailLabel);
        heroCenter.add(Box.createVerticalStrut(6));
        heroCenter.add(feedbackLabel);

        gc.gridx = 1;
        gc.weightx = 0.44;
        gc.insets = new Insets(0, 0, 0, 16);
        heroCard.add(heroCenter, gc);

        // Right: Cycles + pattern note
        JPanel heroRight = new JPanel();
        heroRight.setBackground(StudioTheme.CARD);
        heroRight.setLayout(new BoxLayout(heroRight, BoxLayout.Y_AXIS));

        JLabel cyclesTitle = new JLabel("CICLOS");
        cyclesTitle.setFont(StudioTheme.FONT_UI_SM);
        cyclesTitle.setForeground(StudioTheme.MUTED);
        cyclesTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        cyclesValueLabel = new JLabel("0");
        cyclesValueLabel.setFont(StudioTheme.FONT_CHORD_LG);
        cyclesValueLabel.setForeground(StudioTheme.FG);
        cyclesValueLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        patternDescLabel = new JLabel();
        patternDescLabel.setFont(StudioTheme.FONT_UI_SM);
        patternDescLabel.setForeground(StudioTheme.MUTED);
        patternDescLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        heroRight.add(cyclesTitle);
        heroRight.add(Box.createVerticalStrut(4));
        heroRight.add(cyclesValueLabel);
        heroRight.add(Box.createVerticalStrut(8));
        heroRight.add(patternDescLabel);

        gc.gridx = 2;
        gc.weightx = 0.20;
        gc.insets = new Insets(0, 0, 0, 0);
        heroCard.add(heroRight, gc);

        // --- Step strip ---
        JPanel stripCard = new JPanel(new BorderLayout(0, 8));
        stripCard.setBackground(StudioTheme.CARD);
        stripCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(12, 14, 14, 14)
        ));

        JLabel stripHeader = new JLabel("Sequência do Compasso (clique em qualquer passo para ouvir)");
        stripHeader.setFont(StudioTheme.FONT_UI_SM);
        stripHeader.setForeground(StudioTheme.MUTED);
        stripCard.add(stripHeader, BorderLayout.NORTH);

        stepStrip = new JPanel();
        stepStrip.setBackground(StudioTheme.CARD);
        stripCard.add(stepStrip, BorderLayout.CENTER);

        // Main vertical assembly
        JPanel stack = new JPanel(new BorderLayout(0, 14));
        stack.setBackground(StudioTheme.CONTENT);
        stack.add(heroCard, BorderLayout.NORTH);
        stack.add(stripCard, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 0));
        center.setBackground(StudioTheme.CONTENT);
        center.add(stack, BorderLayout.NORTH);

        add(topBar, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);

        // Wire listeners now that all final fields are initialized.
        patternCombo.addActionListener(e -> {
            if (!updatingUi && patternCombo.getSelectedIndex() >= 0) {
                patternIndex = patternCombo.getSelectedIndex();
                CurriculumCatalog.ArpeggioPattern p = currentPattern();
                bpm = clampBpm(p.bpm());
                updatingUi = true;
                bpmSlider.setValue(bpm);
                bpmLabel.setText(bpm + " BPM");
                updatingUi = false;
                stepIndex = 0;
                updateLoopTimerDelay();
                renderAll();
            }
        });
        sourceCombo.addActionListener(e -> {
            if (!updatingUi) {
                sourceIndex = sourceCombo.getSelectedIndex();
                barIndex = 0;
                stepIndex = 0;
                cycles = 0;
                qualityCombo.setVisible(sourceIndex == SRC_SINGLE);
                rebuildBars();
                renderAll();
            }
        });
        qualityCombo.addActionListener(e -> {
            if (!updatingUi && qualityCombo.getSelectedItem() instanceof QualityItem item) {
                singleQuality = item.quality();
                barIndex = 0;
                stepIndex = 0;
                rebuildBars();
                renderAll();
            }
        });
        bpmSlider.addChangeListener(e -> {
            bpm = bpmSlider.getValue();
            bpmLabel.setText(bpm + " BPM");
            updateLoopTimerDelay();
        });

        bpm = clampBpm(currentPattern().bpm());
        bpmSlider.setValue(bpm);
        bpmLabel.setText(bpm + " BPM");
        updateModeVisibility();
        rebuildBars();
        renderAll();
    }

    private void onModeToggle(int idx) {
        inputMode = (idx == 1);
        stopPlaybackTimers();
        stepIndex = 0;
        feedbackLabel.setText(" ");
        updateModeVisibility();
        renderAll();
    }

    private void onResetInput() {
        stopPlaybackTimers();
        barIndex = 0;
        stepIndex = 0;
        cycles = 0;
        feedbackLabel.setText("Pronto para começar.");
        feedbackLabel.setForeground(StudioTheme.MUTED);
        renderAll();
    }

    public void loadSingleChord(int rootOffset, ChordQuality quality) {
        stopPlaybackTimers();
        this.singleRootOffset = NoteName.wrapPc(rootOffset);
        this.singleQuality = quality == null ? ChordQuality.MAJ9 : quality;
        this.sourceIndex = SRC_SINGLE;
        this.barIndex = 0;
        this.stepIndex = 0;
        this.cycles = 0;

        CurriculumCatalog.ArpeggioPattern suggested = CurriculumCatalog.suggestArpPatternForBuilder(this.singleQuality);
        int idx = CurriculumCatalog.arpeggioPatterns().indexOf(suggested);
        if (idx >= 0) {
            this.patternIndex = idx;
            this.bpm = clampBpm(suggested.bpm());
        }

        updatingUi = true;
        try {
            sourceCombo.setSelectedIndex(SRC_SINGLE);
            qualityCombo.setVisible(true);
            selectQualityInCombo(this.singleQuality);
            patternCombo.setSelectedIndex(this.patternIndex);
            bpmSlider.setValue(this.bpm);
            bpmLabel.setText(this.bpm + " BPM");
        } finally {
            updatingUi = false;
        }
        rebuildBars();
        renderAll();
    }

    public void loadCustomSource() {
        stopPlaybackTimers();
        this.sourceIndex = SRC_CUSTOM;
        this.barIndex = 0;
        this.stepIndex = 0;
        this.cycles = 0;

        updatingUi = true;
        try {
            sourceCombo.setSelectedIndex(SRC_CUSTOM);
            qualityCombo.setVisible(false);
        } finally {
            updatingUi = false;
        }
        rebuildBars();
        renderAll();
    }

    @Override
    public JComponent getHeaderSubComponent() {
        return headerSub;
    }

    @Override
    public void refresh() {
        rebuildBars();
        renderAll();
    }

    @Override
    public void onModeShown() {
        rebuildBars();
        renderAll();
    }

    @Override
    public void onModeHidden() {
        stopPlaybackTimers();
    }

    @Override
    public void onMidiNoteOn(int midi, int velocity) {
        if (!inputMode || currentBars.isEmpty()) {
            return;
        }
        if (demoRunning) {
            stopDemoTimer();
        }
        VoicedChord chord = currentBar();
        List<CurriculumCatalog.ArpStep> steps = currentPattern().steps();
        if (steps.isEmpty()) {
            return;
        }
        int safeStep = Math.max(0, Math.min(steps.size() - 1, stepIndex));
        CurriculumCatalog.ArpStep expectedStep = steps.get(safeStep);
        ChordTone expectedTone = resolveTone(chord, expectedStep);

        boolean match = (midi == expectedTone.midi())
                || (NoteName.wrapPc(midi) == NoteName.wrapPc(expectedTone.midi()));
        if (match) {
            controller.playNote(expectedTone.midi(), 0.75);
            feedbackLabel.setText("Correto: " + expectedTone.fullName() + " (" + handLabel(expectedStep.hand()) + ")");
            feedbackLabel.setForeground(StudioTheme.SUCCESS);
            advanceStep(false);
        } else {
            controller.playNote(midi, 0.35);
            String played = NoteName.midiToLabel(midi, controller.getAccidentalMode());
            feedbackLabel.setText("Tocada: " + played + "  ·  Esperada: " + expectedTone.fullName());
            feedbackLabel.setForeground(StudioTheme.ERROR);
        }
    }

    private void toggleLoop() {
        if (loopRunning) {
            stopLoopTimer();
        } else {
            stopDemoTimer();
            loopRunning = true;
            playBtn.setText("Pausar");
            playBtn.setIcon(StudioIcons.pause(StudioTheme.PRIMARY_FG));
            playCurrentStepAudio();
            renderAll();
            loopTimer = new Timer(computeStepDelayMs(), e -> {
                if (!loopRunning || !isShowing()) {
                    stopLoopTimer();
                    return;
                }
                advanceStep(true);
            });
            loopTimer.setRepeats(true);
            loopTimer.start();
        }
    }

    private void stopLoopTimer() {
        loopRunning = false;
        if (loopTimer != null) {
            loopTimer.stop();
            loopTimer = null;
        }
        playBtn.setText("Play");
        playBtn.setIcon(StudioIcons.play(StudioTheme.PRIMARY_FG));
    }

    private void toggleDemo() {
        if (demoRunning) {
            stopDemoTimer();
            renderAll();
            return;
        }
        stopLoopTimer();
        List<CurriculumCatalog.ArpStep> steps = currentPattern().steps();
        if (steps.isEmpty() || currentBars.isEmpty()) {
            return;
        }
        demoRunning = true;
        demoStepIndex = 0;
        demoBtn.setText("Parar");
        demoBtn.setIcon(StudioIcons.pause(StudioTheme.FG));
        playDemoTick();
        demoTimer = new Timer(computeStepDelayMs(), e -> {
            if (!demoRunning || !isShowing()) {
                stopDemoTimer();
                return;
            }
            demoStepIndex++;
            if (demoStepIndex >= steps.size()) {
                stopDemoTimer();
                renderAll();
                return;
            }
            playDemoTick();
        });
        demoTimer.setRepeats(true);
        demoTimer.start();
    }

    private void playDemoTick() {
        List<CurriculumCatalog.ArpStep> steps = currentPattern().steps();
        if (demoStepIndex < 0 || demoStepIndex >= steps.size()) {
            return;
        }
        VoicedChord chord = currentBar();
        CurriculumCatalog.ArpStep step = steps.get(demoStepIndex);
        ChordTone tone = resolveTone(chord, step);
        controller.playNote(tone.midi(), Math.max(0.28, computeStepDelayMs() / 1000.0 * 1.4));
        updatePianoDockFor(chord, tone.midi(), "Demo · " + chord.symbol() + " · " + tone.fullName());
        highlightStepStrip(chord, steps, demoStepIndex);
    }

    private void stopDemoTimer() {
        demoRunning = false;
        if (demoTimer != null) {
            demoTimer.stop();
            demoTimer = null;
        }
        demoBtn.setText("Demo");
        demoBtn.setIcon(StudioIcons.play(StudioTheme.FG));
    }

    private void stopPlaybackTimers() {
        stopLoopTimer();
        stopDemoTimer();
    }

    private void updateLoopTimerDelay() {
        if (loopTimer != null && loopTimer.isRunning()) {
            loopTimer.setDelay(computeStepDelayMs());
        }
    }

    private int computeStepDelayMs() {
        // Eighth-note subdivision per step.
        return Math.max(160, Math.round(30_000.0f / clampBpm(bpm)));
    }

    private void advanceStep(boolean playAudio) {
        List<CurriculumCatalog.ArpStep> steps = currentPattern().steps();
        if (steps.isEmpty() || currentBars.isEmpty()) {
            return;
        }
        stepIndex++;
        if (stepIndex >= steps.size()) {
            stepIndex = 0;
            barIndex++;
            if (barIndex >= currentBars.size()) {
                barIndex = 0;
                cycles++;
                if (inputMode) {
                    controller.playSuccessChime();
                }
            }
        }
        if (playAudio) {
            playCurrentStepAudio();
        }
        renderAll();
    }

    private void playCurrentStepAudio() {
        List<CurriculumCatalog.ArpStep> steps = currentPattern().steps();
        if (steps.isEmpty() || currentBars.isEmpty()) {
            return;
        }
        VoicedChord chord = currentBar();
        CurriculumCatalog.ArpStep step = steps.get(Math.max(0, Math.min(steps.size() - 1, stepIndex)));
        ChordTone tone = resolveTone(chord, step);
        double durSec = Math.max(0.28, (computeStepDelayMs() * Math.max(1, step.durationUnits())) / 1000.0 * 0.95);
        controller.playNote(tone.midi(), durSec);
    }

    private void updateModeVisibility() {
        loopControls.setVisible(!inputMode);
        inputControls.setVisible(inputMode);
        stepTitleLabel.setText(inputMode ? "Toque agora" : "Nota atual");
    }

    private void rebuildBars() {
        int keyPc = controller.getKeyPc();
        AccidentalMode acc = controller.getAccidentalMode();
        var not = controller.getNotationStyle();

        List<VoicedChord> bars = new ArrayList<>();
        if (sourceIndex == SRC_SINGLE) {
            int root = NoteName.wrapPc(keyPc + singleRootOffset);
            bars.add(VoicingEngine.applyVoicing(root, singleQuality, VoicingStyle.ABERTO, acc, not, "", null));
        } else if (sourceIndex == SRC_PROG) {
            CurriculumCatalog.Progression prog = CurriculumCatalog.progressions().get(0);
            for (CurriculumCatalog.ProgChord pc : prog.chords()) {
                int root = NoteName.wrapPc(keyPc + pc.degreeOffset());
                bars.add(VoicingEngine.applyVoicing(root, pc.quality(), VoicingStyle.ABERTO, acc, not, pc.roman(), null));
            }
        } else {
            List<SavedChordEntry> custom = controller.getCustomMetroChords();
            for (SavedChordEntry entry : custom) {
                ChordQuality q = ChordQuality.fromKey(entry.getQualityKey()).orElse(ChordQuality.MAJ9);
                VoicingStyle vs = parseVoicingStyle(entry.getVoicingName());
                int root = NoteName.wrapPc(keyPc + entry.getOffset());
                bars.add(VoicingEngine.applyVoicing(root, q, vs, acc, not, "", null));
            }
            if (bars.isEmpty()) {
                bars.add(VoicingEngine.applyVoicing(keyPc, ChordQuality.MAJ9, VoicingStyle.ABERTO, acc, not, "I", null));
            }
        }

        currentBars = List.copyOf(bars);
        if (barIndex >= currentBars.size()) {
            barIndex = 0;
        }
        List<CurriculumCatalog.ArpStep> steps = currentPattern().steps();
        if (stepIndex >= steps.size()) {
            stepIndex = 0;
        }
    }

    private void renderAll() {
        if (currentBars.isEmpty()) {
            rebuildBars();
        }
        VoicedChord chord = currentBar();
        CurriculumCatalog.ArpeggioPattern pattern = currentPattern();
        List<CurriculumCatalog.ArpStep> steps = pattern.steps();
        int safeStep = Math.max(0, Math.min(steps.size() - 1, stepIndex));
        CurriculumCatalog.ArpStep activeStep = steps.get(safeStep);
        ChordTone activeTone = resolveTone(chord, activeStep);

        barBadgeLabel.setText("Compasso " + (barIndex + 1) + "/" + currentBars.size());
        chordSymbolLabel.setText(StudioComponents.formatChordHtml(chord.symbol(), 36));
        chordMetaLabel.setText(chord.formula() + "  ·  " + chord.handTrick());

        stepDetailLabel.setText(activeTone.fullName() + "  ·  " + handLabel(activeStep.hand()) + "  ·  Dedo " + activeStep.finger());
        cyclesValueLabel.setText(String.valueOf(cycles));
        patternDescLabel.setText("<html><body style='width:200px'>" + StudioComponents.escapeHtml(pattern.desc()) + "</body></html>");

        highlightStepStrip(chord, steps, safeStep);
        updatePianoDockFor(chord, activeTone.midi(),
                chord.symbol() + "  ·  " + activeTone.fullName() + " (" + handLabel(activeStep.hand()) + " · D" + activeStep.finger() + ")");
    }

    private void highlightStepStrip(VoicedChord chord, List<CurriculumCatalog.ArpStep> steps, int activeIdx) {
        if (stepCellRefs.length != steps.size() || cachedPatternIndex != patternIndex) {
            rebuildStepStrip(steps.size());
        }

        for (int i = 0; i < steps.size(); i++) {
            StepCellRef ref = stepCellRefs[i];
            CurriculumCatalog.ArpStep step = steps.get(i);
            ChordTone tone = resolveTone(chord, step);
            boolean active = (i == activeIdx);
            boolean done = (i < activeIdx);

            Color bg = active ? BG_ACTIVE : (done ? BG_DONE : StudioTheme.BG);
            Border border = active ? BORDER_ACTIVE : (done ? BORDER_DONE : BORDER_IDLE);
            Color beatColor = active ? StudioTheme.PRIMARY : (done ? StudioTheme.SUCCESS : StudioTheme.MUTED);
            Color handColor = step.hand() == Hand.LH ? StudioTheme.PRIMARY : StudioTheme.CHART3;

            JPanel cell = ref.panel();
            if (!bg.equals(cell.getBackground())) {
                cell.setBackground(bg);
            }
            if (cell.getBorder() != border) {
                cell.setBorder(border);
            }

            String beatText = formatBeatLabel(step.beatOffset());
            if (!beatText.equals(ref.beatLbl().getText())) {
                ref.beatLbl().setText(beatText);
            }
            if (!beatColor.equals(ref.beatLbl().getForeground())) {
                ref.beatLbl().setForeground(beatColor);
            }

            String noteText = tone.fullName();
            if (!noteText.equals(ref.noteLbl().getText())) {
                ref.noteLbl().setText(noteText);
            }

            String handText = step.hand().name() + " · D" + step.finger();
            if (!handText.equals(ref.handLbl().getText())) {
                ref.handLbl().setText(handText);
            }
            if (!handColor.equals(ref.handLbl().getForeground())) {
                ref.handLbl().setForeground(handColor);
            }
        }
    }

    private void rebuildStepStrip(int count) {
        stepStrip.removeAll();
        stepStrip.setLayout(new GridLayout(1, Math.max(1, count), 8, 0));
        stepStrip.setPreferredSize(new Dimension(0, 118));
        StepCellRef[] refs = new StepCellRef[count];

        for (int i = 0; i < count; i++) {
            final int idx = i;
            JPanel cell = new JPanel();
            cell.setLayout(new BoxLayout(cell, BoxLayout.Y_AXIS));
            cell.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            cell.setBackground(StudioTheme.BG);
            cell.setBorder(BORDER_IDLE);

            JLabel beatLbl = new JLabel("", SwingConstants.CENTER);
            beatLbl.setFont(StudioTheme.FONT_MONO_BOLD);
            beatLbl.setForeground(StudioTheme.MUTED);
            beatLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

            JLabel noteLbl = new JLabel("", SwingConstants.CENTER);
            noteLbl.setFont(StudioTheme.FONT_CHORD_SM);
            noteLbl.setForeground(StudioTheme.FG);
            noteLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

            JLabel handLbl = new JLabel("", SwingConstants.CENTER);
            handLbl.setFont(StudioTheme.FONT_MONO);
            handLbl.setForeground(StudioTheme.PRIMARY);
            handLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

            cell.add(Box.createVerticalGlue());
            cell.add(beatLbl);
            cell.add(Box.createVerticalStrut(6));
            cell.add(noteLbl);
            cell.add(Box.createVerticalStrut(4));
            cell.add(handLbl);
            cell.add(Box.createVerticalGlue());

            cell.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    List<CurriculumCatalog.ArpStep> currentSteps = currentPattern().steps();
                    if (currentBars.isEmpty() || idx < 0 || idx >= currentSteps.size()) {
                        return;
                    }
                    stepIndex = idx;
                    ChordTone clickedTone = resolveTone(currentBar(), currentSteps.get(idx));
                    controller.playNote(clickedTone.midi(), 0.9);
                    renderAll();
                }
            });

            refs[i] = new StepCellRef(cell, beatLbl, noteLbl, handLbl);
            stepStrip.add(cell);
        }

        stepCellRefs = refs;
        cachedPatternIndex = patternIndex;
        stepStrip.revalidate();
        stepStrip.repaint();
    }

    private void updatePianoDockFor(VoicedChord chord, int activeMidi, String readout) {
        Map<Integer, PianoDockPanel.KeyColor> colors = new HashMap<>(chord.tones().size() * 2);
        for (ChordTone tone : chord.tones()) {
            Color c = tone.hand() == Hand.LH ? StudioTheme.PRIMARY : StudioTheme.CHART3;
            colors.put(tone.midi(), new PianoDockPanel.KeyColor(c));
        }
        Set<Integer> glow = activeMidi >= 0 ? Set.of(activeMidi) : Collections.emptySet();
        pianoDock.setState(chord, readout, "arp", colors, Collections.emptySet(), glow, controller.isShowPianoQwerty());
    }

    private VoicedChord currentBar() {
        return currentBars.get(Math.max(0, Math.min(currentBars.size() - 1, barIndex)));
    }

    private CurriculumCatalog.ArpeggioPattern currentPattern() {
        List<CurriculumCatalog.ArpeggioPattern> list = CurriculumCatalog.arpeggioPatterns();
        return list.get(Math.max(0, Math.min(list.size() - 1, patternIndex)));
    }

    private static ChordTone resolveTone(VoicedChord chord, CurriculumCatalog.ArpStep step) {
        List<ChordTone> tones = chord.tones();
        int idx = Math.max(0, Math.min(tones.size() - 1, step.toneIndex()));
        return tones.get(idx);
    }

    private static String handLabel(Hand hand) {
        return hand == Hand.LH ? "Mão Esq" : "Mão Dir";
    }

    private static String formatBeatLabel(double beatOffset) {
        int whole = (int) Math.floor(beatOffset) + 1;
        double frac = beatOffset - Math.floor(beatOffset);
        if (Math.abs(frac) < 0.05) {
            return String.valueOf(whole);
        }
        if (Math.abs(frac - 0.5) < 0.08) {
            return "e";
        }
        if (Math.abs(frac - 0.25) < 0.08) {
            return whole + "e";
        }
        return "a";
    }

    private static int clampBpm(int value) {
        return Math.max(MIN_BPM, Math.min(MAX_BPM, value));
    }

    private static VoicingStyle parseVoicingStyle(String name) {
        if (name == null || name.isBlank()) {
            return VoicingStyle.ABERTO;
        }
        for (VoicingStyle vs : VoicingStyle.values()) {
            if (vs.name().equalsIgnoreCase(name.trim())) {
                return vs;
            }
        }
        return VoicingStyle.ABERTO;
    }

    private static PatternItem[] buildPatternItems() {
        List<CurriculumCatalog.ArpeggioPattern> list = CurriculumCatalog.arpeggioPatterns();
        PatternItem[] items = new PatternItem[list.size()];
        for (int i = 0; i < list.size(); i++) {
            CurriculumCatalog.ArpeggioPattern p = list.get(i);
            String num = String.format(Locale.ROOT, "%02d", i + 1);
            items[i] = new PatternItem(num + " · " + p.name());
        }
        return items;
    }

    private static QualityItem[] buildQualityItems() {
        ChordQuality[] values = ChordQuality.values();
        QualityItem[] items = new QualityItem[values.length];
        for (int i = 0; i < values.length; i++) {
            items[i] = new QualityItem(values[i]);
        }
        return items;
    }

    private void selectQualityInCombo(ChordQuality quality) {
        for (int i = 0; i < qualityCombo.getItemCount(); i++) {
            QualityItem item = qualityCombo.getItemAt(i);
            if (item != null && item.quality() == quality) {
                qualityCombo.setSelectedIndex(i);
                return;
            }
        }
    }

    private record PatternItem(String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record QualityItem(ChordQuality quality) {
        @Override
        public String toString() {
            String suffix = quality.suffix(com.ericlopes.voicinglab.theory.NotationStyle.BR);
            return suffix.isEmpty() ? "Maior (tríade)" : suffix;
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
