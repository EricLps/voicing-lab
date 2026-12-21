package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordDetector;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.TrailTier;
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
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;

/**
 * Mode 4: Live chord input & detector with 3-tier 18-chord note trail, circular
 * pitch-class feedback badges, sustain/hint/auto toggles, and persisted discoveries.
 */
@SuppressWarnings("serial")
public final class InputPanel extends JPanel implements ModeView {

    private static final int MAX_HISTORY = 100;
    private static final int RANDOM_TRAIL = -1;
    private static final int AUTO_NEXT_MS = 1100;

    private final AppController controller;
    private final PianoDockPanel pianoDock;
    private final BiConsumer<Integer, ChordQuality> sendToArpeggio;
    private final List<TrailTier> tiers;
    private final Random rng = new Random();

    private final JPanel headerSub;
    private final JComboBox<TrailItem> trailCombo;

    private final JButton[] tierButtons;
    private final JLabel totalProgressLabel;
    private final JProgressBar totalProgressBar;
    private final JPanel chordRailPanel;

    private final JButton listenBtn;
    private final JButton hintBtn;
    private final JButton sustainBtn;
    private final JButton autoBtn;

    private final JLabel eyebrowLabel;
    private final JLabel symbolLabel;
    private final JLabel formulaLabel;
    private final JPanel badgesPanel;
    private final JLabel statusLabel;
    private final JLabel detectedLabel;

    private final JPanel postMatchRow;
    private final JPanel unmatchedRow;
    private final JButton prevBtn;

    private final TreeSet<Integer> activeMidis = new TreeSet<>();
    private final Deque<ChallengeRef> history = new ArrayDeque<>();
    private final Timer autoNextTimer;

    private int trailMode; // 0..11 fixed root, or RANDOM_TRAIL
    private int tierIndex; // 0..2
    private int chordIndex; // 0..5
    private int targetRootPc;
    private ChordQuality targetQuality = ChordQuality.MAJ;
    private boolean hintOn;
    private boolean sustainOn = true;
    private boolean autoAdvance;
    private boolean matched;
    private boolean updatingUi;
    private AccidentalMode lastComboAcc;

