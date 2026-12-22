package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.ProgChord;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.Progression;
import com.ericlopes.voicinglab.theory.HarmonicFunction;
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
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Mode 3: Chord-change metronome with smooth 60fps active bar progress bar,
 * beat LEDs, count-in, last-beat PRÓX preview on both grid and PianoDock, and inline chord editor.
 */
@SuppressWarnings("serial")
public final class MetronomePanel extends JPanel implements ModeView {

    private static final int MIN_BPM = 50;
    private static final int MAX_BPM = 150;
    private static final int MAX_BARS = AppState.MAX_CUSTOM_METRO_CHORDS;
    private static final int TICK_MS = 16;

    private static final String CUSTOM_ID = "custom";
    private static final String[] TIME_SIGS = {"4/4", "3/4", "2/4"};

    private final AppController controller;
    private final PianoDockPanel pianoDock;
    private final List<Progression> presets;

    private final JPanel headerSub;
    private final JComboBox<ProgItem> progCombo;

    private final JButton playBtn;
    private final JSlider bpmSlider;
    private final JLabel bpmReadout;
    private final JPanel ledsPanel;
    private final JComboBox<String> timeSigCombo;
    private final JButton clickToggle;
    private final JButton chordToggle;
    private final JButton countInToggle;
    private final JButton addBarBtn;
    private final JButton removeBarBtn;
    private final JLabel statusLabel;

    private final JPanel barsGrid;
    private final JPanel editorPanel;
    private final JLabel editorTitleLabel;
    private final JButton[] rootButtons = new JButton[12];
    private final JComboBox<ChordQuality> editorQualityCombo;
    private final JComboBox<VoicingStyle> editorVoicingCombo;

    private final List<SavedChordEntry> bars = new ArrayList<>();
    private final List<BarCellRefs> cellRefs = new ArrayList<>();
    private final List<BeatLed> beatLeds = new ArrayList<>();

    private String selectedProgId = CUSTOM_ID;
    private int bpm = 76;
    private int beatsPerBar = 4;
    private boolean clickEnabled = true;
    private boolean chordEnabled = true;
    private boolean countInEnabled = true;

    private boolean playing;
    private boolean inCountIn;
    private int activeBarIdx;
    private int currentBeat;
    private long barStartNs;
    private long lastCountInBeat = -1;
    private int lastScheduledBeat = -1;
    private int editingBarIdx = -1;
    private boolean updatingUi;

    private final Timer playbackTimer;

