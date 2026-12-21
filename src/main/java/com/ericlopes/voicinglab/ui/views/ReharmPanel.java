package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordParser;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.HarmonicFunction;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.NotationStyle;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.ReharmEngine;
import com.ericlopes.voicinglab.theory.ReharmStyle;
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
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Mode 8: Reharmonization workbench with chord substitutions, passing chords, fills, and explanation grid.
 */
@SuppressWarnings("serial")
public final class ReharmPanel extends JPanel implements ModeView {

    private final AppController controller;
    private final PianoDockPanel pianoDock;
    private final Consumer<ModeId> navigate;

    private final JPanel headerSub;
    private final JComboBox<TemplateItem> templateCombo;

    private final JButton cifraTriggerBtn;
    private final JButton addChordBtn;
    private final StudioComponents.SegmentedGroup styleGroup;

    private final JPanel timelineStrip;
    private final JPanel inspectorHost;
    private final JPanel explanationGrid;

    private int templateIndex;
    private ReharmStyle currentStyle = ReharmStyle.NEOSOUL;
    private List<ReharmEngine.ReharmBar> bars = new ArrayList<>();
    private boolean updatingUi;

    // Contextual inspector state
    private int editingBarIndex = -1;
    private int passingGapIndex = -1; // insert between passingGapIndex and passingGapIndex + 1

    // Tracked playback timers (stopped in onModeHidden)
    private Timer bridgeTimer;
    private Timer fillTimer;
    private int bridgeStep;
    private int fillStep;

    public ReharmPanel(AppController controller, PianoDockPanel pianoDock, Consumer<ModeId> navigate) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");
        this.navigate = Objects.requireNonNull(navigate, "navigate");

        setLayout(new BorderLayout(0, 12));
        setBackground(StudioTheme.CONTENT);
        setBorder(BorderFactory.createEmptyBorder(14, 18, 16, 18));

        // --- Header sub-component ---
        headerSub = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        headerSub.setBackground(StudioTheme.SIDEBAR);
        templateCombo = new JComboBox<>(buildTemplateItems());
        templateCombo.setFont(StudioTheme.FONT_UI_SM);
        templateCombo.setBackground(StudioTheme.CARD);
        templateCombo.setForeground(StudioTheme.FG);
        templateCombo.setFocusable(false);
        templateCombo.setRenderer(new MatteRenderer());
        templateCombo.setPreferredSize(new Dimension(200, 28));
        templateCombo.addActionListener(e -> {
            if (!updatingUi && templateCombo.getSelectedIndex() >= 0) {
                templateIndex = templateCombo.getSelectedIndex();
                loadTemplate();
            }
        });
        headerSub.add(templateCombo);

        // --- Bars wrapper ---
        JPanel topWrap = new JPanel();
        topWrap.setBackground(StudioTheme.CONTENT);
        topWrap.setLayout(new BoxLayout(topWrap, BoxLayout.Y_AXIS));