    private record TrailItem(int pc, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record ChallengeRef(int rootPc, int tierIdx, int chordIdx) {
    }

    public InputPanel(
            AppController controller,
            PianoDockPanel pianoDock,
            BiConsumer<Integer, ChordQuality> sendToArpeggio
    ) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");
        this.sendToArpeggio = sendToArpeggio;
        this.tiers = CurriculumCatalog.trailTiers();
        this.trailMode = controller.getKeyPc();
        this.targetRootPc = this.trailMode;
        this.targetQuality = tiers.get(0).qualities().get(0);

        autoNextTimer = new Timer(AUTO_NEXT_MS, e -> {
            if (matched) {
                advanceNext(false);
            }
        });
        autoNextTimer.setRepeats(false);

        setLayout(new BorderLayout(0, 12));
        setBackground(StudioTheme.CONTENT);
        setBorder(BorderFactory.createEmptyBorder(14, 20, 16, 20));

        // --- Header Sub-component: Trail selector ---
        headerSub = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        headerSub.setBackground(StudioTheme.SIDEBAR);
        trailCombo = new JComboBox<>();
        trailCombo.setFont(StudioTheme.FONT_UI_SM);
        trailCombo.setBackground(StudioTheme.CARD);
        trailCombo.setForeground(StudioTheme.FG);
        trailCombo.setFocusable(false);
        trailCombo.setPreferredSize(new Dimension(170, 28));
        trailCombo.setRenderer(new MatteRenderer());
        trailCombo.addActionListener(e -> {
            if (!updatingUi && trailCombo.getSelectedItem() instanceof TrailItem item) {
                selectTrail(item.pc());
            }
        });
        headerSub.add(trailCombo);

        // --- North: 3-Tier Trail Card ---
        JPanel trailCard = new JPanel(new BorderLayout(0, 8));
        trailCard.setBackground(StudioTheme.CARD);
        trailCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        JPanel tierBar = new JPanel(new BorderLayout(12, 0));
        tierBar.setBackground(StudioTheme.CARD);

        JPanel tabsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        tabsRow.setBackground(StudioTheme.CARD);
        tierButtons = new JButton[tiers.size()];
        for (int i = 0; i < tiers.size(); i++) {
            final int idx = i;
            JButton tb = StudioComponents.studioButton(tiers.get(i).name() + " 0/6", null);
            tb.setFont(StudioTheme.FONT_UI_SM);
            tb.addActionListener(e -> {
                pushHistory();
                tierIndex = idx;
                chordIndex = 0;
                loadTargetFromTrail();
                refresh();
            });
            tierButtons[i] = tb;
            tabsRow.add(tb);
        }
        tierBar.add(tabsRow, BorderLayout.WEST);

        JPanel totalWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        totalWrap.setBackground(StudioTheme.CARD);
        totalProgressLabel = new JLabel("0/18");
        totalProgressLabel.setFont(StudioTheme.FONT_MONO_BOLD);
        totalProgressLabel.setForeground(StudioTheme.FG);
        totalWrap.add(totalProgressLabel);

        totalProgressBar = new JProgressBar(0, 18);
        totalProgressBar.setPreferredSize(new Dimension(110, 6));
        totalProgressBar.setBackground(StudioTheme.BG);
        totalProgressBar.setForeground(StudioTheme.SUCCESS);
        totalProgressBar.setBorderPainted(false);
        totalWrap.add(totalProgressBar);
        tierBar.add(totalWrap, BorderLayout.EAST);

        trailCard.add(tierBar, BorderLayout.NORTH);

        chordRailPanel = new JPanel(new GridLayout(1, 6, 6, 0));
        chordRailPanel.setBackground(StudioTheme.CARD);
        trailCard.add(chordRailPanel, BorderLayout.CENTER);

        add(trailCard, BorderLayout.NORTH);

        // --- Center: Action Bar + Hero Chord Card ---
        JPanel centerCol = new JPanel();
        centerCol.setLayout(new BoxLayout(centerCol, BoxLayout.Y_AXIS));
        centerCol.setBackground(StudioTheme.CONTENT);

        JPanel actionBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        actionBar.setBackground(StudioTheme.CONTENT);

        listenBtn = StudioComponents.primaryButton("Ouvir", StudioIcons.play(StudioTheme.PRIMARY_FG));
        listenBtn.addActionListener(e -> playTargetChord());

        hintBtn = StudioComponents.studioButton("Dica", StudioIcons.eye(StudioTheme.MUTED));
        hintBtn.addActionListener(e -> {
            hintOn = !hintOn;
            refresh();
        });

        sustainBtn = StudioComponents.studioButton("Sustain", null);
        sustainBtn.addActionListener(e -> {
            sustainOn = !sustainOn;
            StudioComponents.setToggleOn(sustainBtn, sustainOn);
            if (!sustainOn && !matched) {
                activeMidis.clear();
                refreshFeedback();
            }
        });

        autoBtn = StudioComponents.studioButton("Auto", null);
        autoBtn.setToolTipText("Avança automaticamente após acertar o acorde");
        autoBtn.addActionListener(e -> {
            autoAdvance = !autoAdvance;
            StudioComponents.setToggleOn(autoBtn, autoAdvance);
        });

        actionBar.add(listenBtn);
        actionBar.add(hintBtn);
        actionBar.add(sustainBtn);
        actionBar.add(autoBtn);
        actionBar.setAlignmentX(Component.CENTER_ALIGNMENT);
        centerCol.add(actionBar);
        centerCol.add(Box.createVerticalStrut(12));

        // Hero chord card
        JPanel heroCard = new JPanel();
        heroCard.setLayout(new BoxLayout(heroCard, BoxLayout.Y_AXIS));
        heroCard.setBackground(StudioTheme.CARD);
        heroCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(22, 24, 20, 24)
        ));
        heroCard.setAlignmentX(Component.CENTER_ALIGNMENT);
        heroCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 340));

        eyebrowLabel = new JLabel("", SwingConstants.CENTER);
        eyebrowLabel.setFont(StudioTheme.FONT_MONO_BOLD);
        eyebrowLabel.setForeground(StudioTheme.MUTED);
        eyebrowLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        heroCard.add(eyebrowLabel);
        heroCard.add(Box.createVerticalStrut(6));

        symbolLabel = new JLabel("", SwingConstants.CENTER);
        symbolLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        heroCard.add(symbolLabel);
        heroCard.add(Box.createVerticalStrut(4));

        formulaLabel = new JLabel("", SwingConstants.CENTER);
        formulaLabel.setFont(StudioTheme.FONT_MONO);
        formulaLabel.setForeground(StudioTheme.CHART3);
        formulaLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        heroCard.add(formulaLabel);
        heroCard.add(Box.createVerticalStrut(14));

        badgesPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        badgesPanel.setBackground(StudioTheme.CARD);
        badgesPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        heroCard.add(badgesPanel);
        heroCard.add(Box.createVerticalStrut(14));

        statusLabel = new JLabel("", SwingConstants.CENTER);
        statusLabel.setFont(StudioTheme.FONT_UI_BOLD);
        statusLabel.setForeground(StudioTheme.MUTED);
        statusLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        heroCard.add(statusLabel);
        heroCard.add(Box.createVerticalStrut(4));

        detectedLabel = new JLabel("", SwingConstants.CENTER);
        detectedLabel.setFont(StudioTheme.FONT_MONO);
        detectedLabel.setForeground(StudioTheme.MUTED);
        detectedLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        heroCard.add(detectedLabel);
        heroCard.add(Box.createVerticalStrut(16));

        // Post-match buttons
        postMatchRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        postMatchRow.setBackground(StudioTheme.CARD);
        postMatchRow.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton nextTrailBtn = StudioComponents.primaryButton("Próximo na trilha", StudioIcons.chevR(StudioTheme.PRIMARY_FG));
        nextTrailBtn.setHorizontalTextPosition(SwingConstants.LEFT);
        nextTrailBtn.addActionListener(e -> advanceNext(false));
        postMatchRow.add(nextTrailBtn);

        JButton arpBtn = StudioComponents.studioButton("Dedilhado", StudioIcons.arrowUR(StudioTheme.CHART3));
        arpBtn.addActionListener(e -> {
            if (sendToArpeggio != null) {
                sendToArpeggio.accept(targetRootPc, targetQuality);
            } else {
                controller.switchMode(ModeId.ARPEGGIO);
            }
        });
        postMatchRow.add(arpBtn);

        JButton addProgBtn = StudioComponents.studioButton("+ Minha Progressão", StudioIcons.plus(StudioTheme.SUCCESS));
        addProgBtn.addActionListener(e -> addCurrentToCustomMetronome());
        postMatchRow.add(addProgBtn);
        heroCard.add(postMatchRow);

        // Unmatched bottom buttons
        unmatchedRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        unmatchedRow.setBackground(StudioTheme.CARD);
        unmatchedRow.setAlignmentX(Component.CENTER_ALIGNMENT);

        prevBtn = StudioComponents.studioButton("Anterior", StudioIcons.chevL(StudioTheme.FG));
        prevBtn.addActionListener(e -> goPrevious());
        unmatchedRow.add(prevBtn);

        JButton clearBtn = StudioComponents.studioButton("Limpar notas", StudioIcons.close(StudioTheme.MUTED));
        clearBtn.addActionListener(e -> {
            activeMidis.clear();
            pianoDock.clearPressedKeys();
            refreshFeedback();
        });
        unmatchedRow.add(clearBtn);

        JButton skipBtn = StudioComponents.studioButton("Pular", StudioIcons.chevR(StudioTheme.MUTED));
        skipBtn.setHorizontalTextPosition(SwingConstants.LEFT);
        skipBtn.addActionListener(e -> advanceNext(true));
        unmatchedRow.add(skipBtn);
        heroCard.add(unmatchedRow);

        centerCol.add(heroCard);
        add(centerCol, BorderLayout.CENTER);

        rebuildTrailCombo();
        loadTargetFromTrail();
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
        autoNextTimer.stop();
    }

    @Override
    public void onMidiNoteOn(int midi, int velocity) {
        if (midi < 0 || midi > 127) {
            return;
        }
        if (matched && !sustainOn) {
            activeMidis.clear();
            matched = false;
        }
        if (sustainOn && activeMidis.contains(midi)) {
            activeMidis.remove(midi);
        } else {
            activeMidis.add(midi);
        }
        refreshFeedback();
    }

    @Override
    public void onMidiNoteOff(int midi) {
        if (!sustainOn && !matched) {
            activeMidis.remove(midi);
            refreshFeedback();
        }
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (repeat) {
            return false;
        }
        return switch (keyCode) {
            case KeyEvent.VK_SPACE -> {
                playTargetChord();
                yield true;
            }
            case KeyEvent.VK_RIGHT -> {
                advanceNext(!matched);
                yield true;
            }
            case KeyEvent.VK_LEFT -> {
                goPrevious();
                yield true;
            }
            default -> false;
        };
    }

    @Override
    public void refresh() {
        updatingUi = true;
        try {
            rebuildTrailCombo();
            AccidentalMode acc = controller.getAccidentalMode();
            NotationStyle not = controller.getNotationStyle();

            int activeRootKey = (trailMode == RANDOM_TRAIL) ? targetRootPc : trailMode;
            Map<String, List<String>> discovered = controller.getDiscoveredChords();
            List<String> keysForRoot = discovered.getOrDefault(String.valueOf(activeRootKey), List.of());

            int totalDone = 0;
            for (int t = 0; t < tiers.size(); t++) {
                TrailTier tier = tiers.get(t);
                int tierDone = 0;
                for (ChordQuality q : tier.qualities()) {
                    if (keysForRoot.contains(q.key())) {
                        tierDone++;
                    }
                }
                totalDone += tierDone;
                tierButtons[t].setText(tier.name() + " " + tierDone + "/" + tier.qualities().size());
                StudioComponents.setToggleOn(tierButtons[t], t == tierIndex);
            }
            totalProgressLabel.setText(totalDone + "/18");
            totalProgressBar.setValue(totalDone);

            // Rebuild 6-card rail for active tier
            chordRailPanel.removeAll();
            TrailTier currentTier = tiers.get(tierIndex);
            for (int i = 0; i < currentTier.qualities().size(); i++) {
                final int idx = i;
                ChordQuality q = currentTier.qualities().get(i);
                int cardRoot = (trailMode == RANDOM_TRAIL) ? targetRootPc : trailMode;
                boolean done = keysForRoot.contains(q.key());
                boolean active = (i == chordIndex);

                JButton card = new JButton();
                card.setLayout(new BorderLayout(4, 0));
                card.setFocusPainted(false);
                card.setOpaque(true);
                card.setContentAreaFilled(true);
                card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                card.setBackground(active
                        ? StudioTheme.surfaceTint(StudioTheme.BG, StudioTheme.PRIMARY, 0.24f)
                        : (done ? StudioTheme.surfaceTint(StudioTheme.BG, StudioTheme.SUCCESS, 0.14f) : StudioTheme.BG));
                card.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                active ? StudioTheme.PRIMARY : (done ? StudioTheme.SUCCESS : StudioTheme.BORDER), 1
                        ),
                        BorderFactory.createEmptyBorder(7, 8, 7, 8)
                ));

                JLabel sym = new JLabel(StudioComponents.formatChordHtml(q.formatSymbol(cardRoot, acc, not), 13));
                card.add(sym, BorderLayout.CENTER);
                if (done) {
                    card.add(new JLabel(StudioIcons.check(StudioTheme.SUCCESS)), BorderLayout.EAST);
                }

                card.addActionListener(e -> {
                    pushHistory();
                    chordIndex = idx;
                    loadTargetFromTrail();
                    refresh();
                });
                chordRailPanel.add(card);
            }
            chordRailPanel.revalidate();
            chordRailPanel.repaint();

            StudioComponents.setToggleOn(hintBtn, hintOn);
            hintBtn.setIcon(hintOn ? StudioIcons.eye(StudioTheme.PRIMARY) : StudioIcons.eyeOff(StudioTheme.MUTED));
            StudioComponents.setToggleOn(sustainBtn, sustainOn);
            StudioComponents.setToggleOn(autoBtn, autoAdvance);

            String trailLabel = (trailMode == RANDOM_TRAIL)
                    ? "Aleatório"
                    : "Trilha do " + NoteName.format(trailMode, acc);
            int globalNum = tierIndex * 6 + chordIndex + 1;
            eyebrowLabel.setText(trailLabel + "  ·  " + currentTier.name() + "  ·  " + globalNum + " de 18");

            String targetSymbol = targetQuality.formatSymbol(targetRootPc, acc, not);
            symbolLabel.setText(StudioComponents.formatChordHtml(targetSymbol, 46));
            formulaLabel.setText(targetQuality.formula());

            prevBtn.setEnabled(!history.isEmpty());
            refreshFeedback();
        } finally {
            updatingUi = false;
        }
    }

    private void refreshFeedback() {
        AccidentalMode acc = controller.getAccidentalMode();
        NotationStyle not = controller.getNotationStyle();

        Set<Integer> targetPcs = new HashSet<>();
        for (int off : targetQuality.uniquePitchClassOffsets()) {
            targetPcs.add(NoteName.wrapPc(targetRootPc + off));
        }
        Set<Integer> playedPcs = new HashSet<>();
        for (int midi : activeMidis) {
            playedPcs.add(NoteName.wrapPc(midi));
        }

        boolean nowMatched = !playedPcs.isEmpty() && playedPcs.equals(targetPcs);
        if (nowMatched && !matched) {
            matched = true;
            controller.playSuccessChime();
            markDiscovered(targetRootPc, targetQuality);
            if (autoAdvance) {
                autoNextTimer.restart();
            }
        } else if (!nowMatched && !matched) {
            autoNextTimer.stop();
        }

        // Circular pitch-class badges (target notes + extra wrong notes)
        badgesPanel.removeAll();
        for (int off : targetQuality.uniquePitchClassOffsets()) {
            int pc = NoteName.wrapPc(targetRootPc + off);
            boolean hit = playedPcs.contains(pc);
            String label = hit || hintOn || matched ? NoteName.format(pc, acc) : "?";
            Color bg = hit ? StudioTheme.SUCCESS : (hintOn ? StudioTheme.surfaceTint(StudioTheme.BG, StudioTheme.PRIMARY, 0.26f) : StudioTheme.BG);
            Color fg = hit ? StudioTheme.BG : (hintOn ? StudioTheme.FG : StudioTheme.MUTED);
            Color border = hit ? StudioTheme.SUCCESS : (hintOn ? StudioTheme.PRIMARY : StudioTheme.BORDER_STRONG);
            badgesPanel.add(new PitchBadge(label, bg, fg, border));
        }
        for (int pc : playedPcs) {
            if (!targetPcs.contains(pc)) {
                badgesPanel.add(new PitchBadge(NoteName.format(pc, acc), StudioTheme.ERROR, StudioTheme.PRIMARY_FG, StudioTheme.ERROR));
            }
        }
        badgesPanel.revalidate();
        badgesPanel.repaint();

        // Status text + live detection
        if (matched) {
            String sym = targetQuality.formatSymbol(targetRootPc, acc, not);
            statusLabel.setText("Correto! Você montou " + sym + ".");
            statusLabel.setForeground(StudioTheme.SUCCESS);
        } else if (activeMidis.isEmpty()) {
            statusLabel.setText("Toque as notas no teclado MIDI, teclado do PC ou piano abaixo.");
            statusLabel.setForeground(StudioTheme.MUTED);
        } else {
            int missing = 0;
            for (int pc : targetPcs) {
                if (!playedPcs.contains(pc)) {
                    missing++;
                }
            }
            int extras = 0;
            for (int pc : playedPcs) {
                if (!targetPcs.contains(pc)) {
                    extras++;
                }
            }
            if (extras > 0) {
                statusLabel.setText(extras + (extras == 1 ? " nota extra" : " notas extras") + " · faltam " + missing);
                statusLabel.setForeground(StudioTheme.WARNING);
            } else {
                statusLabel.setText("No caminho certo — faltam " + missing + (missing == 1 ? " nota." : " notas."));
                statusLabel.setForeground(StudioTheme.CHART3);
            }
        }

        if (activeMidis.size() >= 2) {
            Optional<String> det = ChordDetector.detectSymbolOnly(activeMidis, acc, not);
            detectedLabel.setText(det.map(sym -> "Detectado: " + sym).orElse(""));
        } else {
            detectedLabel.setText("");
        }

        postMatchRow.setVisible(matched);
        unmatchedRow.setVisible(!matched);

        // Update PianoDock: keep user's played notes highlighted green on match (never jump keys!)
        Map<Integer, PianoDockPanel.KeyColor> colorMap = new HashMap<>();
        if (hintOn && !matched) {
            VoicedChord hintChord = buildTargetVoicing();
            for (int m : hintChord.midiNotes()) {
                colorMap.put(m, new PianoDockPanel.KeyColor(StudioTheme.PRIMARY, null));
            }
        }
        for (int m : activeMidis) {
            int pc = NoteName.wrapPc(m);
            Color c;
            if (matched) {
                c = StudioTheme.SUCCESS;
            } else if (targetPcs.contains(pc)) {
                c = StudioTheme.SUCCESS;
            } else {
                c = StudioTheme.ERROR;
            }
            colorMap.put(m, new PianoDockPanel.KeyColor(c, null));
        }

        String readout = matched
                ? "Acertou: " + targetQuality.formatSymbol(targetRootPc, acc, not)
                : (activeMidis.isEmpty() ? "Aguardando notas..." : "Notas ativas: " + activeMidis.size());
        pianoDock.setState(
                null,
                readout,
                "input",
                colorMap,
                Collections.emptySet(),
                Collections.emptySet(),
                controller.isShowPianoQwerty()
        );
    }

    private void rebuildTrailCombo() {
        AccidentalMode acc = controller.getAccidentalMode();
        if (lastComboAcc != acc) {
            lastComboAcc = acc;
            trailCombo.removeAllItems();
            for (int pc = 0; pc < 12; pc++) {
                trailCombo.addItem(new TrailItem(pc, "Trilha do " + NoteName.format(pc, acc)));
            }
            trailCombo.addItem(new TrailItem(RANDOM_TRAIL, "Aleatório"));
        }

        for (int i = 0; i < trailCombo.getItemCount(); i++) {
            if (trailCombo.getItemAt(i).pc() == trailMode) {
                if (trailCombo.getSelectedIndex() != i) {
                    trailCombo.setSelectedIndex(i);
                }
                break;
            }
        }
    }

    private void selectTrail(int pc) {
        trailMode = pc;
        pushHistory();
        tierIndex = 0;
        chordIndex = 0;
        loadTargetFromTrail();
        refresh();
    }

    private void loadTargetFromTrail() {
        autoNextTimer.stop();
        activeMidis.clear();
        pianoDock.clearPressedKeys();
        matched = false;

        TrailTier tier = tiers.get(Math.max(0, Math.min(tiers.size() - 1, tierIndex)));
        int safeIdx = Math.max(0, Math.min(tier.qualities().size() - 1, chordIndex));
        targetQuality = tier.qualities().get(safeIdx);
        targetRootPc = (trailMode == RANDOM_TRAIL) ? rng.nextInt(12) : trailMode;
    }

    private void advanceNext(boolean skip) {
        autoNextTimer.stop();
        pushHistory();
        if (trailMode == RANDOM_TRAIL) {
            tierIndex = rng.nextInt(tiers.size());
            chordIndex = rng.nextInt(tiers.get(tierIndex).qualities().size());
        } else {
            chordIndex++;
            if (chordIndex >= tiers.get(tierIndex).qualities().size()) {
                chordIndex = 0;
                tierIndex = (tierIndex + 1) % tiers.size();
            }
        }
        loadTargetFromTrail();
        if (skip) {
            controller.showToast("Desafio pulado.");
        }
        refresh();
    }

    private void goPrevious() {
        if (history.isEmpty()) {
            return;
        }
        autoNextTimer.stop();
        ChallengeRef prev = history.pop();
        tierIndex = prev.tierIdx();
        chordIndex = prev.chordIdx();
        targetRootPc = prev.rootPc();
        targetQuality = tiers.get(tierIndex).qualities().get(chordIndex);
        activeMidis.clear();
        pianoDock.clearPressedKeys();
        matched = false;
        refresh();
    }

    private void pushHistory() {
        if (history.size() >= MAX_HISTORY) {
            history.removeLast();
        }
        history.push(new ChallengeRef(targetRootPc, tierIndex, chordIndex));
    }

    private void markDiscovered(int rootPc, ChordQuality q) {
        String key = String.valueOf(NoteName.wrapPc(rootPc));
        Map<String, List<String>> current = new LinkedHashMap<>(controller.getDiscoveredChords());
        List<String> list = new ArrayList<>(current.getOrDefault(key, List.of()));
        if (!list.contains(q.key())) {
            list.add(q.key());
            current.put(key, list);
            controller.setDiscoveredChords(current);
            refresh();
        }
    }

    private void addCurrentToCustomMetronome() {
        List<SavedChordEntry> list = new ArrayList<>(controller.getCustomMetroChords());
        if (list.size() >= AppState.MAX_CUSTOM_METRO_CHORDS) {
            controller.showToast("Minha Progressão já atingiu o limite de 8 compassos.");
            return;
        }
        int offset = NoteName.wrapPc(targetRootPc - controller.getKeyPc());
        HarmonicFunction fn = CurriculumCatalog.detectHarmonicFunction(offset, targetQuality);
        list.add(new SavedChordEntry(offset, targetQuality.key(), VoicingStyle.ABERTO.name(), fn.name()));
        controller.setCustomMetroChords(list);
        controller.showToast("Acorde adicionado em Minha Progressão.");
    }

    private VoicedChord buildTargetVoicing() {
        return VoicingEngine.applyVoicing(
                targetRootPc, targetQuality, VoicingStyle.ABERTO,
                controller.getAccidentalMode(), controller.getNotationStyle(), "", null
        );
    }

    private void playTargetChord() {
        controller.playChord(buildTargetVoicing());
    }

    @SuppressWarnings("serial")
    private static final class PitchBadge extends JComponent {
        private static final int SIZE = 42;
        private final String text;
        private final Color bg;
        private final Color fg;
        private final Color border;

        private PitchBadge(String text, Color bg, Color fg, Color border) {
            this.text = text;
            this.bg = bg;
            this.fg = fg;
            this.border = border;
            setPreferredSize(new Dimension(SIZE, SIZE));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int w = getWidth();
                int h = getHeight();
                g2.setColor(bg);
                g2.fillOval(1, 1, w - 2, h - 2);
                g2.setColor(border);
                g2.setStroke(StudioTheme.STROKE_1_5);
                g2.drawOval(1, 1, w - 2, h - 2);

                g2.setColor(fg);
                g2.setFont(StudioTheme.FONT_MONO_BOLD);
                FontMetrics fm = g2.getFontMetrics();
                int tx = (w - fm.stringWidth(text)) / 2;
                int ty = (h + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(text, tx, ty);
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