    private record ProgItem(String id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record BarCellRefs(
            JPanel card,
            JPanel topAccent,
            JLabel proxBadge,
            JLabel romanLabel,
            JLabel symbolLabel,
            JLabel notesLabel,
            BarProgressStrip progressStrip
    ) {
    }

    public MetronomePanel(AppController controller, PianoDockPanel pianoDock) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");
        this.presets = CurriculumCatalog.progressions();

        List<SavedChordEntry> savedCustom = controller.getCustomMetroChords();
        if (!savedCustom.isEmpty()) {
            bars.addAll(savedCustom);
            selectedProgId = CUSTOM_ID;
        } else if (!presets.isEmpty()) {
            loadPresetIntoBars(presets.get(0));
            selectedProgId = presets.get(0).id();
        }

        playbackTimer = new Timer(TICK_MS, e -> onTick());
        playbackTimer.setRepeats(true);

        setLayout(new BorderLayout(0, 12));
        setBackground(StudioTheme.CONTENT);
        setBorder(BorderFactory.createEmptyBorder(14, 20, 16, 20));

        // --- Header sub-component ---
        headerSub = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        headerSub.setBackground(StudioTheme.SIDEBAR);

        progCombo = new JComboBox<>();
        progCombo.addItem(new ProgItem(CUSTOM_ID, "Minha Progressão"));
        for (Progression p : presets) {
            progCombo.addItem(new ProgItem(p.id(), p.name() + " (" + p.style() + ")"));
        }
        progCombo.setFont(StudioTheme.FONT_UI_SM);
        progCombo.setBackground(StudioTheme.CARD);
        progCombo.setForeground(StudioTheme.FG);
        progCombo.setFocusable(false);
        progCombo.setPreferredSize(new Dimension(240, 28));
        progCombo.setRenderer(new MatteRenderer());
        progCombo.addActionListener(e -> {
            if (!updatingUi && progCombo.getSelectedItem() instanceof ProgItem item) {
                selectProgression(item.id());
            }
        });
        headerSub.add(progCombo);

        // --- Controls Bar ---
        JPanel topStack = new JPanel();
        topStack.setLayout(new BoxLayout(topStack, BoxLayout.Y_AXIS));
        topStack.setBackground(StudioTheme.CONTENT);

        JPanel controlsBar = new JPanel(new BorderLayout(12, 0));
        controlsBar.setBackground(StudioTheme.CARD);
        controlsBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        JPanel leftControls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftControls.setBackground(StudioTheme.CARD);

        playBtn = StudioComponents.primaryButton("Play", StudioIcons.play(StudioTheme.PRIMARY_FG));
        playBtn.setPreferredSize(new Dimension(96, 32));
        playBtn.addActionListener(e -> togglePlay());
        leftControls.add(playBtn);

        bpmReadout = new JLabel(bpm + " BPM");
        bpmReadout.setFont(StudioTheme.FONT_MONO_BOLD);
        bpmReadout.setForeground(StudioTheme.FG);
        bpmReadout.setPreferredSize(new Dimension(62, 24));

        bpmSlider = new JSlider(MIN_BPM, MAX_BPM, bpm);
        bpmSlider.setBackground(StudioTheme.CARD);
        bpmSlider.setFocusable(false);
        bpmSlider.setPreferredSize(new Dimension(130, 28));
        bpmSlider.addChangeListener(e -> {
            int val = bpmSlider.getValue();
            bpmReadout.setText(val + " BPM");
            if (val != bpm) {
                bpm = val;
                if (playing) {
                    resyncTimerAfterTempoChange();
                }
            }
        });
        leftControls.add(bpmSlider);
        leftControls.add(bpmReadout);

        ledsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 6));
        ledsPanel.setBackground(StudioTheme.CARD);
        leftControls.add(ledsPanel);

        controlsBar.add(leftControls, BorderLayout.WEST);

        JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rightControls.setBackground(StudioTheme.CARD);

        timeSigCombo = new JComboBox<>(TIME_SIGS);
        timeSigCombo.setFont(StudioTheme.FONT_MONO_BOLD);
        timeSigCombo.setBackground(StudioTheme.BG);
        timeSigCombo.setForeground(StudioTheme.FG);
        timeSigCombo.setFocusable(false);
        timeSigCombo.setRenderer(new MatteRenderer());
        timeSigCombo.addActionListener(e -> {
            if (!updatingUi && timeSigCombo.getSelectedItem() instanceof String sig) {
                beatsPerBar = Integer.parseInt(sig.substring(0, 1));
                currentBeat = 0;
                rebuildLeds();
                if (playing) {
                    resyncTimerAfterTempoChange();
                }
                refreshBarVisuals();
            }
        });
        rightControls.add(timeSigCombo);

        clickToggle = compactToggle("Click", clickEnabled);
        clickToggle.addActionListener(e -> {
            clickEnabled = !clickEnabled;
            StudioComponents.setToggleOn(clickToggle, clickEnabled);
        });
        rightControls.add(clickToggle);

        chordToggle = compactToggle("Acorde", chordEnabled);
        chordToggle.addActionListener(e -> {
            chordEnabled = !chordEnabled;
            StudioComponents.setToggleOn(chordToggle, chordEnabled);
        });
        rightControls.add(chordToggle);

        countInToggle = compactToggle("1-4", countInEnabled);
        countInToggle.setToolTipText("Contagem de um compasso antes de começar");
        countInToggle.addActionListener(e -> {
            countInEnabled = !countInEnabled;
            StudioComponents.setToggleOn(countInToggle, countInEnabled);
        });
        rightControls.add(countInToggle);

        addBarBtn = StudioComponents.studioButton("+ Comp.", null);
        addBarBtn.setFont(StudioTheme.FONT_UI_SM);
        addBarBtn.addActionListener(e -> addBar());
        rightControls.add(addBarBtn);

        removeBarBtn = StudioComponents.studioButton("Remover", null);
        removeBarBtn.setFont(StudioTheme.FONT_UI_SM);
        removeBarBtn.addActionListener(e -> removeLastBar());
        rightControls.add(removeBarBtn);

        controlsBar.add(rightControls, BorderLayout.EAST);
        controlsBar.setAlignmentX(Component.LEFT_ALIGNMENT);
        topStack.add(controlsBar);

        statusLabel = new JLabel("Espaço inicia ou pausa. Clique no lápis de um compasso para editar.");
        statusLabel.setFont(StudioTheme.FONT_UI_SM);
        statusLabel.setForeground(StudioTheme.MUTED);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(6, 2, 0, 0));
        statusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        topStack.add(statusLabel);

        add(topStack, BorderLayout.NORTH);

        // --- Center: 4-col Chord Cells Grid ---
        JPanel centerWrap = new JPanel(new BorderLayout(0, 12));
        centerWrap.setBackground(StudioTheme.CONTENT);

        barsGrid = new JPanel(new GridLayout(0, 4, 10, 10));
        barsGrid.setBackground(StudioTheme.CONTENT);
        centerWrap.add(barsGrid, BorderLayout.NORTH);

        // Inline Chord Editor (hidden unless pencil clicked)
        editorPanel = new JPanel(new BorderLayout(0, 10));
        editorPanel.setBackground(StudioTheme.CARD);
        editorPanel.setVisible(false);
        editorPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 2, 0, 0, StudioTheme.PRIMARY),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                        BorderFactory.createEmptyBorder(12, 14, 12, 14)
                )
        ));

        JPanel edHeader = new JPanel(new BorderLayout(8, 0));
        edHeader.setBackground(StudioTheme.CARD);
        editorTitleLabel = new JLabel("EDITAR COMPASSO");
        editorTitleLabel.setFont(StudioTheme.FONT_UI_BOLD);
        editorTitleLabel.setForeground(StudioTheme.PRIMARY);
        edHeader.add(editorTitleLabel, BorderLayout.WEST);

        JPanel edBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        edBtns.setBackground(StudioTheme.CARD);
        JButton edHearBtn = StudioComponents.primaryButton("Ouvir", StudioIcons.play(StudioTheme.PRIMARY_FG));
        edHearBtn.setFont(StudioTheme.FONT_UI_SM);
        edHearBtn.addActionListener(e -> {
            if (editingBarIdx >= 0 && editingBarIdx < bars.size()) {
                VoicedChord ch = chordForBar(editingBarIdx);
                controller.playChord(ch);
                pianoDock.setActiveChord(ch, ch.symbol() + "  ·  " + ch.formula());
            }
        });
        JButton edCloseBtn = StudioComponents.studioButton("Fechar", StudioIcons.close(StudioTheme.MUTED));
        edCloseBtn.setFont(StudioTheme.FONT_UI_SM);
        edCloseBtn.addActionListener(e -> {
            editingBarIdx = -1;
            editorPanel.setVisible(false);
            revalidate();
            repaint();
        });
        edBtns.add(edHearBtn);
        edBtns.add(edCloseBtn);
        edHeader.add(edBtns, BorderLayout.EAST);
        editorPanel.add(edHeader, BorderLayout.NORTH);

        JPanel edBody = new JPanel();
        edBody.setLayout(new BoxLayout(edBody, BoxLayout.Y_AXIS));
        edBody.setBackground(StudioTheme.CARD);

        JPanel rootsRow = new JPanel(new GridLayout(1, 12, 4, 0));
        rootsRow.setBackground(StudioTheme.CARD);
        rootsRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (int pc = 0; pc < 12; pc++) {
            final int targetPc = pc;
            JButton rb = new JButton(NoteName.format(pc, controller.getAccidentalMode()));
            rb.setFont(StudioTheme.FONT_MONO_BOLD);
            rb.setFocusPainted(false);
            rb.setOpaque(true);
            rb.setContentAreaFilled(true);
            rb.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            rb.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(6, 2, 6, 2)
            ));
            rb.addActionListener(e -> updateEditingBarRoot(targetPc));
            rootButtons[pc] = rb;
            rootsRow.add(rb);
        }
        edBody.add(rootsRow);
        edBody.add(Box.createVerticalStrut(10));

        JPanel combosRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        combosRow.setBackground(StudioTheme.CARD);
        combosRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel qLbl = new JLabel("Qualidade:");
        qLbl.setFont(StudioTheme.FONT_UI_SM);
        qLbl.setForeground(StudioTheme.MUTED);
        combosRow.add(qLbl);

        editorQualityCombo = new JComboBox<>(ChordQuality.values());
        editorQualityCombo.setFont(StudioTheme.FONT_UI_SM);
        editorQualityCombo.setBackground(StudioTheme.BG);
        editorQualityCombo.setForeground(StudioTheme.FG);
        editorQualityCombo.setFocusable(false);
        editorQualityCombo.setRenderer(new QualityRenderer());
        editorQualityCombo.addActionListener(e -> {
            if (!updatingUi && editorQualityCombo.getSelectedItem() instanceof ChordQuality q) {
                updateEditingBarQuality(q);
            }
        });
        combosRow.add(editorQualityCombo);

        JLabel vLbl = new JLabel("Voicing:");
        vLbl.setFont(StudioTheme.FONT_UI_SM);
        vLbl.setForeground(StudioTheme.MUTED);
        combosRow.add(vLbl);

        editorVoicingCombo = new JComboBox<>(VoicingStyle.values());
        editorVoicingCombo.setFont(StudioTheme.FONT_UI_SM);
        editorVoicingCombo.setBackground(StudioTheme.BG);
        editorVoicingCombo.setForeground(StudioTheme.FG);
        editorVoicingCombo.setFocusable(false);
        editorVoicingCombo.setRenderer(new VoicingRenderer());
        editorVoicingCombo.addActionListener(e -> {
            if (!updatingUi && editorVoicingCombo.getSelectedItem() instanceof VoicingStyle vs) {
                updateEditingBarVoicing(vs);
            }
        });
        combosRow.add(editorVoicingCombo);

        edBody.add(combosRow);
        editorPanel.add(edBody, BorderLayout.CENTER);
        centerWrap.add(editorPanel, BorderLayout.CENTER);

        add(centerWrap, BorderLayout.CENTER);

        rebuildLeds();
    }

    @Override
    public JComponent getHeaderSubComponent() {
        return headerSub;
    }

    @Override
    public void onModeShown() {
        // Reload custom chords if user sent a progression from Aulas or Grade.
        List<SavedChordEntry> saved = controller.getCustomMetroChords();
        if (!saved.isEmpty() && (selectedProgId.equals(CUSTOM_ID) || !saved.equals(bars))) {
            bars.clear();
            bars.addAll(saved);
            selectedProgId = CUSTOM_ID;
            activeBarIdx = 0;
        }
        refresh();
    }

    @Override
    public void onModeHidden() {
        stopPlayback();
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (repeat) {
            return false;
        }
        if (keyCode == KeyEvent.VK_SPACE) {
            togglePlay();
            return true;
        }
        return false;
    }

    @Override
    public void refresh() {
        updatingUi = true;
        try {
            for (int i = 0; i < progCombo.getItemCount(); i++) {
                if (progCombo.getItemAt(i).id().equals(selectedProgId)) {
                    progCombo.setSelectedIndex(i);
                    break;
                }
            }
            bpmSlider.setValue(bpm);
            bpmReadout.setText(bpm + " BPM");
            addBarBtn.setEnabled(bars.size() < MAX_BARS);
            removeBarBtn.setEnabled(bars.size() > 1);

            rebuildBarsGrid();
            refreshEditor();
            refreshBarVisuals();
            syncDock();
        } finally {
            updatingUi = false;
        }
    }

    private void rebuildLeds() {
        ledsPanel.removeAll();
        beatLeds.clear();
        for (int i = 0; i < beatsPerBar; i++) {
            BeatLed led = new BeatLed();
            beatLeds.add(led);
            ledsPanel.add(led);
        }
        ledsPanel.revalidate();
        ledsPanel.repaint();
    }

    private void rebuildBarsGrid() {
        barsGrid.removeAll();
        cellRefs.clear();
        for (int i = 0; i < bars.size(); i++) {
            final int idx = i;
            VoicedChord chord = chordForBar(i);

            JPanel card = new JPanel(new BorderLayout(0, 6));
            card.setBackground(StudioTheme.CARD);
            card.setPreferredSize(new Dimension(170, 128));
            card.setMinimumSize(new Dimension(140, 120));
            card.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER, 1));

            JPanel topAccent = new JPanel();
            topAccent.setBackground(StudioTheme.BORDER);
            topAccent.setPreferredSize(new Dimension(0, 3));
            card.add(topAccent, BorderLayout.NORTH);

            JPanel body = new JPanel(new BorderLayout(0, 4));
            body.setOpaque(false);
            body.setBorder(BorderFactory.createEmptyBorder(8, 10, 6, 10));

            JPanel head = new JPanel(new BorderLayout(4, 0));
            head.setOpaque(false);
            JLabel numAndRoman = new JLabel(String.valueOf(i + 1) + " · " + degreeLabelForBar(i));
            numAndRoman.setFont(StudioTheme.FONT_MONO_BOLD);
            numAndRoman.setForeground(StudioTheme.MUTED);
            head.add(numAndRoman, BorderLayout.WEST);

            JPanel headRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
            headRight.setOpaque(false);

            JLabel proxBadge = new JLabel("PRÓX");
            proxBadge.setFont(StudioTheme.FONT_MONO_BOLD);
            proxBadge.setForeground(StudioTheme.BG);
            proxBadge.setBackground(StudioTheme.WARNING);
            proxBadge.setOpaque(true);
            proxBadge.setBorder(BorderFactory.createEmptyBorder(1, 5, 1, 5));
            proxBadge.setVisible(false);
            headRight.add(proxBadge);

            JButton editBtn = StudioComponents.iconButton(StudioIcons.edit(StudioTheme.MUTED), "Editar compasso " + (i + 1));
            editBtn.setPreferredSize(new Dimension(24, 24));
            editBtn.addActionListener(e -> openEditor(idx));
            headRight.add(editBtn);

            head.add(headRight, BorderLayout.EAST);
            body.add(head, BorderLayout.NORTH);

            JPanel mid = new JPanel();
            mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
            mid.setOpaque(false);
            JLabel symLbl = new JLabel(StudioComponents.formatChordHtml(chord.symbol(), 22));
            symLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            JLabel notesLbl = new JLabel(String.join(" · ", chord.noteNames()));
            notesLbl.setFont(StudioTheme.FONT_MONO);
            notesLbl.setForeground(StudioTheme.MUTED);
            notesLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            mid.add(symLbl);
            mid.add(Box.createVerticalStrut(3));
            mid.add(notesLbl);
            body.add(mid, BorderLayout.CENTER);

            BarProgressStrip strip = new BarProgressStrip();
            body.add(strip, BorderLayout.SOUTH);

            card.add(body, BorderLayout.CENTER);
            barsGrid.add(card);
            cellRefs.add(new BarCellRefs(card, topAccent, proxBadge, numAndRoman, symLbl, notesLbl, strip));
        }
        barsGrid.revalidate();
        barsGrid.repaint();
    }

    private void refreshBarVisuals() {
        int nextBarIdx = bars.isEmpty() ? 0 : (activeBarIdx + 1) % bars.size();
        boolean showProx = playing && !inCountIn && currentBeat == beatsPerBar - 1 && bars.size() > 1;

        for (int i = 0; i < cellRefs.size(); i++) {
            BarCellRefs ref = cellRefs.get(i);
            boolean active = (i == activeBarIdx) && (!playing || !inCountIn);
            boolean upcoming = showProx && (i == nextBarIdx);

            if (active && playing) {
                ref.card().setBackground(StudioTheme.surfaceTint(StudioTheme.CARD, StudioTheme.PRIMARY, 0.20f));
                ref.card().setBorder(BorderFactory.createLineBorder(StudioTheme.PRIMARY, 1));
                ref.topAccent().setBackground(StudioTheme.PRIMARY);
                ref.romanLabel().setForeground(StudioTheme.PRIMARY);
                ref.proxBadge().setVisible(false);
            } else if (upcoming) {
                ref.card().setBackground(StudioTheme.surfaceTint(StudioTheme.CARD, StudioTheme.WARNING, 0.14f));
                ref.card().setBorder(BorderFactory.createLineBorder(StudioTheme.WARNING, 1));
                ref.topAccent().setBackground(StudioTheme.WARNING);
                ref.romanLabel().setForeground(StudioTheme.WARNING);
                ref.proxBadge().setVisible(true);
            } else {
                ref.card().setBackground(playing ? StudioTheme.SIDEBAR : StudioTheme.CARD);
                ref.card().setBorder(BorderFactory.createLineBorder(i == activeBarIdx ? StudioTheme.BORDER_STRONG : StudioTheme.BORDER, 1));
                ref.topAccent().setBackground(StudioTheme.BORDER);
                ref.romanLabel().setForeground(StudioTheme.MUTED);
                ref.proxBadge().setVisible(false);
            }
            if (!playing || i != activeBarIdx || inCountIn) {
                ref.progressStrip().setProgress(0.0);
            }
        }

        for (int i = 0; i < beatLeds.size(); i++) {
            BeatLed led = beatLeds.get(i);
            if (!playing) {
                led.setColor(StudioTheme.BORDER_STRONG);
            } else if (i == currentBeat) {
                if (inCountIn) {
                    led.setColor(StudioTheme.WARNING);
                } else {
                    led.setColor(i == 0 ? StudioTheme.PRIMARY : StudioTheme.SUCCESS);
                }
            } else {
                led.setColor(StudioTheme.BG);
            }
        }
    }

    private void syncDock() {
        if (bars.isEmpty()) {
            return;
        }
        int safeBar = Math.max(0, Math.min(bars.size() - 1, activeBarIdx));
        VoicedChord active = chordForBar(safeBar);
        boolean showPreview = playing && !inCountIn && currentBeat == beatsPerBar - 1 && bars.size() > 1;
        Set<Integer> previewSet = Collections.emptySet();
        String readout = active.symbol() + "  ·  " + active.formula();
        if (showPreview) {
            VoicedChord next = chordForBar((safeBar + 1) % bars.size());
            previewSet = new HashSet<>();
            for (int m : next.midiNotes()) {
                previewSet.add(m);
            }
            readout = active.symbol() + "  ->  Próx: " + next.symbol();
        }
        pianoDock.setState(
                active,
                readout,
                "roles",
                PianoDockPanel.buildRoleColorMap(active),
                previewSet,
                Collections.emptySet(),
                controller.isShowPianoQwerty()
        );
    }

    private void togglePlay() {
        if (playing) {
            stopPlayback();
        } else {
            startPlayback();
        }
    }

    private void startPlayback() {
        if (bars.isEmpty()) {
            return;
        }
        playing = true;
        activeBarIdx = 0;
        currentBeat = 0;
        inCountIn = countInEnabled;
        lastCountInBeat = -1;
        lastScheduledBeat = -1;
        barStartNs = System.nanoTime();

        playBtn.setText("Pausar");
        playBtn.setIcon(StudioIcons.pause(StudioTheme.PRIMARY_FG));
        statusLabel.setText(inCountIn ? "Contagem inicial..." : "Tocando compasso 1 de " + bars.size());

        // Trigger initial beat immediately.
        if (inCountIn) {
            lastCountInBeat = 0;
            if (clickEnabled) {
                controller.playClick(true);
            }
        } else {
            lastScheduledBeat = 0;
            triggerBeatAudio(0, true);
        }
        refreshBarVisuals();
        syncDock();
        playbackTimer.start();
    }

    private void stopPlayback() {
        playbackTimer.stop();
        playing = false;
        inCountIn = false;
        currentBeat = 0;
        lastCountInBeat = -1;
        lastScheduledBeat = -1;
        playBtn.setText("Play");
        playBtn.setIcon(StudioIcons.play(StudioTheme.PRIMARY_FG));
        statusLabel.setText("Espaço inicia ou pausa. Clique no lápis de um compasso para editar.");
        refreshBarVisuals();
        syncDock();
    }

    private void resyncTimerAfterTempoChange() {
        long beatNs = beatDurationNs();
        long elapsedInBeat = currentBeat * beatNs;
        barStartNs = System.nanoTime() - elapsedInBeat;
    }

    private void onTick() {
        if (!playing || bars.isEmpty()) {
            return;
        }
        long beatNs = beatDurationNs();
        long barNs = beatNs * beatsPerBar;
        long elapsed = System.nanoTime() - barStartNs;

        if (elapsed >= barNs) {
            barStartNs += barNs * (elapsed / barNs);
            elapsed = System.nanoTime() - barStartNs;
            if (inCountIn) {
                inCountIn = false;
                activeBarIdx = 0;
                currentBeat = 0;
                lastScheduledBeat = 0;
                statusLabel.setText("Tocando compasso 1 de " + bars.size());
                triggerBeatAudio(0, true);
                refreshBarVisuals();
                syncDock();
            } else {
                activeBarIdx = (activeBarIdx + 1) % bars.size();
                currentBeat = 0;
                lastScheduledBeat = 0;
                statusLabel.setText("Tocando compasso " + (activeBarIdx + 1) + " de " + bars.size());
                triggerBeatAudio(0, true);
                refreshBarVisuals();
                syncDock();
            }
        }

        int beatIdx = (int) Math.min(beatsPerBar - 1, Math.max(0L, elapsed / beatNs));
        if (inCountIn) {
            if (beatIdx != lastCountInBeat) {
                lastCountInBeat = beatIdx;
                currentBeat = beatIdx;
                if (clickEnabled) {
                    controller.playClick(beatIdx == 0);
                }
                statusLabel.setText("Contagem: " + (beatIdx + 1) + " / " + beatsPerBar);
                refreshBarVisuals();
            }
            return;
        }

        if (beatIdx != lastScheduledBeat) {
            lastScheduledBeat = beatIdx;
            currentBeat = beatIdx;
            triggerBeatAudio(beatIdx, false);
            refreshBarVisuals();
            syncDock();
        }

        // Update ONLY the active bar progress strip for smooth 60fps rendering.
        double progress = Math.max(0.0, Math.min(1.0, (double) elapsed / (double) barNs));
        if (activeBarIdx >= 0 && activeBarIdx < cellRefs.size()) {
            BarProgressStrip strip = cellRefs.get(activeBarIdx).progressStrip();
            strip.setProgress(progress);
        }
    }

    private void triggerBeatAudio(int beatIdx, boolean barStart) {
        if (clickEnabled) {
            controller.playClick(beatIdx == 0);
        }
        if (barStart && chordEnabled && activeBarIdx >= 0 && activeBarIdx < bars.size()) {
            VoicedChord ch = chordForBar(activeBarIdx);
            double barSec = (60.0 / bpm) * beatsPerBar;
            controller.playChordMidis(ch.midiNotes(), Math.max(0.5, barSec * 0.92), controller.isArpeggio());
        }
    }

    private long beatDurationNs() {
        return Math.round((60.0 / Math.max(MIN_BPM, Math.min(MAX_BPM, bpm))) * 1_000_000_000.0);
    }

    private void selectProgression(String id) {
        boolean wasPlaying = playing;
        if (wasPlaying) {
            stopPlayback();
        }
        selectedProgId = id;
        activeBarIdx = 0;
        editingBarIdx = -1;
        editorPanel.setVisible(false);

        if (CUSTOM_ID.equals(id)) {
            bars.clear();
            List<SavedChordEntry> saved = controller.getCustomMetroChords();
            if (!saved.isEmpty()) {
                bars.addAll(saved);
            } else {
                loadPresetIntoBars(presets.get(0));
            }
        } else {
            for (Progression p : presets) {
                if (p.id().equals(id)) {
                    loadPresetIntoBars(p);
                    bpm = Math.max(MIN_BPM, Math.min(MAX_BPM, p.bpm()));
                    break;
                }
            }
        }
        refresh();
    }

    private void loadPresetIntoBars(Progression p) {
        bars.clear();
        for (ProgChord pc : p.chords()) {
            HarmonicFunction fn = CurriculumCatalog.detectHarmonicFunction(pc.degreeOffset(), pc.quality());
            bars.add(new SavedChordEntry(pc.degreeOffset(), pc.quality().key(), VoicingStyle.ABERTO.name(), fn.name()));
        }
    }

    private void addBar() {
        if (bars.size() >= MAX_BARS) {
            return;
        }
        SavedChordEntry last = bars.isEmpty()
                ? new SavedChordEntry(0, ChordQuality.MAJ9.key(), VoicingStyle.ABERTO.name(), HarmonicFunction.TONIC.name())
                : bars.get(bars.size() - 1).copy();
        bars.add(last);
        persistCustomBars();
        refresh();
    }

    private void removeLastBar() {
        if (bars.size() <= 1) {
            return;
        }
        bars.remove(bars.size() - 1);
        if (activeBarIdx >= bars.size()) {
            activeBarIdx = bars.size() - 1;
        }
        if (editingBarIdx >= bars.size()) {
            editingBarIdx = -1;
            editorPanel.setVisible(false);
        }
        persistCustomBars();
        refresh();
    }

    private void openEditor(int barIdx) {
        if (barIdx < 0 || barIdx >= bars.size()) {
            return;
        }
        editingBarIdx = barIdx;
        editorPanel.setVisible(true);
        refreshEditor();
        revalidate();
        repaint();
    }

    private void refreshEditor() {
        if (editingBarIdx < 0 || editingBarIdx >= bars.size()) {
            return;
        }
        boolean prevGuard = updatingUi;
        updatingUi = true;
        try {
            SavedChordEntry entry = bars.get(editingBarIdx);
            int keyPc = controller.getKeyPc();
            AccidentalMode acc = controller.getAccidentalMode();
            int rootPc = NoteName.wrapPc(keyPc + entry.getOffset());

            editorTitleLabel.setText("EDITAR COMPASSO " + (editingBarIdx + 1));
            for (int pc = 0; pc < 12; pc++) {
                JButton rb = rootButtons[pc];
                rb.setText(NoteName.format(pc, acc));
                boolean sel = (pc == rootPc);
                rb.setBackground(sel ? StudioTheme.PRIMARY : StudioTheme.BG);
                rb.setForeground(sel ? StudioTheme.PRIMARY_FG : StudioTheme.FG);
                rb.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(sel ? StudioTheme.PRIMARY : StudioTheme.BORDER, 1),
                        BorderFactory.createEmptyBorder(6, 2, 6, 2)
                ));
            }
            editorQualityCombo.setSelectedItem(ChordQuality.fromKey(entry.getQualityKey()).orElse(ChordQuality.MAJ9));
            editorVoicingCombo.setSelectedItem(parseVoicing(entry.getVoicingName()));
        } finally {
            updatingUi = prevGuard;
        }
    }

    private void updateEditingBarRoot(int targetRootPc) {
        if (editingBarIdx < 0 || editingBarIdx >= bars.size()) {
            return;
        }
        int newOffset = NoteName.wrapPc(targetRootPc - controller.getKeyPc());
        SavedChordEntry e = bars.get(editingBarIdx);
        ChordQuality q = ChordQuality.fromKey(e.getQualityKey()).orElse(ChordQuality.MAJ9);
        HarmonicFunction fn = CurriculumCatalog.detectHarmonicFunction(newOffset, q);
        bars.set(editingBarIdx, new SavedChordEntry(newOffset, q.key(), e.getVoicingName(), fn.name()));
        persistCustomBars();
        refresh();
        controller.playChord(chordForBar(editingBarIdx));
    }

    private void updateEditingBarQuality(ChordQuality q) {
        if (editingBarIdx < 0 || editingBarIdx >= bars.size()) {
            return;
        }
        SavedChordEntry e = bars.get(editingBarIdx);
        HarmonicFunction fn = CurriculumCatalog.detectHarmonicFunction(e.getOffset(), q);
        bars.set(editingBarIdx, new SavedChordEntry(e.getOffset(), q.key(), e.getVoicingName(), fn.name()));
        persistCustomBars();
        refresh();
        controller.playChord(chordForBar(editingBarIdx));
    }

    private void updateEditingBarVoicing(VoicingStyle vs) {
        if (editingBarIdx < 0 || editingBarIdx >= bars.size()) {
            return;
        }
        SavedChordEntry e = bars.get(editingBarIdx);
        bars.set(editingBarIdx, new SavedChordEntry(e.getOffset(), e.getQualityKey(), vs.name(), e.getFuncId()));
        persistCustomBars();
        refresh();
        controller.playChord(chordForBar(editingBarIdx));
    }

    private void persistCustomBars() {
        selectedProgId = CUSTOM_ID;
        controller.setCustomMetroChords(bars);
    }

    private VoicedChord chordForBar(int idx) {
        SavedChordEntry e = bars.get(idx);
        int rootPc = NoteName.wrapPc(controller.getKeyPc() + e.getOffset());
        ChordQuality q = ChordQuality.fromKey(e.getQualityKey()).orElse(ChordQuality.MAJ9);
        VoicingStyle vs = parseVoicing(e.getVoicingName());
        return VoicingEngine.applyVoicing(
                rootPc, q, vs, controller.getAccidentalMode(), controller.getNotationStyle(), degreeLabelForBar(idx), null
        );
    }

    private String degreeLabelForBar(int idx) {
        SavedChordEntry e = bars.get(idx);
        return switch (NoteName.wrapPc(e.getOffset())) {
            case 0 -> "I";
            case 1 -> "bII";
            case 2 -> "ii";
            case 3 -> "bIII";
            case 4 -> "iii";
            case 5 -> "IV";
            case 6 -> "bV";
            case 7 -> "V";
            case 8 -> "bVI";
            case 9 -> "vi";
            case 10 -> "bVII";
            case 11 -> "vii";
            default -> "";
        };
    }

    private static VoicingStyle parseVoicing(String raw) {
        if (raw == null || raw.isBlank()) {
            return VoicingStyle.ABERTO;
        }
        try {
            return VoicingStyle.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return VoicingStyle.ABERTO;
        }
    }

    private static JButton compactToggle(String text, boolean initialOn) {
        JButton b = StudioComponents.studioButton(text, null);
        b.setFont(StudioTheme.FONT_UI_SM);
        StudioComponents.setToggleOn(b, initialOn);
        return b;
    }

    @SuppressWarnings("serial")
    private static final class BeatLed extends JComponent {
        private Color color = StudioTheme.BORDER_STRONG;

        private BeatLed() {
            setPreferredSize(new Dimension(12, 12));
        }

        private void setColor(Color c) {
            if (!Objects.equals(this.color, c)) {
                this.color = c;
                repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                g2.setColor(color);
                g2.fillOval(1, 1, getWidth() - 2, getHeight() - 2);
                g2.setColor(StudioTheme.BORDER_STRONG);
                g2.setStroke(StudioTheme.STROKE_1);
                g2.drawOval(1, 1, getWidth() - 2, getHeight() - 2);
            } finally {
                g2.dispose();
            }
        }
    }

    @SuppressWarnings("serial")
    private static final class BarProgressStrip extends JComponent {
        private double progress;
        private int lastFilledPx = -1;

        private BarProgressStrip() {
            setPreferredSize(new Dimension(100, 5));
        }

        private void setProgress(double value) {
            double clamped = Math.max(0.0, Math.min(1.0, value));
            this.progress = clamped;
            int w = getWidth();
            int newPx = clamped <= 0.0 ? 0 : (int) Math.round(w * clamped);
            if (newPx == lastFilledPx) {
                return;
            }
            int oldPx = Math.max(0, lastFilledPx);
            lastFilledPx = newPx;
            int x = Math.min(oldPx, newPx);
            int dirtyW = Math.abs(newPx - oldPx) + 1;
            repaint(x, 0, dirtyW, getHeight());
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            int filled = progress <= 0.0 ? 0 : (int) Math.round(w * progress);
            lastFilledPx = filled;
            g.setColor(StudioTheme.BG);
            g.fillRect(0, 0, w, h);
            if (filled > 0) {
                g.setColor(StudioTheme.PRIMARY);
                g.fillRect(0, 0, filled, h);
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

    @SuppressWarnings("serial")
    private final class QualityRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus
        ) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            setFont(StudioTheme.FONT_UI_SM);
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            if (value instanceof ChordQuality q) {
                String suffix = q.suffix(controller.getNotationStyle());
                setText(suffix.isEmpty() ? "Maior (tríade)" : suffix + "  ·  " + q.formula());
            }
            setBackground(isSelected ? StudioTheme.ACCENT : StudioTheme.CARD);
            setForeground(StudioTheme.FG);
            return this;
        }
    }

    @SuppressWarnings("serial")
    private static final class VoicingRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus
        ) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            setFont(StudioTheme.FONT_UI_SM);
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            if (value instanceof VoicingStyle vs) {
                setText(vs.label());
            }
            setBackground(isSelected ? StudioTheme.ACCENT : StudioTheme.CARD);
            setForeground(StudioTheme.FG);
            return this;
        }
    }
}
