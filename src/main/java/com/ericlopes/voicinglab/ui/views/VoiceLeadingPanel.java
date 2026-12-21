package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.ChordTone;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.Hand;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoiceLeadingEngine;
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
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Mode 7: Voice-leading visualizer showing anchor retention, hand swaps, and smooth Bezier motion curves.
 */
@SuppressWarnings("serial")
public final class VoiceLeadingPanel extends JPanel implements ModeView {

    private static final int MIN_BPM = 50;
    private static final int MAX_BPM = 130;
    private static final int ROW_HEIGHT = 42;
    private static final int ROW_GAP = 6;

    private static final BasicStroke STROKE_ANCHOR = new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BasicStroke STROKE_MOVE = new BasicStroke(
            1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10.0f, new float[]{6.0f, 5.0f}, 0.0f
    );

    private final AppController controller;
    private final PianoDockPanel pianoDock;

    private final JPanel headerSub;
    private final JComboBox<PairItem> pairCombo;
    private final JButton loopBtn;
    private final StudioComponents.SegmentedGroup playModeGroup;
    private final JSlider bpmSlider;
    private final JLabel bpmLabel;
    private final JLabel tipLabel;

    private final JPanel cardA;
    private final JPanel cardB;
    private final JLabel romanLabelA;
    private final JLabel romanLabelB;
    private final JLabel symbolLabelA;
    private final JLabel symbolLabelB;
    private final JLabel trickLabelA;
    private final JLabel trickLabelB;
    private final JPanel rowsPanelA;
    private final JPanel rowsPanelB;
    private final BezierConnectorCanvas connectorCanvas;

    private int pairIndex;
    private int bpm = 76;
    private boolean arpMode;
    private boolean loopRunning;
    private boolean showingB;
    private int activeGlowMidi = -1;
    private int arpToneCursor;
    private boolean updatingUi;

    private VoiceLeadingEngine.VoiceLeadingResult result;
    private final List<JPanel> rowPanelsA = new ArrayList<>(6);
    private final List<JPanel> rowPanelsB = new ArrayList<>(6);
    private final List<Integer> toneOrderA = new ArrayList<>(6);
    private final List<Integer> toneOrderB = new ArrayList<>(6);

    private Timer loopTimer;

    public VoiceLeadingPanel(AppController controller, PianoDockPanel pianoDock) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");

        setLayout(new BorderLayout(0, 12));
        setBackground(StudioTheme.CONTENT);
        setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        // --- Header sub-component ---
        headerSub = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        headerSub.setBackground(StudioTheme.SIDEBAR);
        pairCombo = new JComboBox<>(buildPairItems());
        pairCombo.setFont(StudioTheme.FONT_UI_SM);
        pairCombo.setBackground(StudioTheme.CARD);
        pairCombo.setForeground(StudioTheme.FG);
        pairCombo.setFocusable(false);
        pairCombo.setRenderer(new MatteRenderer());
        pairCombo.setPreferredSize(new Dimension(220, 28));
        pairCombo.addActionListener(e -> {
            if (!updatingUi && pairCombo.getSelectedIndex() >= 0) {
                pairIndex = pairCombo.getSelectedIndex();
                showingB = false;
                arpToneCursor = 0;
                activeGlowMidi = -1;
                rebuildView();
            }
        });
        headerSub.add(pairCombo);

        // --- Top controls + legend wrapper ---
        JPanel northWrap = new JPanel();
        northWrap.setBackground(StudioTheme.CONTENT);
        northWrap.setLayout(new BoxLayout(northWrap, BoxLayout.Y_AXIS));

        JPanel topBar = new JPanel(new BorderLayout(12, 6));
        topBar.setBackground(StudioTheme.CARD);
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        JPanel controlsLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        controlsLeft.setBackground(StudioTheme.CARD);