        // Bar 1: wide cifra trigger + primary button + "+ Acorde"
        JPanel bar1 = new JPanel(new BorderLayout(10, 0));
        bar1.setBackground(StudioTheme.CARD);
        bar1.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
        ));

        cifraTriggerBtn = new JButton();
        cifraTriggerBtn.setFont(StudioTheme.FONT_MONO_BOLD);
        cifraTriggerBtn.setForeground(StudioTheme.FG);
        cifraTriggerBtn.setBackground(StudioTheme.BG);
        cifraTriggerBtn.setFocusPainted(false);
        cifraTriggerBtn.setOpaque(true);
        cifraTriggerBtn.setContentAreaFilled(true);
        cifraTriggerBtn.setHorizontalAlignment(SwingConstants.LEFT);
        cifraTriggerBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        cifraTriggerBtn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                BorderFactory.createEmptyBorder(7, 12, 7, 12)
        ));
        cifraTriggerBtn.addActionListener(e -> openComposerDialog());
        bar1.add(cifraTriggerBtn, BorderLayout.CENTER);

        JPanel bar1Right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bar1Right.setBackground(StudioTheme.CARD);
        JButton composerBtn = StudioComponents.primaryButton("Digitar / Montar Cifra", StudioIcons.edit(StudioTheme.PRIMARY_FG));
        composerBtn.addActionListener(e -> openComposerDialog());
        addChordBtn = StudioComponents.studioButton("+ Acorde", StudioIcons.plus(StudioTheme.FG));
        addChordBtn.addActionListener(e -> appendBlankChordAndEdit());
        bar1Right.add(composerBtn);
        bar1Right.add(addChordBtn);
        bar1.add(bar1Right, BorderLayout.EAST);
        bar1.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Bar 2: style segmented + listen + jump buttons
        JPanel bar2 = new JPanel(new BorderLayout(10, 0));
        bar2.setBackground(StudioTheme.CARD);
        bar2.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
        ));

        styleGroup = StudioComponents.segmentedGroup(
                List.of("Original", "Neo-Soul", "Worship", "Jazz / Subs"),
                currentStyle.ordinal(),
                idx -> {
                    ReharmStyle[] values = ReharmStyle.values();
                    if (idx >= 0 && idx < values.length) {
                        currentStyle = values[idx];
                        bars = new ArrayList<>(ReharmEngine.reapplyStyle(
                                bars, controller.getKeyPc(), currentStyle,
                                controller.getAccidentalMode(), controller.getNotationStyle()
                        ));
                        renderAll();
                    }
                }
        );
        bar2.add(styleGroup, BorderLayout.WEST);

        JPanel bar2Right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        bar2Right.setBackground(StudioTheme.CARD);
        JButton hearOrigBtn = StudioComponents.studioButton("Ouvir Original", StudioIcons.play(StudioTheme.MUTED));
        hearOrigBtn.addActionListener(e -> playOriginalSequence());
        JButton hearReharmBtn = StudioComponents.studioButton("Ouvir Re-harm", StudioIcons.play(StudioTheme.PRIMARY));
        hearReharmBtn.addActionListener(e -> playReharmSequence());
        JButton arpJumpBtn = StudioComponents.studioButton("Dedilhados", StudioIcons.arrowUR(StudioTheme.FG));
        arpJumpBtn.addActionListener(e -> transferAndNavigate(ModeId.ARPEGGIO));
        JButton metroJumpBtn = StudioComponents.studioButton("Metrônomo", StudioIcons.arrowUR(StudioTheme.FG));
        metroJumpBtn.addActionListener(e -> transferAndNavigate(ModeId.METRONOME));

        bar2Right.add(hearOrigBtn);
        bar2Right.add(hearReharmBtn);
        bar2Right.add(arpJumpBtn);
        bar2Right.add(metroJumpBtn);
        bar2.add(bar2Right, BorderLayout.EAST);
        bar2.setAlignmentX(Component.LEFT_ALIGNMENT);

        topWrap.add(bar1);
        topWrap.add(Box.createVerticalStrut(8));
        topWrap.add(bar2);

        // --- Timeline strip (horizontal scroll) ---
        timelineStrip = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        timelineStrip.setBackground(StudioTheme.BG);
        JScrollPane timelineScroll = new JScrollPane(timelineStrip);
        timelineScroll.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER, 1));
        timelineScroll.getViewport().setBackground(StudioTheme.BG);
        timelineScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        timelineScroll.getHorizontalScrollBar().setUnitIncrement(18);
        timelineScroll.setPreferredSize(new Dimension(0, 178));

        // --- Contextual inspector host ---
        inspectorHost = new JPanel(new BorderLayout());
        inspectorHost.setBackground(StudioTheme.CONTENT);

        // --- Bottom explanation grid ---
        JPanel explainWrap = new JPanel(new BorderLayout(0, 8));
        explainWrap.setBackground(StudioTheme.CONTENT);
        JLabel explainTitle = new JLabel("Por que essa re-harmonização funciona?");
        explainTitle.setFont(StudioTheme.FONT_UI_BOLD);
        explainTitle.setForeground(StudioTheme.FG);
        explainWrap.add(explainTitle, BorderLayout.NORTH);

        explanationGrid = new JPanel(new GridLayout(0, 2, 10, 10));
        explanationGrid.setBackground(StudioTheme.CONTENT);
        explainWrap.add(explanationGrid, BorderLayout.CENTER);

        // Stack center cleanly
        JPanel centerStack = new JPanel();
        centerStack.setBackground(StudioTheme.CONTENT);
        centerStack.setLayout(new BoxLayout(centerStack, BoxLayout.Y_AXIS));

        timelineScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        inspectorHost.setAlignmentX(Component.LEFT_ALIGNMENT);
        explainWrap.setAlignmentX(Component.LEFT_ALIGNMENT);

        centerStack.add(timelineScroll);
        centerStack.add(Box.createVerticalStrut(12));
        centerStack.add(inspectorHost);
        centerStack.add(Box.createVerticalStrut(12));
        centerStack.add(explainWrap);

        add(topWrap, BorderLayout.NORTH);
        add(centerStack, BorderLayout.CENTER);

        loadTemplate();
    }

    @Override
    public JComponent getHeaderSubComponent() {
        return headerSub;
    }

    @Override
    public void refresh() {
        if (bars.isEmpty()) {
            loadTemplate();
            return;
        }
        renderAll();
    }

    @Override
    public void onModeShown() {
        renderAll();
    }

    @Override
    public void onModeHidden() {
        stopLocalTimers();
    }

    private void stopLocalTimers() {
        controller.stopSequence();
        if (bridgeTimer != null) {
            bridgeTimer.stop();
            bridgeTimer = null;
        }
        if (fillTimer != null) {
            fillTimer.stop();
            fillTimer = null;
        }
    }

    private void loadTemplate() {
        stopLocalTimers();
        List<CurriculumCatalog.ReharmTemplate> templates = CurriculumCatalog.reharmTemplates();
        CurriculumCatalog.ReharmTemplate tpl = templates.get(Math.max(0, Math.min(templates.size() - 1, templateIndex)));
        bars = new ArrayList<>(ReharmEngine.fromTemplate(
                tpl, controller.getKeyPc(), currentStyle,
                controller.getAccidentalMode(), controller.getNotationStyle()
        ));
        editingBarIndex = -1;
        passingGapIndex = -1;
        renderAll();
    }

    private void openComposerDialog() {
        stopLocalTimers();
        Window owner = SwingUtilities.getWindowAncestor(this);
        String initialRaw = buildOrigSummary(" ");
        CifraComposerDialog dialog = new CifraComposerDialog(
                owner,
                controller,
                initialRaw,
                currentStyle,
                controller.getReharmBpm(),
                controller.getReharmBeats(),
                res -> {
                    currentStyle = res.style();
                    controller.setReharmBpm(res.bpm());
                    controller.setReharmBeats(res.beats());
                    updatingUi = true;
                    styleGroup.setActiveIndex(currentStyle.ordinal());
                    updatingUi = false;
                    List<ReharmEngine.ReharmBar> parsed = ReharmEngine.fromCifra(
                            res.rawCifra(), controller.getKeyPc(), currentStyle,
                            controller.getAccidentalMode(), controller.getNotationStyle()
                    );
                    if (!parsed.isEmpty()) {
                        bars = new ArrayList<>(parsed);
                        editingBarIndex = -1;
                        passingGapIndex = -1;
                        renderAll();
                    }
                }
        );
        dialog.setVisible(true);
    }

    private void appendBlankChordAndEdit() {
        if (bars.size() >= ChordParser.MAX_CHORDS) {
            controller.showToast("Limite de 8 acordes atingido.");
            return;
        }
        int root = controller.getKeyPc();
        ReharmEngine.ReharmBar added = ReharmEngine.suggestForChord(
                root, ChordQuality.MAJ, currentStyle, root,
                controller.getAccidentalMode(), controller.getNotationStyle()
        );
        bars.add(added);
        editingBarIndex = bars.size() - 1;
        passingGapIndex = -1;
        renderAll();
    }

    private void playOriginalSequence() {
        stopLocalTimers();
        List<VoicedChord> seq = new ArrayList<>(bars.size());
        for (ReharmEngine.ReharmBar b : bars) {
            if (!b.passing()) {
                seq.add(voiceBar(b.origRootPc(), b.origQuality()));
            }
        }
        controller.playChordSequence(seq, controller.getReharmBpm());
    }

    private void playReharmSequence() {
        stopLocalTimers();
        List<VoicedChord> seq = new ArrayList<>(bars.size());
        for (ReharmEngine.ReharmBar b : bars) {
            seq.add(voiceBar(b.rootPc(), b.quality()));
        }
        controller.playChordSequence(seq, controller.getReharmBpm());
    }

    private void transferAndNavigate(ModeId target) {
        stopLocalTimers();
        int keyPc = controller.getKeyPc();
        List<SavedChordEntry> entries = new ArrayList<>(bars.size());
        for (ReharmEngine.ReharmBar b : bars) {
            int offset = NoteName.wrapPc(b.rootPc() - keyPc);
            HarmonicFunction fn = CurriculumCatalog.detectHarmonicFunction(offset, b.quality());
            entries.add(new SavedChordEntry(offset, b.quality().key(), VoicingStyle.ABERTO.name(), fn.name()));
        }
        controller.setCustomMetroChords(entries);
        controller.showToast("Progressão enviada para " + target.label() + ".");
        navigate.accept(target);
    }

    private void renderAll() {
        String summary = buildOrigSummary(" · ");
        cifraTriggerBtn.setText(summary + "   |   " + controller.getReharmBpm() + " BPM · " + controller.getReharmBeats() + "/4   ·   Editar cifra");
        addChordBtn.setEnabled(bars.size() < ChordParser.MAX_CHORDS);

        renderTimeline();
        renderInspector();
        renderExplanations();
        if (!bars.isEmpty()) {
            int idx = (editingBarIndex >= 0 && editingBarIndex < bars.size()) ? editingBarIndex : 0;
            ReharmEngine.ReharmBar b = bars.get(idx);
            VoicedChord vc = voiceBar(b.rootPc(), b.quality());
            pianoDock.setActiveChord(vc, "Re-harm  ·  " + vc.symbol() + "  ·  " + vc.formula());
        }
        revalidate();
        repaint();
    }

    private void renderTimeline() {
        timelineStrip.removeAll();
        AccidentalMode acc = controller.getAccidentalMode();
        NotationStyle not = controller.getNotationStyle();

        for (int i = 0; i < bars.size(); i++) {
            final int idx = i;
            ReharmEngine.ReharmBar bar = bars.get(i);
            VoicedChord vc = voiceBar(bar.rootPc(), bar.quality());
            boolean selected = (i == editingBarIndex);

            JPanel card = new JPanel();
            card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
            card.setPreferredSize(new Dimension(178, 152));
            card.setBackground(selected ? StudioTheme.surfaceTint(StudioTheme.CARD, StudioTheme.PRIMARY, 0.18f) : StudioTheme.CARD);
            Color border = selected ? StudioTheme.PRIMARY : (bar.passing() ? StudioTheme.WARNING : StudioTheme.BORDER);
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(border, selected ? 2 : 1),
                    BorderFactory.createEmptyBorder(8, 10, 8, 10)
            ));

            String topTag = bar.passing()
                    ? "Passagem"
                    : bar.origSymbol() + " -> " + bar.quality().formatSymbol(bar.rootPc(), acc, not);
            JLabel tagLbl = new JLabel(topTag);
            tagLbl.setFont(StudioTheme.FONT_MONO);
            tagLbl.setForeground(bar.passing() ? StudioTheme.WARNING : StudioTheme.MUTED);
            tagLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel symLbl = new JLabel(StudioComponents.formatChordHtml(vc.symbol(), 22));
            symLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel notesLbl = new JLabel(String.join(" · ", vc.noteNames()));
            notesLbl.setFont(StudioTheme.FONT_MONO);
            notesLbl.setForeground(StudioTheme.CHART3);
            notesLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel trickLbl = new JLabel(truncate(vc.handTrick(), 26));
            trickLbl.setToolTipText(vc.handTrick());
            trickLbl.setFont(StudioTheme.FONT_UI_SM);
            trickLbl.setForeground(StudioTheme.MUTED);
            trickLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

            JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
            btnRow.setOpaque(false);
            btnRow.setAlignmentX(Component.LEFT_ALIGNMENT);

            JButton playBtn = miniIconBtn(StudioIcons.play(StudioTheme.FG), "Ouvir acorde");
            playBtn.addActionListener(e -> {
                controller.playChord(vc);
                pianoDock.setActiveChord(vc, vc.symbol() + "  ·  " + vc.formula());
            });
            JButton editBtn = miniIconBtn(StudioIcons.edit(StudioTheme.PRIMARY), "Editar / Substituir");
            editBtn.addActionListener(e -> {
                editingBarIndex = idx;
                passingGapIndex = -1;
                renderAll();
            });
            JButton delBtn = miniIconBtn(StudioIcons.trash(StudioTheme.ERROR), "Remover acorde");
            delBtn.setEnabled(bars.size() > 1);
            delBtn.addActionListener(e -> {
                bars.remove(idx);
                if (editingBarIndex == idx) {
                    editingBarIndex = -1;
                } else if (editingBarIndex > idx) {
                    editingBarIndex--;
                }
                passingGapIndex = -1;
                renderAll();
            });
            btnRow.add(playBtn);
            btnRow.add(editBtn);
            btnRow.add(delBtn);

            card.add(tagLbl);
            card.add(Box.createVerticalStrut(4));
            card.add(symLbl);
            card.add(Box.createVerticalStrut(4));
            card.add(notesLbl);
            card.add(Box.createVerticalStrut(3));
            card.add(trickLbl);
            card.add(Box.createVerticalGlue());
            card.add(btnRow);

            timelineStrip.add(card);

            // [+] connector between pairs (and trailing when < 8)
            boolean showTrailing = (i == bars.size() - 1 && bars.size() < ChordParser.MAX_CHORDS);
            if (i < bars.size() - 1 || showTrailing) {
                final int gapIdx = i;
                boolean gapActive = (passingGapIndex == gapIdx);
                JButton plusBtn = StudioComponents.iconButton(StudioIcons.plus(gapActive ? StudioTheme.PRIMARY : StudioTheme.MUTED),
                        i < bars.size() - 1 ? "Inserir passagem ou frase de ligação" : "Adicionar acorde ao final");
                plusBtn.setPreferredSize(new Dimension(28, 28));
                if (gapActive) {
                    StudioComponents.setToggleOn(plusBtn, true);
                }
                plusBtn.addActionListener(e -> {
                    if (gapIdx < bars.size() - 1) {
                        passingGapIndex = gapIdx;
                        editingBarIndex = -1;
                        renderAll();
                    } else {
                        appendBlankChordAndEdit();
                    }
                });
                timelineStrip.add(plusBtn);
            }
        }
        timelineStrip.revalidate();
        timelineStrip.repaint();
    }

    private void renderInspector() {
        inspectorHost.removeAll();
        if (editingBarIndex >= 0 && editingBarIndex < bars.size()) {
            inspectorHost.add(buildChordEditorPanel(editingBarIndex), BorderLayout.CENTER);
        } else if (passingGapIndex >= 0 && passingGapIndex < bars.size() - 1) {
            inspectorHost.add(buildPassingInspectorPanel(passingGapIndex), BorderLayout.CENTER);
        } else {
            JPanel hint = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 8));
            hint.setBackground(StudioTheme.SIDEBAR);
            hint.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER, 1));
            JLabel lbl = new JLabel("Clique em editar (lápis) em qualquer acorde para ver substituições, ou em [+] entre dois acordes para inserir passagens e frases.");
            lbl.setFont(StudioTheme.FONT_UI_SM);
            lbl.setForeground(StudioTheme.MUTED);
            hint.add(lbl);
            inspectorHost.add(hint, BorderLayout.CENTER);
        }
        inspectorHost.revalidate();
        inspectorHost.repaint();
    }

    private JPanel buildChordEditorPanel(int barIdx) {
        ReharmEngine.ReharmBar bar = bars.get(barIdx);
        AccidentalMode acc = controller.getAccidentalMode();
        NotationStyle not = controller.getNotationStyle();
        String currentSym = bar.quality().formatSymbol(bar.rootPc(), acc, not);

        JPanel panel = StudioComponents.sectionCard("EDITAR ACORDE " + (barIdx + 1) + "  ·  " + currentSym, StudioTheme.PRIMARY);
        JPanel inner = new JPanel();
        inner.setBackground(StudioTheme.CARD);
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));

        // 5-6 substitution cards
        List<ReharmEngine.SubstitutionOption> opts = new ArrayList<>(
                ReharmEngine.substitutionOptions(bar.origRootPc(), bar.origQuality(), controller.getKeyPc())
        );
        // Add up to 2 extra tasteful color options so grid shows 5-6 options cleanly
        if (opts.size() < 6) {
            addIfAbsent(opts, new ReharmEngine.SubstitutionOption(bar.origRootPc(), ChordQuality.MAJ9, "Cor 7M(9)", "Abertura contemporânea suave."));
        }
        if (opts.size() < 6) {
            addIfAbsent(opts, new ReharmEngine.SubstitutionOption(bar.origRootPc(), ChordQuality.SUS9, "Cor 7(4/9)", "Tensão suspensa moderna e aberta."));
        }

        JPanel subGrid = new JPanel(new GridLayout(0, 3, 8, 8));
        subGrid.setBackground(StudioTheme.CARD);
        subGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        for (ReharmEngine.SubstitutionOption opt : opts) {
            VoicedChord optChord = voiceBar(opt.rootPc(), opt.quality());
            JPanel sc = new JPanel(new BorderLayout(0, 4));
            sc.setBackground(StudioTheme.BG);
            sc.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(8, 10, 8, 10)
            ));

            JLabel tagLbl = new JLabel(opt.tag());
            tagLbl.setFont(StudioTheme.FONT_MONO_BOLD);
            tagLbl.setForeground(StudioTheme.CHART3);

            JLabel symLbl = new JLabel(StudioComponents.formatChordHtml(optChord.symbol(), 18));
            JLabel reasonLbl = new JLabel("<html><body style='width:180px'>" + StudioComponents.escapeHtml(opt.reason()) + "</body></html>");
            reasonLbl.setFont(StudioTheme.FONT_UI_SM);
            reasonLbl.setForeground(StudioTheme.MUTED);

            JPanel scBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
            scBtns.setBackground(StudioTheme.BG);
            JButton hearBtn = StudioComponents.studioButton("Ouvir", StudioIcons.play(StudioTheme.FG));
            hearBtn.setFont(StudioTheme.FONT_UI_SM);
            hearBtn.addActionListener(e -> {
                controller.playChord(optChord);
                pianoDock.setActiveChord(optChord, optChord.symbol() + "  ·  " + optChord.formula());
            });
            JButton useBtn = StudioComponents.primaryButton("Usar", null);
            useBtn.setFont(StudioTheme.FONT_UI_SM);
            useBtn.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.PRIMARY, 1),
                    BorderFactory.createEmptyBorder(4, 10, 4, 10)
            ));
            useBtn.addActionListener(e -> {
                bars.set(barIdx, new ReharmEngine.ReharmBar(
                        bar.origRootPc(), bar.origQuality(), bar.origSymbol(),
                        opt.rootPc(), opt.quality(), opt.reason(), bar.passing()
                ));
                renderAll();
            });
            scBtns.add(hearBtn);
            scBtns.add(useBtn);

            JPanel top = new JPanel();
            top.setBackground(StudioTheme.BG);
            top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
            tagLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            symLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            reasonLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            top.add(tagLbl);
            top.add(Box.createVerticalStrut(2));
            top.add(symLbl);
            top.add(Box.createVerticalStrut(2));
            top.add(reasonLbl);

            sc.add(top, BorderLayout.CENTER);
            sc.add(scBtns, BorderLayout.SOUTH);
            subGrid.add(sc);
        }
        inner.add(subGrid);
        inner.add(Box.createVerticalStrut(10));

        // Manual 12-root buttons + quality combo
        JPanel manualRow = new JPanel(new BorderLayout(8, 6));
        manualRow.setBackground(StudioTheme.CARD);
        manualRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        final int[] manualRoot = {bar.rootPc()};
        JPanel rootStrip = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        rootStrip.setBackground(StudioTheme.CARD);
        JButton[] rBtns = new JButton[12];
        for (int pc = 0; pc < 12; pc++) {
            final int notePc = pc;
            JButton rb = StudioComponents.studioButton(NoteName.format(pc, acc), null);
            rb.setFont(StudioTheme.FONT_MONO_BOLD);
            rb.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(pc == manualRoot[0] ? StudioTheme.PRIMARY : StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(3, 6, 3, 6)
            ));
            if (pc == manualRoot[0]) {
                rb.setBackground(StudioTheme.PRIMARY);
                rb.setForeground(StudioTheme.PRIMARY_FG);
            }
            rb.addActionListener(e -> {
                manualRoot[0] = notePc;
                for (int k = 0; k < 12; k++) {
                    boolean active = (k == notePc);
                    rBtns[k].setBackground(active ? StudioTheme.PRIMARY : StudioTheme.BG);
                    rBtns[k].setForeground(active ? StudioTheme.PRIMARY_FG : StudioTheme.FG);
                    rBtns[k].setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(active ? StudioTheme.PRIMARY : StudioTheme.BORDER, 1),
                            BorderFactory.createEmptyBorder(3, 6, 3, 6)
                    ));
                }
            });
            rBtns[pc] = rb;
            rootStrip.add(rb);
        }
        manualRow.add(rootStrip, BorderLayout.CENTER);

        JPanel rightManual = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rightManual.setBackground(StudioTheme.CARD);
        JComboBox<ChordQuality> qCombo = new JComboBox<>(ChordQuality.values());
        qCombo.setSelectedItem(bar.quality());
        qCombo.setFont(StudioTheme.FONT_UI_SM);
        qCombo.setBackground(StudioTheme.BG);
        qCombo.setForeground(StudioTheme.FG);
        qCombo.setRenderer(new MatteRenderer());
        JButton applyManualBtn = StudioComponents.studioButton("Aplicar", StudioIcons.check(StudioTheme.SUCCESS));
        applyManualBtn.addActionListener(e -> {
            ChordQuality q = (ChordQuality) qCombo.getSelectedItem();
            if (q != null) {
                bars.set(barIdx, new ReharmEngine.ReharmBar(
                        bar.origRootPc(), bar.origQuality(), bar.origSymbol(),
                        manualRoot[0], q, "Escolha manual personalizada.", bar.passing()
                ));
                renderAll();
            }
        });
        JButton closeBtn = StudioComponents.iconButton(StudioIcons.close(StudioTheme.MUTED), "Fechar editor");
        closeBtn.addActionListener(e -> {
            editingBarIndex = -1;
            renderInspector();
        });
        rightManual.add(qCombo);
        rightManual.add(applyManualBtn);
        rightManual.add(closeBtn);
        manualRow.add(rightManual, BorderLayout.EAST);

        inner.add(manualRow);
        panel.add(inner, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildPassingInspectorPanel(int gapIdx) {
        ReharmEngine.ReharmBar barA = bars.get(gapIdx);
        ReharmEngine.ReharmBar barB = bars.get(gapIdx + 1);
        AccidentalMode acc = controller.getAccidentalMode();
        NotationStyle not = controller.getNotationStyle();
        String symA = barA.quality().formatSymbol(barA.rootPc(), acc, not);
        String symB = barB.quality().formatSymbol(barB.rootPc(), acc, not);

        JPanel panel = StudioComponents.sectionCard("PASSAGEM:  " + symA + "  ->  " + symB, StudioTheme.WARNING);

        JPanel cols = new JPanel(new GridLayout(1, 2, 14, 0));
        cols.setBackground(StudioTheme.CARD);

        // Column 1: 3 Acordes de passagem
        JPanel passCol = new JPanel();
        passCol.setBackground(StudioTheme.CARD);
        passCol.setLayout(new BoxLayout(passCol, BoxLayout.Y_AXIS));
        JLabel passHead = new JLabel("Acordes de passagem");
        passHead.setFont(StudioTheme.FONT_UI_BOLD);
        passHead.setForeground(StudioTheme.FG);
        passHead.setAlignmentX(Component.LEFT_ALIGNMENT);
        passCol.add(passHead);
        passCol.add(Box.createVerticalStrut(8));

        List<ReharmEngine.PassingChord> passingChords = ReharmEngine.passingChordsBetween(
                barA.rootPc(), barA.quality(), barB.rootPc(), barB.quality()
        );
        int passCount = Math.min(3, passingChords.size());
        for (int i = 0; i < passCount; i++) {
            ReharmEngine.PassingChord pc = passingChords.get(i);
            VoicedChord passVc = voiceBar(pc.rootPc(), pc.quality());
            JPanel card = new JPanel(new BorderLayout(8, 4));
            card.setBackground(StudioTheme.BG);
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(8, 10, 8, 10)
            ));
            card.setAlignmentX(Component.LEFT_ALIGNMENT);

            JPanel info = new JPanel();
            info.setBackground(StudioTheme.BG);
            info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
            JLabel t = new JLabel(pc.tag() + "  ·  " + passVc.symbol());
            t.setFont(StudioTheme.FONT_MONO_BOLD);
            t.setForeground(StudioTheme.WARNING);
            JLabel r = new JLabel("<html><body style='width:240px'>" + StudioComponents.escapeHtml(pc.reason()) + "</body></html>");
            r.setFont(StudioTheme.FONT_UI_SM);
            r.setForeground(StudioTheme.MUTED);
            info.add(t);
            info.add(r);
            card.add(info, BorderLayout.CENTER);

            JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
            btns.setBackground(StudioTheme.BG);
            JButton hearBridge = StudioComponents.studioButton("Ouvir ponte", StudioIcons.play(StudioTheme.FG));
            hearBridge.setFont(StudioTheme.FONT_UI_SM);
            hearBridge.addActionListener(e -> playBridgeSequence(
                    voiceBar(barA.rootPc(), barA.quality()),
                    passVc,
                    voiceBar(barB.rootPc(), barB.quality())
            ));
            JButton insertBtn = StudioComponents.studioButton("+ Inserir", StudioIcons.plus(StudioTheme.PRIMARY));
            insertBtn.setFont(StudioTheme.FONT_UI_SM);
            insertBtn.setEnabled(bars.size() < ChordParser.MAX_CHORDS);
            insertBtn.addActionListener(e -> {
                if (bars.size() < ChordParser.MAX_CHORDS) {
                    bars.add(gapIdx + 1, new ReharmEngine.ReharmBar(
                            pc.rootPc(), pc.quality(), passVc.symbol(),
                            pc.rootPc(), pc.quality(), pc.reason(), true
                    ));
                    passingGapIndex = -1;
                    renderAll();
                }
            });
            btns.add(hearBridge);
            btns.add(insertBtn);
            card.add(btns, BorderLayout.EAST);

            passCol.add(card);
            passCol.add(Box.createVerticalStrut(6));
        }

        // Column 2: 2 Dedilhados e frases de ligação
        JPanel fillCol = new JPanel();
        fillCol.setBackground(StudioTheme.CARD);
        fillCol.setLayout(new BoxLayout(fillCol, BoxLayout.Y_AXIS));
        JPanel fillHeadRow = new JPanel(new BorderLayout());
        fillHeadRow.setBackground(StudioTheme.CARD);
        fillHeadRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel fillHead = new JLabel("Dedilhados e frases de ligação");
        fillHead.setFont(StudioTheme.FONT_UI_BOLD);
        fillHead.setForeground(StudioTheme.FG);
        JButton closeBtn = StudioComponents.iconButton(StudioIcons.close(StudioTheme.MUTED), "Fechar");
        closeBtn.setPreferredSize(new Dimension(24, 24));
        closeBtn.addActionListener(e -> {
            passingGapIndex = -1;
            renderInspector();
        });
        fillHeadRow.add(fillHead, BorderLayout.WEST);
        fillHeadRow.add(closeBtn, BorderLayout.EAST);
        fillCol.add(fillHeadRow);
        fillCol.add(Box.createVerticalStrut(8));

        List<ReharmEngine.PassingFill> fills = ReharmEngine.passingFillsBetween(
                barA.rootPc(), barA.quality(), barB.rootPc(), barB.quality(), acc
        );
        for (ReharmEngine.PassingFill fill : fills) {
            JPanel card = new JPanel();
            card.setBackground(StudioTheme.BG);
            card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(8, 10, 8, 10)
            ));
            card.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel titleLbl = new JLabel(fill.title() + "  ·  " + fill.hand());
            titleLbl.setFont(StudioTheme.FONT_MONO_BOLD);
            titleLbl.setForeground(StudioTheme.CHART3);
            titleLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel descLbl = new JLabel("<html><body style='width:280px'>" + StudioComponents.escapeHtml(fill.desc()) + "</body></html>");
            descLbl.setFont(StudioTheme.FONT_UI_SM);
            descLbl.setForeground(StudioTheme.MUTED);
            descLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

            JPanel pills = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
            pills.setBackground(StudioTheme.BG);
            pills.setAlignmentX(Component.LEFT_ALIGNMENT);
            for (String note : fill.labels()) {
                JLabel p = new JLabel(note);
                p.setFont(StudioTheme.FONT_MONO_BOLD);
                p.setForeground(StudioTheme.FG);
                p.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                        BorderFactory.createEmptyBorder(2, 6, 2, 6)
                ));
                pills.add(p);
            }

            JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            btns.setBackground(StudioTheme.BG);
            btns.setAlignmentX(Component.LEFT_ALIGNMENT);
            JButton hearFill = StudioComponents.studioButton("Ouvir", StudioIcons.play(StudioTheme.FG));
            hearFill.setFont(StudioTheme.FONT_UI_SM);
            hearFill.addActionListener(e -> playFillAnimated(fill));
            JButton trainBtn = StudioComponents.studioButton("Treinar", StudioIcons.arrowUR(StudioTheme.PRIMARY));
            trainBtn.setFont(StudioTheme.FONT_UI_SM);
            trainBtn.addActionListener(e -> transferAndNavigate(ModeId.ARPEGGIO));
            btns.add(hearFill);
            btns.add(trainBtn);

            card.add(titleLbl);
            card.add(Box.createVerticalStrut(3));
            card.add(descLbl);
            card.add(Box.createVerticalStrut(4));
            card.add(pills);
            card.add(Box.createVerticalStrut(4));
            card.add(btns);

            fillCol.add(card);
            fillCol.add(Box.createVerticalStrut(6));
        }

        cols.add(passCol);
        cols.add(fillCol);
        panel.add(cols, BorderLayout.CENTER);
        return panel;
    }

    private void renderExplanations() {
        explanationGrid.removeAll();
        AccidentalMode acc = controller.getAccidentalMode();
        NotationStyle not = controller.getNotationStyle();
        for (ReharmEngine.ReharmBar bar : bars) {
            VoicedChord vc = voiceBar(bar.rootPc(), bar.quality());
            String newSym = bar.quality().formatSymbol(bar.rootPc(), acc, not);
            String title = bar.passing()
                    ? "Passagem: " + newSym
                    : bar.origSymbol() + "  ->  " + newSym;

            JPanel card = StudioComponents.sectionCard(title, bar.passing() ? StudioTheme.WARNING : StudioTheme.PRIMARY);
            JPanel body = new JPanel();
            body.setBackground(StudioTheme.CARD);
            body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

            JLabel reason = new JLabel("<html><body style='width:360px'>" + StudioComponents.escapeHtml(bar.reason()) + "</body></html>");
            reason.setFont(StudioTheme.FONT_UI_SM);
            reason.setForeground(StudioTheme.FG);
            reason.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel trick = new JLabel(vc.handTrick());
            trick.setFont(StudioTheme.FONT_MONO);
            trick.setForeground(StudioTheme.MUTED);
            trick.setAlignmentX(Component.LEFT_ALIGNMENT);

            body.add(reason);
            body.add(Box.createVerticalStrut(4));
            body.add(trick);
            card.add(body, BorderLayout.CENTER);
            explanationGrid.add(card);
        }
        explanationGrid.revalidate();
        explanationGrid.repaint();
    }

    private void playBridgeSequence(VoicedChord a, VoicedChord pass, VoicedChord b) {
        stopLocalTimers();
        VoicedChord[] seq = {a, pass, b};
        bridgeStep = 0;
        triggerBridgeStep(seq);
        bridgeTimer = new Timer(720, e -> {
            if (!isShowing()) {
                stopLocalTimers();
                return;
            }
            bridgeStep++;
            if (bridgeStep >= seq.length) {
                if (bridgeTimer != null) {
                    bridgeTimer.stop();
                    bridgeTimer = null;
                }
                return;
            }
            triggerBridgeStep(seq);
        });
        bridgeTimer.setRepeats(true);
        bridgeTimer.start();
    }

    private void triggerBridgeStep(VoicedChord[] seq) {
        VoicedChord vc = seq[bridgeStep];
        controller.playChordMidis(vc.midiNotes(), 0.72, controller.isArpeggio());
        String tag = bridgeStep == 0 ? "Origem" : (bridgeStep == 1 ? "Passagem" : "Alvo");
        pianoDock.setActiveChord(vc, "Ponte (" + tag + ")  ·  " + vc.symbol());
    }

    private void playFillAnimated(ReharmEngine.PassingFill fill) {
        stopLocalTimers();
        int[] midis = fill.midis();
        if (midis.length == 0) {
            return;
        }
        fillStep = 0;
        triggerFillStep(fill, midis);
        fillTimer = new Timer(290, e -> {
            if (!isShowing()) {
                stopLocalTimers();
                return;
            }
            fillStep++;
            if (fillStep >= midis.length) {
                if (fillTimer != null) {
                    fillTimer.stop();
                    fillTimer = null;
                }
                return;
            }
            triggerFillStep(fill, midis);
        });
        fillTimer.setRepeats(true);
        fillTimer.start();
    }

    private void triggerFillStep(ReharmEngine.PassingFill fill, int[] midis) {
        int activeMidi = midis[fillStep];
        controller.playNote(activeMidi, 0.55);
        Map<Integer, PianoDockPanel.KeyColor> colors = new HashMap<>(midis.length * 2);
        Color handColor = "LH".equals(fill.hand()) ? StudioTheme.PRIMARY : StudioTheme.CHART3;
        for (int m : midis) {
            colors.put(m, new PianoDockPanel.KeyColor(handColor));
        }
        pianoDock.setState(
                null,
                fill.title() + "  ·  " + fill.labels().get(fillStep),
                "arp",
                colors,
                Collections.emptySet(),
                Set.of(activeMidi),
                controller.isShowPianoQwerty()
        );
    }

    private VoicedChord voiceBar(int rootPc, ChordQuality quality) {
        return VoicingEngine.applyVoicing(
                rootPc, quality, VoicingStyle.ABERTO,
                controller.getAccidentalMode(), controller.getNotationStyle(), "", null
        );
    }

    private String buildOrigSummary(String sep) {
        if (bars.isEmpty()) {
            return "--";
        }
        StringBuilder sb = new StringBuilder();
        for (ReharmEngine.ReharmBar b : bars) {
            if (b.passing()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(sep);
            }
            sb.append(b.origSymbol());
        }
        return sb.toString();
    }

    private static void addIfAbsent(List<ReharmEngine.SubstitutionOption> list, ReharmEngine.SubstitutionOption candidate) {
        for (ReharmEngine.SubstitutionOption existing : list) {
            if (existing.rootPc() == candidate.rootPc() && existing.quality() == candidate.quality()) {
                return;
            }
        }
        list.add(candidate);
    }

    private static JButton miniIconBtn(javax.swing.Icon icon, String tooltip) {
        JButton b = StudioComponents.iconButton(icon, tooltip);
        b.setPreferredSize(new Dimension(26, 26));
        return b;
    }

    private static String truncate(String s, int max) {
        if (s == null || s.length() <= max) {
            return s == null ? "" : s;
        }
        return s.substring(0, max - 1) + "...";
    }

    private static TemplateItem[] buildTemplateItems() {
        List<CurriculumCatalog.ReharmTemplate> list = CurriculumCatalog.reharmTemplates();
        TemplateItem[] items = new TemplateItem[list.size()];
        for (int i = 0; i < list.size(); i++) {
            items[i] = new TemplateItem(list.get(i).name());
        }
        return items;
    }

    private record TemplateItem(String label) {
        @Override
        public String toString() {
            return label;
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
