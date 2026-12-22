package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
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
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.border.Border;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Mode 10: Guided 5-minute voicing workout with warm-up and progressive BPM acceleration.
 */
@SuppressWarnings("serial")
public final class WorkoutPanel extends JPanel implements ModeView {

    private static final int TOTAL_SECONDS = 300;
    private static final int PHASE2_START_REMAINING = 180;
    private static final int MAX_WORKOUT_BPM = 160;
    private static final Font FONT_TIMER_HERO = StudioTheme.FONT_MONO_BOLD.deriveFont(46.0f);

    private static final Color BG_CARD_ACTIVE = StudioTheme.surfaceTint(StudioTheme.CARD, StudioTheme.PRIMARY, 0.18f);
    private static final Border BORDER_CARD_ACTIVE = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(StudioTheme.PRIMARY, 2),
            BorderFactory.createEmptyBorder(16, 16, 16, 16)
    );
    private static final Border BORDER_CARD_IDLE = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
            BorderFactory.createEmptyBorder(16, 16, 16, 16)
    );
    private static final Border BORDER_DOT_ON = BorderFactory.createLineBorder(StudioTheme.FG, 1);
    private static final Border BORDER_DOT_OFF = BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1);
    private static final Border BORDER_PHASE_PRIMARY = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(StudioTheme.PRIMARY, 1),
            BorderFactory.createEmptyBorder(3, 10, 3, 10)
    );
    private static final Border BORDER_PHASE_WARNING = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(StudioTheme.WARNING, 1),
            BorderFactory.createEmptyBorder(3, 10, 3, 10)
    );

    private record WorkoutCardRef(
            JPanel card,
            JLabel romanLbl,
            JLabel symLbl,
            JLabel formulaLbl,
            JLabel trickLbl,
            JPanel[] beatDots
    ) {
    }

    private final AppController controller;
    private final PianoDockPanel pianoDock;

    private final JPanel headerSub;
    private final JComboBox<ProgressionItem> progCombo;

    private final JLabel timerLabel;
    private final JLabel phaseBadge;
    private final JLabel bpmLabel;
    private final JButton startBtn;
    private final FlatProgressBar progressBar;
    private final JPanel chordGrid;
    private final JLabel loopsLabel;
    private final JLabel completedLabel;

    private int progIndex;
    private int remainingSeconds = TOTAL_SECONDS;
    private int currentBpm = 76;
    private int currentBarIndex;
    private int currentBeat;
    private int loops;
    private boolean phase2;
    private boolean running;
    private boolean updatingUi;
    private int phase2LoopsSinceBump;

    private List<VoicedChord> currentBars = List.of();
    private WorkoutCardRef[] cardRefs = new WorkoutCardRef[0];
    private int cachedProgIndex = -1;
    private int cachedKeyPc = -1;
    private AccidentalMode cachedAcc;
    private NotationStyle cachedNotation;
    private Timer beatTimer;
    private Timer clockTimer;

    public WorkoutPanel(AppController controller, PianoDockPanel pianoDock) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");

        setLayout(new BorderLayout(0, 14));
        setBackground(StudioTheme.CONTENT);
        setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        // --- Header sub-component ---
        headerSub = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        headerSub.setBackground(StudioTheme.SIDEBAR);
        progCombo = new JComboBox<>(buildProgressionItems());
        progCombo.setFont(StudioTheme.FONT_UI_SM);
        progCombo.setBackground(StudioTheme.CARD);
        progCombo.setForeground(StudioTheme.FG);
        progCombo.setFocusable(false);
        progCombo.setRenderer(new MatteRenderer());
        progCombo.setPreferredSize(new Dimension(210, 28));
        progCombo.addActionListener(e -> {
            if (!updatingUi && progCombo.getSelectedIndex() >= 0) {
                progIndex = progCombo.getSelectedIndex();
                resetWorkout();
            }
        });
        headerSub.add(progCombo);

        // --- Hero timer card ---
        JPanel heroCard = new JPanel(new BorderLayout(16, 14));
        heroCard.setBackground(StudioTheme.CARD);
        heroCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(20, 22, 18, 22)
        ));

        JPanel heroLeft = new JPanel();
        heroLeft.setBackground(StudioTheme.CARD);
        heroLeft.setLayout(new BoxLayout(heroLeft, BoxLayout.Y_AXIS));

        phaseBadge = new JLabel("Fase 1/2 · Aquecimento");
        phaseBadge.setFont(StudioTheme.FONT_MONO_BOLD);
        phaseBadge.setForeground(StudioTheme.PRIMARY);
        phaseBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.PRIMARY, 1),
                BorderFactory.createEmptyBorder(3, 10, 3, 10)
        ));
        phaseBadge.setAlignmentX(Component.LEFT_ALIGNMENT);

        timerLabel = new JLabel("05:00");
        timerLabel.setFont(FONT_TIMER_HERO);
        timerLabel.setForeground(StudioTheme.FG);
        timerLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        heroLeft.add(phaseBadge);
        heroLeft.add(Box.createVerticalStrut(10));
        heroLeft.add(timerLabel);

        JPanel heroRight = new JPanel();
        heroRight.setBackground(StudioTheme.CARD);
        heroRight.setLayout(new BoxLayout(heroRight, BoxLayout.Y_AXIS));

        bpmLabel = new JLabel("76 BPM");
        bpmLabel.setFont(StudioTheme.FONT_CHORD_LG);
        bpmLabel.setForeground(StudioTheme.FG);
        bpmLabel.setAlignmentX(Component.RIGHT_ALIGNMENT);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnRow.setBackground(StudioTheme.CARD);

        startBtn = StudioComponents.primaryButton("Iniciar", StudioIcons.play(StudioTheme.PRIMARY_FG));
        startBtn.addActionListener(e -> toggleRun());
        JButton phase2Btn = StudioComponents.studioButton("Fase 2", StudioIcons.arrowUR(StudioTheme.WARNING));
        phase2Btn.addActionListener(e -> jumpToPhase2());
        JButton resetBtn = StudioComponents.studioButton("Reset", StudioIcons.reset(StudioTheme.MUTED));
        resetBtn.addActionListener(e -> resetWorkout());

        btnRow.add(startBtn);
        btnRow.add(phase2Btn);
        btnRow.add(resetBtn);
        btnRow.setAlignmentX(Component.RIGHT_ALIGNMENT);

        heroRight.add(bpmLabel);
        heroRight.add(Box.createVerticalStrut(14));
        heroRight.add(btnRow);

        progressBar = new FlatProgressBar();
        progressBar.setPreferredSize(new Dimension(0, 6));

        heroCard.add(heroLeft, BorderLayout.WEST);
        heroCard.add(heroRight, BorderLayout.EAST);
        heroCard.add(progressBar, BorderLayout.SOUTH);

        // --- 4-col chord grid ---
        chordGrid = new JPanel(new GridLayout(1, 4, 12, 0));
        chordGrid.setBackground(StudioTheme.CONTENT);

        // --- Footer stats ---
        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setBackground(StudioTheme.CARD);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)
        ));

        loopsLabel = new JLabel("Voltas: 0");
        loopsLabel.setFont(StudioTheme.FONT_MONO_BOLD);
        loopsLabel.setForeground(StudioTheme.FG);

        completedLabel = new JLabel("Sessões concluídas: " + controller.getCompletedWorkouts());
        completedLabel.setFont(StudioTheme.FONT_MONO_BOLD);
        completedLabel.setForeground(StudioTheme.SUCCESS);

        footer.add(loopsLabel, BorderLayout.WEST);
        footer.add(completedLabel, BorderLayout.EAST);

        add(heroCard, BorderLayout.NORTH);
        add(chordGrid, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        currentBpm = currentProgression().bpm();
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
        pauseTimers();
    }

    private void toggleRun() {
        if (running) {
            pauseTimers();
            renderAll();
            return;
        }
        if (remainingSeconds <= 0) {
            resetWorkout();
        }
        running = true;
        startBtn.setText("Pausar");
        startBtn.setIcon(StudioIcons.pause(StudioTheme.PRIMARY_FG));
        onBeatTick();

        beatTimer = new Timer(computeBeatDelayMs(), e -> {
            if (!running || !isShowing()) {
                pauseTimers();
                return;
            }
            advanceBeatAndTick();
        });
        beatTimer.setRepeats(true);
        beatTimer.start();

        clockTimer = new Timer(1000, e -> {
            if (!running || !isShowing()) {
                pauseTimers();
                return;
            }
            tickClock();
        });
        clockTimer.setRepeats(true);
        clockTimer.start();
    }

    private void pauseTimers() {
        running = false;
        if (beatTimer != null) {
            beatTimer.stop();
            beatTimer = null;
        }
        if (clockTimer != null) {
            clockTimer.stop();
            clockTimer = null;
        }
        startBtn.setText("Iniciar");
        startBtn.setIcon(StudioIcons.play(StudioTheme.PRIMARY_FG));
    }

    private void jumpToPhase2() {
        phase2 = true;
        phase2LoopsSinceBump = 0;
        if (remainingSeconds > PHASE2_START_REMAINING) {
            remainingSeconds = PHASE2_START_REMAINING;
        }
        controller.showToast("Fase 2 iniciada: +5 BPM a cada 2 voltas.");
        renderAll();
    }

    private void resetWorkout() {
        pauseTimers();
        remainingSeconds = TOTAL_SECONDS;
        currentBpm = currentProgression().bpm();
        currentBarIndex = 0;
        currentBeat = 0;
        loops = 0;
        phase2 = false;
        phase2LoopsSinceBump = 0;
        rebuildBars();
        renderAll();
    }

    private void tickClock() {
        remainingSeconds = Math.max(0, remainingSeconds - 1);
        if (!phase2 && remainingSeconds <= PHASE2_START_REMAINING) {
            phase2 = true;
            phase2LoopsSinceBump = 0;
            controller.showToast("Fase 2: +5 BPM a cada 2 voltas!");
        }
        if (remainingSeconds == 0) {
            pauseTimers();
            controller.playSuccessChime();
            int nextCount = controller.getCompletedWorkouts() + 1;
            controller.setCompletedWorkouts(nextCount);
            controller.showToast("Treino concluído! Total: " + nextCount);
        }
        renderHeaderAndProgress();
    }

    private void advanceBeatAndTick() {
        CurriculumCatalog.Progression prog = currentProgression();
        int beatsInBar = prog.chords().get(Math.max(0, Math.min(prog.chords().size() - 1, currentBarIndex))).beats();
        currentBeat++;
        if (currentBeat >= beatsInBar) {
            currentBeat = 0;
            currentBarIndex++;
            if (currentBarIndex >= currentBars.size()) {
                currentBarIndex = 0;
                loops++;
                if (phase2) {
                    phase2LoopsSinceBump++;
                    if (phase2LoopsSinceBump >= 2) {
                        phase2LoopsSinceBump = 0;
                        int bumped = Math.min(MAX_WORKOUT_BPM, currentBpm + 5);
                        if (bumped != currentBpm) {
                            currentBpm = bumped;
                            if (beatTimer != null) {
                                beatTimer.setDelay(computeBeatDelayMs());
                            }
                            controller.showToast("Andamento aumentado: " + currentBpm + " BPM");
                        }
                    }
                }
            }
        }
        onBeatTick();
    }

    private void onBeatTick() {
        boolean downbeat = (currentBeat == 0);
        controller.playClick(downbeat);
        VoicedChord active = currentBars.get(Math.max(0, Math.min(currentBars.size() - 1, currentBarIndex)));
        if (downbeat) {
            double durSec = Math.max(0.5, (computeBeatDelayMs() * 3.2) / 1000.0);
            controller.playChordMidis(active.midiNotes(), durSec, controller.isArpeggio());
        }
        renderAll();
    }

    private int computeBeatDelayMs() {
        return Math.max(250, Math.round(60_000.0f / Math.max(40, Math.min(MAX_WORKOUT_BPM, currentBpm))));
    }

    private void rebuildBars() {
        CurriculumCatalog.Progression prog = currentProgression();
        int keyPc = controller.getKeyPc();
        var acc = controller.getAccidentalMode();
        var not = controller.getNotationStyle();
        List<VoicedChord> list = new ArrayList<>(prog.chords().size());
        for (CurriculumCatalog.ProgChord pc : prog.chords()) {
            list.add(VoicingEngine.applyVoicing(
                    NoteName.wrapPc(keyPc + pc.degreeOffset()),
                    pc.quality(),
                    VoicingStyle.ABERTO,
                    acc,
                    not,
                    pc.roman(),
                    null
            ));
        }
        currentBars = List.copyOf(list);
        if (currentBarIndex >= currentBars.size()) {
            currentBarIndex = 0;
        }
    }

    private void renderAll() {
        renderHeaderAndProgress();
        renderChordGrid();
        updatePianoDock();
    }

    private void renderHeaderAndProgress() {
        int mins = remainingSeconds / 60;
        int secs = remainingSeconds % 60;
        timerLabel.setText(String.format(Locale.ROOT, "%02d:%02d", mins, secs));
        bpmLabel.setText(currentBpm + " BPM");

        Color phaseColor = phase2 ? StudioTheme.WARNING : StudioTheme.PRIMARY;
        phaseBadge.setText(phase2 ? "Fase 2/2 · +5 BPM / 2 voltas" : "Fase 1/2 · Aquecimento");
        phaseBadge.setForeground(phaseColor);
        Border phaseBorder = phase2 ? BORDER_PHASE_WARNING : BORDER_PHASE_PRIMARY;
        if (phaseBadge.getBorder() != phaseBorder) {
            phaseBadge.setBorder(phaseBorder);
        }

        float progress = 1.0f - (remainingSeconds / (float) TOTAL_SECONDS);
        progressBar.setState(progress, phaseColor);

        loopsLabel.setText("Voltas: " + loops);
        completedLabel.setText("Sessões concluídas: " + controller.getCompletedWorkouts());
    }

    private void renderChordGrid() {
        CurriculumCatalog.Progression prog = currentProgression();
        int keyPc = controller.getKeyPc();
        AccidentalMode acc = controller.getAccidentalMode();
        NotationStyle notation = controller.getNotationStyle();

        if (cachedProgIndex != progIndex
                || cachedKeyPc != keyPc
                || cachedAcc != acc
                || cachedNotation != notation
                || cardRefs.length != currentBars.size()) {
            rebuildChordGrid(prog, keyPc, acc, notation);
        }

        for (int i = 0; i < cardRefs.length; i++) {
            WorkoutCardRef ref = cardRefs[i];
            boolean active = (i == currentBarIndex);
            Color cardBg = active ? BG_CARD_ACTIVE : StudioTheme.CARD;
            Border cardBorder = active ? BORDER_CARD_ACTIVE : BORDER_CARD_IDLE;
            Color romanColor = active ? StudioTheme.PRIMARY : StudioTheme.MUTED;

            if (!cardBg.equals(ref.card().getBackground())) {
                ref.card().setBackground(cardBg);
            }
            if (ref.card().getBorder() != cardBorder) {
                ref.card().setBorder(cardBorder);
            }
            if (!romanColor.equals(ref.romanLbl().getForeground())) {
                ref.romanLbl().setForeground(romanColor);
            }

            JPanel[] dots = ref.beatDots();
            for (int b = 0; b < dots.length; b++) {
                boolean on = active && b == currentBeat;
                Color dotBg = on ? (b == 0 ? StudioTheme.WARNING : StudioTheme.PRIMARY) : StudioTheme.BG;
                Border dotBorder = on ? BORDER_DOT_ON : BORDER_DOT_OFF;
                JPanel dot = dots[b];
                if (!dotBg.equals(dot.getBackground())) {
                    dot.setBackground(dotBg);
                }
                if (dot.getBorder() != dotBorder) {
                    dot.setBorder(dotBorder);
                }
            }
        }
    }

    private void rebuildChordGrid(CurriculumCatalog.Progression prog, int keyPc, AccidentalMode acc, NotationStyle notation) {
        chordGrid.removeAll();
        int cols = Math.max(1, Math.min(4, currentBars.size()));
        chordGrid.setLayout(new GridLayout(1, cols, 12, 0));
        WorkoutCardRef[] refs = new WorkoutCardRef[currentBars.size()];

        for (int i = 0; i < currentBars.size(); i++) {
            VoicedChord chord = currentBars.get(i);
            int beats = prog.chords().get(i).beats();

            JPanel card = new JPanel();
            card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
            card.setBackground(StudioTheme.CARD);
            card.setBorder(BORDER_CARD_IDLE);

            JLabel romanLbl = new JLabel(chord.roman());
            romanLbl.setFont(StudioTheme.FONT_MONO_BOLD);
            romanLbl.setForeground(StudioTheme.MUTED);
            romanLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel symLbl = new JLabel(StudioComponents.formatChordHtml(chord.symbol(), 28));
            symLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel formulaLbl = new JLabel(chord.formula());
            formulaLbl.setFont(StudioTheme.FONT_MONO);
            formulaLbl.setForeground(StudioTheme.MUTED);
            formulaLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel trickLbl = new JLabel("<html><body style='width:180px'>" + StudioComponents.escapeHtml(chord.handTrick()) + "</body></html>");
            trickLbl.setFont(StudioTheme.FONT_UI_SM);
            trickLbl.setForeground(StudioTheme.MUTED);
            trickLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

            JPanel beatDots = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            beatDots.setOpaque(false);
            JPanel[] dots = new JPanel[beats];
            for (int b = 0; b < beats; b++) {
                JPanel dot = new JPanel();
                dot.setPreferredSize(new Dimension(10, 10));
                dot.setBackground(StudioTheme.BG);
                dot.setBorder(BORDER_DOT_OFF);
                dots[b] = dot;
                beatDots.add(dot);
            }
            beatDots.setAlignmentX(Component.LEFT_ALIGNMENT);

            card.add(romanLbl);
            card.add(Box.createVerticalStrut(6));
            card.add(symLbl);
            card.add(Box.createVerticalStrut(8));
            card.add(formulaLbl);
            card.add(Box.createVerticalStrut(6));
            card.add(trickLbl);
            card.add(Box.createVerticalGlue());
            card.add(Box.createVerticalStrut(12));
            card.add(beatDots);

            refs[i] = new WorkoutCardRef(card, romanLbl, symLbl, formulaLbl, trickLbl, dots);
            chordGrid.add(card);
        }

        cardRefs = refs;
        cachedProgIndex = progIndex;
        cachedKeyPc = keyPc;
        cachedAcc = acc;
        cachedNotation = notation;
        chordGrid.revalidate();
        chordGrid.repaint();
    }

    private void updatePianoDock() {
        if (currentBars.isEmpty()) {
            return;
        }
        VoicedChord active = currentBars.get(Math.max(0, Math.min(currentBars.size() - 1, currentBarIndex)));
        String readout = "Treino  ·  " + active.symbol() + "  ·  Tempo " + (currentBeat + 1);
        Set<Integer> glow = running && currentBeat == 0
                ? Set.of(active.bassMidi())
                : Collections.emptySet();
        pianoDock.setState(
                active,
                readout,
                "roles",
                PianoDockPanel.buildRoleColorMap(active),
                Collections.emptySet(),
                glow,
                controller.isShowPianoQwerty()
        );
    }

    private CurriculumCatalog.Progression currentProgression() {
        List<CurriculumCatalog.Progression> list = CurriculumCatalog.progressions();
        return list.get(Math.max(0, Math.min(list.size() - 1, progIndex)));
    }

    private static ProgressionItem[] buildProgressionItems() {
        List<CurriculumCatalog.Progression> list = CurriculumCatalog.progressions();
        ProgressionItem[] items = new ProgressionItem[list.size()];
        for (int i = 0; i < list.size(); i++) {
            CurriculumCatalog.Progression p = list.get(i);
            items[i] = new ProgressionItem(p.name() + " · " + p.bpm() + " BPM");
        }
        return items;
    }

    private record ProgressionItem(String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    @SuppressWarnings("serial")
    private static final class FlatProgressBar extends JComponent {
        private float progress;
        private Color fillColor = StudioTheme.PRIMARY;

        private void setState(float progress, Color fillColor) {
            this.progress = Math.max(0.0f, Math.min(1.0f, progress));
            this.fillColor = fillColor == null ? StudioTheme.PRIMARY : fillColor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g;
            int w = getWidth();
            int h = getHeight();
            g2.setColor(StudioTheme.BG);
            g2.fillRect(0, 0, w, h);
            int filled = Math.round(w * progress);
            if (filled > 0) {
                g2.setColor(fillColor);
                g2.fillRect(0, 0, filled, h);
            }
            g2.setColor(StudioTheme.BORDER);
            g2.drawRect(0, 0, Math.max(0, w - 1), Math.max(0, h - 1));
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