        loopBtn = StudioComponents.studioButton("Loop A <-> B", StudioIcons.play(StudioTheme.FG));
        loopBtn.addActionListener(e -> toggleLoop());
        controlsLeft.add(loopBtn);

        playModeGroup = StudioComponents.segmentedGroup(
                List.of("Bloco", "Dedilhado"),
                0,
                idx -> {
                    arpMode = (idx == 1);
                    arpToneCursor = 0;
                    activeGlowMidi = -1;
                    if (loopRunning) {
                        restartLoopTimer();
                    }
                    updatePianoDock();
                }
        );
        controlsLeft.add(playModeGroup);

        bpmSlider = new JSlider(MIN_BPM, MAX_BPM, bpm);
        bpmSlider.setPreferredSize(new Dimension(112, 24));
        bpmSlider.setBackground(StudioTheme.CARD);
        bpmSlider.setFocusable(false);
        controlsLeft.add(bpmSlider);

        bpmLabel = new JLabel(bpm + " BPM");
        bpmLabel.setFont(StudioTheme.FONT_MONO_BOLD);
        bpmLabel.setForeground(StudioTheme.FG);
        bpmLabel.setPreferredSize(new Dimension(62, 22));
        controlsLeft.add(bpmLabel);

        bpmSlider.addChangeListener(e -> {
            bpm = bpmSlider.getValue();
            bpmLabel.setText(bpm + " BPM");
            if (loopTimer != null && loopTimer.isRunning()) {
                loopTimer.setDelay(computeStepDelayMs());
            }
        });

        topBar.add(controlsLeft, BorderLayout.WEST);

        tipLabel = new JLabel();
        tipLabel.setFont(StudioTheme.FONT_UI_SM);
        tipLabel.setForeground(StudioTheme.MUTED);
        tipLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        topBar.add(tipLabel, BorderLayout.CENTER);
        topBar.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Dual-color legend strip
        JPanel legendStrip = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 6));
        legendStrip.setBackground(StudioTheme.SIDEBAR);
        legendStrip.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(2, 10, 2, 10)
        ));
        legendStrip.add(solidLegend(StudioTheme.WARNING, "Mão Esq (move)"));
        legendStrip.add(solidLegend(StudioTheme.SUCCESS, "Mão Dir (move)"));
        legendStrip.add(dualLegend(StudioTheme.PRIMARY, StudioTheme.SUCCESS, "Permanece (Mão Dir)"));
        legendStrip.add(dualLegend(StudioTheme.PRIMARY, StudioTheme.WARNING, "Permanece (Mão Esq)"));
        legendStrip.setAlignmentX(Component.LEFT_ALIGNMENT);

        northWrap.add(topBar);
        northWrap.add(Box.createVerticalStrut(8));
        northWrap.add(legendStrip);

        // --- 3-column Voice-Leading Stage ---
        JPanel stage = new JPanel(new GridBagLayout());
        stage.setBackground(StudioTheme.CONTENT);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.weighty = 1.0;
        gc.fill = GridBagConstraints.BOTH;

        // Card A
        romanLabelA = new JLabel("A");
        symbolLabelA = new JLabel();
        trickLabelA = new JLabel();
        rowsPanelA = new JPanel();
        cardA = buildChordCard(romanLabelA, symbolLabelA, trickLabelA, rowsPanelA, "Ouvir A", () -> auditionChord(false));
        gc.gridx = 0;
        gc.weightx = 0.36;
        gc.insets = new Insets(0, 0, 0, 0);
        stage.add(cardA, gc);

        // Connector canvas
        connectorCanvas = new BezierConnectorCanvas();
        connectorCanvas.setPreferredSize(new Dimension(210, 320));
        connectorCanvas.setMinimumSize(new Dimension(160, 260));
        gc.gridx = 1;
        gc.weightx = 0.28;
        stage.add(connectorCanvas, gc);

        // Card B
        romanLabelB = new JLabel("B");
        symbolLabelB = new JLabel();
        trickLabelB = new JLabel();
        rowsPanelB = new JPanel();
        cardB = buildChordCard(romanLabelB, symbolLabelB, trickLabelB, rowsPanelB, "Ouvir B", () -> auditionChord(true));
        gc.gridx = 2;
        gc.weightx = 0.36;
        stage.add(cardB, gc);

        add(northWrap, BorderLayout.NORTH);
        add(stage, BorderLayout.CENTER);

        rebuildView();
    }

    @Override
    public JComponent getHeaderSubComponent() {
        return headerSub;
    }

    @Override
    public void refresh() {
        rebuildView();
    }

    @Override
    public void onModeShown() {
        rebuildView();
    }

    @Override
    public void onModeHidden() {
        stopLoop();
    }

    private void auditionChord(boolean isB) {
        if (result == null) {
            return;
        }
        showingB = isB;
        activeGlowMidi = -1;
        VoicedChord chord = isB ? result.chordB() : result.chordA();
        controller.playChord(chord);
        updateActiveCardBorders();
        updatePianoDock();
    }

    private void toggleLoop() {
        if (loopRunning) {
            stopLoop();
        } else {
            loopRunning = true;
            StudioComponents.setToggleOn(loopBtn, true);
            loopBtn.setText("Pausar");
            loopBtn.setIcon(StudioIcons.pause(StudioTheme.FG));
            showingB = false;
            arpToneCursor = 0;
            activeGlowMidi = -1;
            triggerLoopStep();
            restartLoopTimer();
        }
    }

    private void restartLoopTimer() {
        if (loopTimer != null) {
            loopTimer.stop();
        }
        loopTimer = new Timer(computeStepDelayMs(), e -> {
            if (!loopRunning || !isShowing()) {
                stopLoop();
                return;
            }
            advanceLoopStep();
        });
        loopTimer.setRepeats(true);
        loopTimer.start();
    }

    private void stopLoop() {
        loopRunning = false;
        activeGlowMidi = -1;
        if (loopTimer != null) {
            loopTimer.stop();
            loopTimer = null;
        }
        StudioComponents.setToggleOn(loopBtn, false);
        loopBtn.setText("Loop A <-> B");
        loopBtn.setIcon(StudioIcons.play(StudioTheme.FG));
        updatePianoDock();
    }

    private int computeStepDelayMs() {
        int beatMs = Math.round(60_000.0f / Math.max(MIN_BPM, Math.min(MAX_BPM, bpm)));
        return arpMode ? Math.max(190, beatMs / 2) : Math.max(480, beatMs * 2);
    }

    private void triggerLoopStep() {
        if (result == null) {
            return;
        }
        VoicedChord chord = showingB ? result.chordB() : result.chordA();
        if (arpMode) {
            List<ChordTone> tones = chord.tones();
            if (!tones.isEmpty()) {
                int idx = Math.max(0, Math.min(tones.size() - 1, arpToneCursor));
                ChordTone t = tones.get(idx);
                activeGlowMidi = t.midi();
                controller.playNote(t.midi(), Math.max(0.32, computeStepDelayMs() / 1000.0 * 1.4));
            }
        } else {
            activeGlowMidi = -1;
            controller.playChordMidis(chord.midiNotes(), computeStepDelayMs() / 1000.0 * 0.95, controller.isArpeggio());
        }
        updateActiveCardBorders();
        updatePianoDock();
    }

    private void advanceLoopStep() {
        if (result == null) {
            return;
        }
        if (arpMode) {
            VoicedChord chord = showingB ? result.chordB() : result.chordA();
            arpToneCursor++;
            if (arpToneCursor >= chord.tones().size()) {
                arpToneCursor = 0;
                showingB = !showingB;
            }
        } else {
            showingB = !showingB;
        }
        triggerLoopStep();
    }

    private void rebuildView() {
        CurriculumCatalog.VlPair pair = currentPair();
        result = VoiceLeadingEngine.buildPair(
                pair, controller.getKeyPc(), controller.getAccidentalMode(), controller.getNotationStyle()
        );
        tipLabel.setText(pair.desc());

        VoicedChord chordA = result.chordA();
        VoicedChord chordB = result.chordB();

        romanLabelA.setText("A  ·  " + pair.fromRoman());
        romanLabelB.setText("B  ·  " + pair.toRoman());
        symbolLabelA.setText(StudioComponents.formatChordHtml(chordA.symbol(), 32));
        symbolLabelB.setText(StudioComponents.formatChordHtml(chordB.symbol(), 32));
        trickLabelA.setText(chordA.handTrick());
        trickLabelB.setText(chordB.handTrick());

        Map<Integer, VoiceLeadingEngine.VoiceLink> linkByA = new HashMap<>();
        Map<Integer, VoiceLeadingEngine.VoiceLink> linkByB = new HashMap<>();
        for (VoiceLeadingEngine.VoiceLink link : result.links()) {
            linkByA.put(link.indexA(), link);
            linkByB.put(link.indexB(), link);
        }

        populateToneRows(rowsPanelA, rowPanelsA, toneOrderA, chordA, linkByA, true);
        populateToneRows(rowsPanelB, rowPanelsB, toneOrderB, chordB, linkByB, false);

        updateActiveCardBorders();
        updatePianoDock();
        revalidate();
        connectorCanvas.repaint();
        repaint();
    }

    private void populateToneRows(
            JPanel target,
            List<JPanel> rowStore,
            List<Integer> orderStore,
            VoicedChord chord,
            Map<Integer, VoiceLeadingEngine.VoiceLink> linkMap,
            boolean isA
    ) {
        target.removeAll();
        rowStore.clear();
        orderStore.clear();

        List<ChordTone> tones = chord.tones();
        List<Integer> sortedIndices = new ArrayList<>(tones.size());
        for (int i = 0; i < tones.size(); i++) {
            sortedIndices.add(i);
        }
        sortedIndices.sort(Comparator.comparingInt((Integer i) -> tones.get(i).midi()).reversed());

        for (int rowPos = 0; rowPos < sortedIndices.size(); rowPos++) {
            int toneIdx = sortedIndices.get(rowPos);
            ChordTone tone = tones.get(toneIdx);
            VoiceLeadingEngine.VoiceLink link = linkMap.get(toneIdx);
            boolean anchor = link != null && link.anchor();
            boolean swap = link != null && link.handSwap();
            Color handColor = tone.hand() == Hand.LH ? StudioTheme.WARNING : StudioTheme.SUCCESS;

            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setBackground(anchor ? StudioTheme.surfaceTint(StudioTheme.BG, StudioTheme.PRIMARY, 0.16f) : StudioTheme.BG);
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(anchor ? StudioTheme.PRIMARY : StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(0, 10, 0, 10)
            ));
            row.setPreferredSize(new Dimension(0, ROW_HEIGHT));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, ROW_HEIGHT));
            row.setMinimumSize(new Dimension(120, ROW_HEIGHT));

            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 11));
            left.setOpaque(false);
            if (anchor) {
                left.add(StudioComponents.buildDualSwatch(StudioTheme.PRIMARY, handColor));
            } else {
                JPanel swatch = new JPanel();
                swatch.setBackground(handColor);
                swatch.setPreferredSize(new Dimension(18, 10));
                swatch.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1));
                left.add(swatch);
            }

            JLabel noteLbl = new JLabel(tone.fullName() + "  (" + tone.label() + ")");
            noteLbl.setFont(StudioTheme.FONT_UI_BOLD);
            noteLbl.setForeground(StudioTheme.FG);
            left.add(noteLbl);
            row.add(left, BorderLayout.WEST);

            String tagText = buildRowTag(tone.hand(), anchor, swap, isA);
            Color tagColor = anchor ? StudioTheme.PRIMARY : handColor;
            JLabel tagLbl = new JLabel(tagText);
            tagLbl.setFont(StudioTheme.FONT_MONO);
            tagLbl.setForeground(tagColor);
            row.add(tagLbl, BorderLayout.EAST);

            target.add(row);
            rowStore.add(row);
            orderStore.add(toneIdx);
            if (rowPos < sortedIndices.size() - 1) {
                target.add(Box.createVerticalStrut(ROW_GAP));
            }
        }

        target.revalidate();
        target.repaint();
    }

    private static String buildRowTag(Hand hand, boolean anchor, boolean swap, boolean isA) {
        String handShort = hand == Hand.LH ? "Esq" : "Dir";
        if (swap) {
            String otherShort = hand == Hand.LH ? "Dir" : "Esq";
            return "Troca p/ " + (isA ? otherShort : handShort);
        }
        if (anchor) {
            return "Permanece · " + handShort;
        }
        return "Mão " + handShort;
    }

    private void updateActiveCardBorders() {
        Color borderA = !showingB ? StudioTheme.PRIMARY : StudioTheme.BORDER;
        Color borderB = showingB ? StudioTheme.PRIMARY : StudioTheme.BORDER;
        cardA.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderA, !showingB ? 2 : 1),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));
        cardB.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderB, showingB ? 2 : 1),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));
    }

    private void updatePianoDock() {
        if (result == null) {
            return;
        }
        VoicedChord active = showingB ? result.chordB() : result.chordA();
        Set<Integer> anchors = showingB ? result.anchorMidiB() : result.anchorMidiA();

        Map<Integer, PianoDockPanel.KeyColor> colorMap = new HashMap<>(active.tones().size() * 2);
        for (ChordTone tone : active.tones()) {
            Color moveColor = tone.hand() == Hand.LH ? StudioTheme.WARNING : StudioTheme.SUCCESS;
            if (anchors.contains(tone.midi())) {
                colorMap.put(tone.midi(), new PianoDockPanel.KeyColor(StudioTheme.PRIMARY, moveColor));
            } else {
                colorMap.put(tone.midi(), new PianoDockPanel.KeyColor(moveColor));
            }
        }
        Set<Integer> glow = activeGlowMidi >= 0 ? Set.of(activeGlowMidi) : Collections.emptySet();
        String label = (showingB ? "B: " : "A: ") + active.symbol() + "  ·  " + anchors.size() + " âncora(s)";
        pianoDock.setState(active, label, "vl", colorMap, Collections.emptySet(), glow, controller.isShowPianoQwerty());
    }

    private CurriculumCatalog.VlPair currentPair() {
        List<CurriculumCatalog.VlPair> pairs = CurriculumCatalog.vlPairs();
        return pairs.get(Math.max(0, Math.min(pairs.size() - 1, pairIndex)));
    }

    private JPanel buildChordCard(
            JLabel romanLbl,
            JLabel symbolLbl,
            JLabel trickLbl,
            JPanel rowsPanel,
            String playText,
            Runnable onPlay
    ) {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(StudioTheme.CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));

        JPanel head = new JPanel(new BorderLayout(8, 6));
        head.setBackground(StudioTheme.CARD);

        JPanel headTop = new JPanel(new BorderLayout(8, 0));
        headTop.setBackground(StudioTheme.CARD);
        romanLbl.setFont(StudioTheme.FONT_MONO_BOLD);
        romanLbl.setForeground(StudioTheme.PRIMARY);
        headTop.add(romanLbl, BorderLayout.WEST);

        JButton playChordBtn = StudioComponents.studioButton(playText, StudioIcons.play(StudioTheme.FG));
        playChordBtn.setFont(StudioTheme.FONT_UI_SM);
        playChordBtn.addActionListener(e -> onPlay.run());
        headTop.add(playChordBtn, BorderLayout.EAST);

        JPanel symbolStack = new JPanel();
        symbolStack.setBackground(StudioTheme.CARD);
        symbolStack.setLayout(new BoxLayout(symbolStack, BoxLayout.Y_AXIS));
        symbolLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        trickLbl.setFont(StudioTheme.FONT_MONO);
        trickLbl.setForeground(StudioTheme.MUTED);
        trickLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        symbolStack.add(symbolLbl);
        symbolStack.add(Box.createVerticalStrut(4));
        symbolStack.add(trickLbl);

        head.add(headTop, BorderLayout.NORTH);
        head.add(symbolStack, BorderLayout.CENTER);
        card.add(head, BorderLayout.NORTH);

        rowsPanel.setBackground(StudioTheme.CARD);
        rowsPanel.setLayout(new BoxLayout(rowsPanel, BoxLayout.Y_AXIS));
        card.add(rowsPanel, BorderLayout.CENTER);
        return card;
    }

    private static JPanel solidLegend(Color color, String text) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        p.setBackground(StudioTheme.SIDEBAR);
        JPanel sw = new JPanel();
        sw.setBackground(color);
        sw.setPreferredSize(new Dimension(14, 10));
        sw.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1));
        JLabel l = new JLabel(text);
        l.setFont(StudioTheme.FONT_UI_SM);
        l.setForeground(StudioTheme.MUTED);
        p.add(sw);
        p.add(l);
        return p;
    }

    private static JPanel dualLegend(Color left, Color right, String text) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        p.setBackground(StudioTheme.SIDEBAR);
        p.add(StudioComponents.buildDualSwatch(left, right));
        JLabel l = new JLabel(text);
        l.setFont(StudioTheme.FONT_UI_SM);
        l.setForeground(StudioTheme.MUTED);
        p.add(l);
        return p;
    }

    private static PairItem[] buildPairItems() {
        List<CurriculumCatalog.VlPair> pairs = CurriculumCatalog.vlPairs();
        PairItem[] items = new PairItem[pairs.size()];
        for (int i = 0; i < pairs.size(); i++) {
            CurriculumCatalog.VlPair p = pairs.get(i);
            items[i] = new PairItem(p.title() + "  ·  " + p.tag());
        }
        return items;
    }

    private record PairItem(String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    @SuppressWarnings("serial")
    private final class BezierConnectorCanvas extends JPanel {
        private final Point scratchPt = new Point();
        private final double[] pillYPositions = new double[8];
        private final CubicCurve2D.Double scratchCurve = new CubicCurve2D.Double();
        private final Ellipse2D.Double scratchDot = new Ellipse2D.Double();
        private final RoundRectangle2D.Double scratchPill = new RoundRectangle2D.Double();

        private BezierConnectorCanvas() {
            setBackground(StudioTheme.CONTENT);
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (result == null || getWidth() <= 20) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int w = getWidth();
                double x1 = 4.0;
                double x2 = w - 4.0;
                double cpOffset = Math.max(36.0, (x2 - x1) * 0.45);

                List<VoiceLeadingEngine.VoiceLink> links = result.links();
                int placedCount = 0;
                g2.setFont(StudioTheme.FONT_MONO_BOLD);
                FontMetrics fm = g2.getFontMetrics();

                for (int i = 0; i < links.size(); i++) {
                    VoiceLeadingEngine.VoiceLink link = links.get(i);
                    double y1 = rowCenterY(rowPanelsA, toneOrderA, link.indexA());
                    double y2 = rowCenterY(rowPanelsB, toneOrderB, link.indexB());
                    if (y1 < 0.0 || y2 < 0.0) {
                        continue;
                    }

                    ChordTone toneA = result.chordA().tones().get(link.indexA());
                    Color lineColor;
                    if (link.anchor()) {
                        lineColor = StudioTheme.PRIMARY;
                        g2.setStroke(STROKE_ANCHOR);
                    } else {
                        lineColor = toneA.hand() == Hand.LH ? StudioTheme.WARNING : StudioTheme.SUCCESS;
                        g2.setStroke(STROKE_MOVE);
                    }

                    g2.setColor(lineColor);
                    scratchCurve.setCurve(x1, y1, x1 + cpOffset, y1, x2 - cpOffset, y2, x2, y2);
                    g2.draw(scratchCurve);

                    // Endpoint dots
                    scratchDot.setFrame(x1 - 3.5, y1 - 3.5, 7.0, 7.0);
                    g2.fill(scratchDot);
                    scratchDot.setFrame(x2 - 3.5, y2 - 3.5, 7.0, 7.0);
                    g2.fill(scratchDot);

                    // Staggered pill badge with collision avoidance
                    double t = (i % 3 == 0) ? 0.36 : (i % 3 == 1 ? 0.50 : 0.64);
                    double px = cubicPoint(x1, x1 + cpOffset, x2 - cpOffset, x2, t);
                    double py = cubicPoint(y1, y1, y2, y2, t);
                    py = nudgeNonOverlapping(py, placedCount);
                    if (placedCount < pillYPositions.length) {
                        pillYPositions[placedCount++] = py;
                    }

                    String badge = formatBadge(link);
                    int textW = fm.stringWidth(badge);
                    double pillW = textW + 14.0;
                    double pillH = 20.0;
                    double bx = Math.max(8.0, Math.min(w - pillW - 8.0, px - pillW * 0.5));
                    double by = py - pillH * 0.5;

                    scratchPill.setRoundRect(bx, by, pillW, pillH, 10.0, 10.0);
                    g2.setColor(StudioTheme.BG);
                    g2.fill(scratchPill);
                    g2.setColor(lineColor);
                    g2.setStroke(StudioTheme.STROKE_1);
                    g2.draw(scratchPill);

                    int tx = (int) Math.round(bx + (pillW - textW) * 0.5);
                    int ty = (int) Math.round(by + (pillH + fm.getAscent() - fm.getDescent()) * 0.5);
                    g2.drawString(badge, tx, ty);
                }
            } finally {
                g2.dispose();
            }
        }

        private double rowCenterY(List<JPanel> panels, List<Integer> order, int toneIdx) {
            int pos = order.indexOf(toneIdx);
            if (pos < 0 || pos >= panels.size()) {
                return -1.0;
            }
            JPanel row = panels.get(pos);
            if (!row.isShowing() || !isShowing()) {
                return 86.0 + pos * (ROW_HEIGHT + ROW_GAP) + ROW_HEIGHT * 0.5;
            }
            scratchPt.setLocation(0, row.getHeight() / 2);
            Point converted = SwingUtilities.convertPoint(row, scratchPt, this);
            return converted.y;
        }

        private double nudgeNonOverlapping(double targetY, int placedCount) {
            double y = targetY;
            for (int iter = 0; iter < 6; iter++) {
                boolean moved = false;
                for (int j = 0; j < placedCount; j++) {
                    double dist = y - pillYPositions[j];
                    if (Math.abs(dist) < 22.0) {
                        y = pillYPositions[j] + (dist >= 0.0 ? 23.0 : -23.0);
                        moved = true;
                    }
                }
                if (!moved) {
                    break;
                }
            }
            return y;
        }

        private static double cubicPoint(double p0, double p1, double p2, double p3, double t) {
            double u = 1.0 - t;
            return u * u * u * p0 + 3.0 * u * u * t * p1 + 3.0 * u * t * t * p2 + t * t * t * p3;
        }

        private static String formatBadge(VoiceLeadingEngine.VoiceLink link) {
            if (link.handSwap()) {
                return "troca";
            }
            if (link.anchor() || link.semitoneDelta() == 0) {
                return "=";
            }
            return link.semitoneDelta() > 0 ? "+" + link.semitoneDelta() : String.valueOf(link.semitoneDelta());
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
