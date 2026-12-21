package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.ArpeggioPattern;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.GridSlot;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.HarmonicSection;
import com.ericlopes.voicinglab.theory.HarmonicFunction;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.NotationStyle;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.ReharmEngine;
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
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Mode 2: Functional harmony chord grid (Tônica, Subdominante, Dominante) with
 * single-line Progression Builder, collapsible suggestions, blind mode, and variation shuffle.
 */
@SuppressWarnings("serial")
public final class GridPanel extends JPanel implements ModeView {

    private static final String[] STYLE_OPTIONS = {
            "Nenhum (Aleatório)", "Neo-Soul", "Jazz / Lo-fi", "Worship", "Pop"
    };

    private static final int MAX_BUILDER = AppState.MAX_PANEL_BUILDER_CHORDS;

    private final AppController controller;
    private final PianoDockPanel pianoDock;
    private final Consumer<ModeId> navigate;
    private final List<HarmonicSection> sections;
    private final Random rng = new Random();

    private final JPanel headerSub;
    private final JComboBox<VoicingStyle> voicingCombo;
    private final JComboBox<String> styleCombo;
    private final JButton blindBtn;
    private final JButton shuffleBtn;

    private final JPanel chipsRail;
    private final JButton suggestToggleBtn;
    private final JButton playBuilderBtn;
    private final JButton sendMetroBtn;
    private final JButton clearBuilderBtn;

    private final JPanel suggestionsDrawer;
    private final JPanel arpSuggestionBox;
    private final JPanel passingSuggestionsBox;
    private final JPanel sectionsContainer;

    private VoicingStyle voicingStyle = VoicingStyle.ABERTO;
    private boolean blindMode;
    private boolean suggestionsOpen;
    private boolean updatingUi;

    private final List<ChordQuality[]> activeQualities = new ArrayList<>();
    private final List<SavedChordEntry> builder = new ArrayList<>();
    private int selectedSection = -1;
    private int selectedSlot = -1;

    private record PassingIdea(int insertIndex, ReharmEngine.PassingChord chord) {
    }

    public GridPanel(AppController controller, PianoDockPanel pianoDock, Consumer<ModeId> navigate) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");
        this.navigate = navigate;
        this.sections = CurriculumCatalog.harmonicSections();

        for (HarmonicSection sec : sections) {
            ChordQuality[] arr = new ChordQuality[sec.slots().size()];
            for (int i = 0; i < sec.slots().size(); i++) {
                arr[i] = sec.slots().get(i).quality();
            }
            activeQualities.add(arr);
        }
        builder.addAll(controller.getPanelBuilder());

        setLayout(new BorderLayout(0, 12));
        setBackground(StudioTheme.CONTENT);
        setBorder(BorderFactory.createEmptyBorder(14, 20, 16, 20));

        // --- Header sub-component ---
        headerSub = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        headerSub.setBackground(StudioTheme.SIDEBAR);

        voicingCombo = new JComboBox<>(VoicingStyle.values());
        voicingCombo.setFont(StudioTheme.FONT_UI_SM);
        voicingCombo.setBackground(StudioTheme.CARD);
        voicingCombo.setForeground(StudioTheme.FG);
        voicingCombo.setFocusable(false);
        voicingCombo.setRenderer(new VoicingRenderer());
        voicingCombo.addActionListener(e -> {
            if (!updatingUi && voicingCombo.getSelectedItem() instanceof VoicingStyle vs) {
                voicingStyle = vs;
                refresh();
            }
        });
        headerSub.add(voicingCombo);

        styleCombo = new JComboBox<>(STYLE_OPTIONS);
        styleCombo.setFont(StudioTheme.FONT_UI_SM);
        styleCombo.setBackground(StudioTheme.CARD);
        styleCombo.setForeground(StudioTheme.FG);
        styleCombo.setFocusable(false);
        styleCombo.setRenderer(new MatteRenderer());
        styleCombo.addActionListener(e -> {
            if (!updatingUi && styleCombo.getSelectedItem() instanceof String selected) {
                controller.setPreferredStyle(toStoredStyle(selected));
                shuffleVariations(false);
            }
        });
        headerSub.add(styleCombo);

        blindBtn = StudioComponents.studioButton("Cego", StudioIcons.eyeOff(StudioTheme.MUTED));
        blindBtn.setFont(StudioTheme.FONT_UI_SM);
        blindBtn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)
        ));
        blindBtn.addActionListener(e -> {
            blindMode = !blindMode;
            refresh();
        });
        headerSub.add(blindBtn);

        shuffleBtn = StudioComponents.iconButton(StudioIcons.shuffle(StudioTheme.FG), "Sortear variações de cor");
        shuffleBtn.setPreferredSize(new Dimension(30, 28));
        shuffleBtn.addActionListener(e -> shuffleVariations(true));
        headerSub.add(shuffleBtn);

        // --- North: Progression Builder bar + collapsible suggestions drawer ---
        JPanel topStack = new JPanel();
        topStack.setLayout(new BoxLayout(topStack, BoxLayout.Y_AXIS));
        topStack.setBackground(StudioTheme.CONTENT);

        JPanel builderBar = new JPanel(new BorderLayout(10, 0));
        builderBar.setBackground(StudioTheme.CARD);
        builderBar.setPreferredSize(new Dimension(0, 48));
        builderBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        builderBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        ));

        chipsRail = new JPanel();
        chipsRail.setLayout(new BoxLayout(chipsRail, BoxLayout.X_AXIS));
        chipsRail.setBackground(StudioTheme.CARD);

        JScrollPane chipsScroll = new JScrollPane(chipsRail);
        chipsScroll.setBorder(BorderFactory.createEmptyBorder());
        chipsScroll.getViewport().setBackground(StudioTheme.CARD);
        chipsScroll.setBackground(StudioTheme.CARD);
        chipsScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        chipsScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        chipsScroll.getHorizontalScrollBar().setUnitIncrement(16);
        builderBar.add(chipsScroll, BorderLayout.CENTER);

        JPanel pinnedRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        pinnedRight.setBackground(StudioTheme.CARD);

        suggestToggleBtn = StudioComponents.studioButton("Sugestões (0)", StudioIcons.spark(StudioTheme.WARNING));
        suggestToggleBtn.setFont(StudioTheme.FONT_UI_SM);
        suggestToggleBtn.addActionListener(e -> {
            suggestionsOpen = !suggestionsOpen;
            refresh();
        });

        playBuilderBtn = StudioComponents.primaryButton("Ouvir", StudioIcons.play(StudioTheme.PRIMARY_FG));
        playBuilderBtn.setFont(StudioTheme.FONT_UI_SM);
        playBuilderBtn.addActionListener(e -> playBuilderSequence());

        sendMetroBtn = StudioComponents.studioButton("Metrônomo", StudioIcons.arrowUR(StudioTheme.FG));
        sendMetroBtn.setFont(StudioTheme.FONT_UI_SM);
        sendMetroBtn.addActionListener(e -> sendBuilderToMetronome());

        clearBuilderBtn = StudioComponents.studioButton("Limpar", StudioIcons.trash(StudioTheme.MUTED));
        clearBuilderBtn.setFont(StudioTheme.FONT_UI_SM);
        clearBuilderBtn.addActionListener(e -> {
            builder.clear();
            controller.setPanelBuilder(builder);
            suggestionsOpen = false;
            refresh();
        });

        pinnedRight.add(suggestToggleBtn);
        pinnedRight.add(playBuilderBtn);
        pinnedRight.add(sendMetroBtn);
        pinnedRight.add(clearBuilderBtn);
        builderBar.add(pinnedRight, BorderLayout.EAST);

        builderBar.setAlignmentX(Component.LEFT_ALIGNMENT);
        topStack.add(builderBar);

        // Collapsible 2-column suggestions drawer (default hidden)
        suggestionsDrawer = new JPanel(new GridLayout(1, 2, 10, 0));
        suggestionsDrawer.setBackground(StudioTheme.CONTENT);
        suggestionsDrawer.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        suggestionsDrawer.setAlignmentX(Component.LEFT_ALIGNMENT);
        suggestionsDrawer.setVisible(false);

        JPanel arpCard = StudioComponents.sectionCard("DEDILHADO SUGERIDO", StudioTheme.CHART3);
        arpSuggestionBox = new JPanel();
        arpSuggestionBox.setLayout(new BoxLayout(arpSuggestionBox, BoxLayout.Y_AXIS));
        arpSuggestionBox.setBackground(StudioTheme.CARD);
        arpCard.add(arpSuggestionBox, BorderLayout.CENTER);
        suggestionsDrawer.add(arpCard);

        JPanel passCard = StudioComponents.sectionCard("PASSAGENS SUGERIDAS", StudioTheme.WARNING);
        passingSuggestionsBox = new JPanel();
        passingSuggestionsBox.setLayout(new BoxLayout(passingSuggestionsBox, BoxLayout.Y_AXIS));
        passingSuggestionsBox.setBackground(StudioTheme.CARD);
        passCard.add(passingSuggestionsBox, BorderLayout.CENTER);
        suggestionsDrawer.add(passCard);

        topStack.add(suggestionsDrawer);
        add(topStack, BorderLayout.NORTH);

        // --- Center: 3 Harmonic Sections ---
        sectionsContainer = new JPanel();
        sectionsContainer.setLayout(new BoxLayout(sectionsContainer, BoxLayout.Y_AXIS));
        sectionsContainer.setBackground(StudioTheme.CONTENT);
        add(sectionsContainer, BorderLayout.CENTER);
    }

    @Override
    public JComponent getHeaderSubComponent() {
        return headerSub;
    }

    @Override
    public void onModeShown() {
        builder.clear();
        builder.addAll(controller.getPanelBuilder());
        refresh();
    }

    @Override
    public void onModeHidden() {
        // No local timers in GridPanel.
    }

    @Override
    public void refresh() {
        updatingUi = true;
        try {
            voicingCombo.setSelectedItem(voicingStyle);
            styleCombo.setSelectedItem(toDisplayStyle(controller.getPreferredStyle()));

            blindBtn.setText(blindMode ? "Cego: ON" : "Cego");
            blindBtn.setIcon(blindMode ? StudioIcons.eyeOff(StudioTheme.WARNING) : StudioIcons.eye(StudioTheme.MUTED));
            StudioComponents.setToggleOn(blindBtn, blindMode);
            blindBtn.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(blindMode ? StudioTheme.WARNING : StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(4, 8, 4, 8)
            ));

            List<PassingIdea> passingIdeas = computePassingIdeas();
            int totalSuggestions = builder.isEmpty() ? 0 : (1 + passingIdeas.size());
            suggestToggleBtn.setText("Sugestões (" + totalSuggestions + ")");
            suggestToggleBtn.setEnabled(!builder.isEmpty());
            StudioComponents.setToggleOn(suggestToggleBtn, suggestionsOpen && !builder.isEmpty());

            boolean hasBuilder = !builder.isEmpty();
            playBuilderBtn.setEnabled(hasBuilder);
            sendMetroBtn.setEnabled(hasBuilder);
            clearBuilderBtn.setEnabled(hasBuilder);

            rebuildChipsRail();
            rebuildSuggestionsDrawer(passingIdeas);
            suggestionsDrawer.setVisible(suggestionsOpen && hasBuilder);

            rebuildSections();

            if (selectedSection >= 0 && selectedSlot >= 0 && !blindMode) {
                VoicedChord sel = chordForSlot(selectedSection, selectedSlot);
                pianoDock.setActiveChord(sel, sel.symbol() + "  ·  " + sel.formula());
            } else if (blindMode) {
                pianoDock.setState(
                        null,
                        "Modo Cego ativo — ouça os cartões sem ver as teclas",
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

    private void rebuildChipsRail() {
        chipsRail.removeAll();
        int keyPc = controller.getKeyPc();
        AccidentalMode acc = controller.getAccidentalMode();
        NotationStyle not = controller.getNotationStyle();

        if (builder.isEmpty()) {
            JLabel hint = new JLabel("Clique em + nos acordes abaixo para montar sua progressão (máx. " + MAX_BUILDER + ").");
            hint.setFont(StudioTheme.FONT_UI_SM);
            hint.setForeground(StudioTheme.MUTED);
            chipsRail.add(hint);
            chipsRail.add(Box.createHorizontalStrut(10));

            JButton suggestProg = StudioComponents.studioButton("Sugerir Progressão", StudioIcons.spark(StudioTheme.PRIMARY));
            suggestProg.setFont(StudioTheme.FONT_UI_SM);
            suggestProg.addActionListener(e -> loadSuggestedProgression());
            chipsRail.add(suggestProg);
        } else {
            for (int i = 0; i < builder.size(); i++) {
                final int idx = i;
                SavedChordEntry entry = builder.get(i);
                ChordQuality q = ChordQuality.fromKey(entry.getQualityKey()).orElse(ChordQuality.MAJ9);
                VoicingStyle vs = parseVoicing(entry.getVoicingName());
                int rootPc = NoteName.wrapPc(keyPc + entry.getOffset());
                VoicedChord chord = VoicingEngine.applyVoicing(rootPc, q, vs, acc, not, "", null);

                JPanel chip = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));
                chip.setBackground(StudioTheme.BG);
                chip.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1));
                chip.setMaximumSize(new Dimension(180, 32));
                chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

                JLabel numLbl = new JLabel(String.valueOf(i + 1));
                numLbl.setFont(StudioTheme.FONT_MONO_BOLD);
                numLbl.setForeground(StudioTheme.PRIMARY);
                chip.add(numLbl);

                JLabel symLbl = new JLabel(blindMode ? "?" : StudioComponents.formatChordHtml(chord.symbol(), 13));
                symLbl.setForeground(StudioTheme.FG);
                chip.add(symLbl);

                JButton removeBtn = new JButton(StudioIcons.close(StudioTheme.MUTED));
                removeBtn.setToolTipText("Remover acorde");
                removeBtn.setBorder(BorderFactory.createEmptyBorder(1, 2, 1, 2));
                removeBtn.setContentAreaFilled(false);
                removeBtn.setFocusPainted(false);
                removeBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                removeBtn.addActionListener(e -> {
                    builder.remove(idx);
                    controller.setPanelBuilder(builder);
                    refresh();
                });
                chip.add(removeBtn);

                chip.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        controller.playChord(chord);
                        if (!blindMode) {
                            pianoDock.setActiveChord(chord, chord.symbol() + "  ·  " + chord.formula());
                        }
                    }
                });

                chipsRail.add(chip);
                if (i < builder.size() - 1) {
                    JLabel arrow = new JLabel("->");
                    arrow.setFont(StudioTheme.FONT_MONO);
                    arrow.setForeground(StudioTheme.BORDER_STRONG);
                    chipsRail.add(Box.createHorizontalStrut(4));
                    chipsRail.add(arrow);
                    chipsRail.add(Box.createHorizontalStrut(4));
                }
            }
        }
        chipsRail.revalidate();
        chipsRail.repaint();
    }

    private void rebuildSuggestionsDrawer(List<PassingIdea> passingIdeas) {
        arpSuggestionBox.removeAll();
        passingSuggestionsBox.removeAll();
        if (builder.isEmpty()) {
            return;
        }

        // Left: Arpeggio suggestion based on first chord in builder
        SavedChordEntry first = builder.get(0);
        ChordQuality firstQ = ChordQuality.fromKey(first.getQualityKey()).orElse(ChordQuality.MAJ9);
        ArpeggioPattern arp = CurriculumCatalog.suggestArpPatternForBuilder(firstQ);

        JLabel arpName = new JLabel(arp.name() + "  ·  " + arp.style() + "  ·  " + arp.bpm() + " BPM");
        arpName.setFont(StudioTheme.FONT_UI_BOLD);
        arpName.setForeground(StudioTheme.FG);
        arpName.setAlignmentX(Component.LEFT_ALIGNMENT);
        arpSuggestionBox.add(arpName);
        arpSuggestionBox.add(Box.createVerticalStrut(4));

        JLabel arpDesc = new JLabel("<html><body style='width:320px'>" + StudioComponents.escapeHtml(arp.desc()) + "</body></html>");
        arpDesc.setFont(StudioTheme.FONT_UI_SM);
        arpDesc.setForeground(StudioTheme.MUTED);
        arpDesc.setAlignmentX(Component.LEFT_ALIGNMENT);
        arpSuggestionBox.add(arpDesc);
        arpSuggestionBox.add(Box.createVerticalStrut(8));

        JButton openArpBtn = StudioComponents.studioButton("Abrir", StudioIcons.arrowUR(StudioTheme.CHART3));
        openArpBtn.setFont(StudioTheme.FONT_UI_SM);
        openArpBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        openArpBtn.addActionListener(e -> {
            if (navigate != null) {
                navigate.accept(ModeId.ARPEGGIO);
            } else {
                controller.switchMode(ModeId.ARPEGGIO);
            }
        });
        arpSuggestionBox.add(openArpBtn);

        // Right: Passing chord suggestions between consecutive chords
        if (passingIdeas.isEmpty()) {
            JLabel none = new JLabel("Adicione pelo menos 2 acordes para ver passagens.");
            none.setFont(StudioTheme.FONT_UI_SM);
            none.setForeground(StudioTheme.MUTED);
            none.setAlignmentX(Component.LEFT_ALIGNMENT);
            passingSuggestionsBox.add(none);
        } else {
            int keyPc = controller.getKeyPc();
            AccidentalMode acc = controller.getAccidentalMode();
            NotationStyle not = controller.getNotationStyle();
            int shown = Math.min(4, passingIdeas.size());
            for (int i = 0; i < shown; i++) {
                PassingIdea idea = passingIdeas.get(i);
                VoicedChord pChord = VoicingEngine.applyVoicing(
                        idea.chord().rootPc(), idea.chord().quality(), voicingStyle, acc, not, "", null
                );
                int relOffset = NoteName.wrapPc(idea.chord().rootPc() - keyPc);

                JPanel row = new JPanel(new BorderLayout(8, 0));
                row.setBackground(StudioTheme.BG);
                row.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                        BorderFactory.createEmptyBorder(5, 8, 5, 8)
                ));
                row.setAlignmentX(Component.LEFT_ALIGNMENT);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

                JLabel info = new JLabel(StudioComponents.formatChordHtml(pChord.symbol(), 13));
                info.setForeground(StudioTheme.FG);
                row.add(info, BorderLayout.WEST);

                JLabel tag = new JLabel(idea.chord().tag());
                tag.setFont(StudioTheme.FONT_UI_SM);
                tag.setForeground(StudioTheme.MUTED);
                row.add(tag, BorderLayout.CENTER);

                JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
                btns.setBackground(StudioTheme.BG);
                JButton hear = StudioComponents.iconButton(StudioIcons.play(StudioTheme.FG), "Ouvir passagem");
                hear.setPreferredSize(new Dimension(26, 24));
                hear.addActionListener(e -> {
                    controller.playChord(pChord);
                    if (!blindMode) {
                        pianoDock.setActiveChord(pChord, pChord.symbol() + "  ·  " + idea.chord().tag());
                    }
                });
                JButton add = StudioComponents.iconButton(StudioIcons.plus(StudioTheme.SUCCESS), "Inserir na progressão");
                add.setPreferredSize(new Dimension(26, 24));
                add.setEnabled(builder.size() < MAX_BUILDER);
                add.addActionListener(e -> {
                    if (builder.size() >= MAX_BUILDER) {
                        controller.showToast("Limite máximo de " + MAX_BUILDER + " acordes atingido.");
                        return;
                    }
                    int safePos = Math.max(0, Math.min(builder.size(), idea.insertIndex()));
                    builder.add(safePos, new SavedChordEntry(
                            relOffset, idea.chord().quality().key(), voicingStyle.name(), HarmonicFunction.PASSING.name()
                    ));
                    controller.setPanelBuilder(builder);
                    refresh();
                });
                btns.add(hear);
                btns.add(add);
                row.add(btns, BorderLayout.EAST);

                passingSuggestionsBox.add(row);
                if (i < shown - 1) {
                    passingSuggestionsBox.add(Box.createVerticalStrut(4));
                }
            }
        }
        arpSuggestionBox.revalidate();
        arpSuggestionBox.repaint();
        passingSuggestionsBox.revalidate();
        passingSuggestionsBox.repaint();
    }

    private void rebuildSections() {
        sectionsContainer.removeAll();
        for (int s = 0; s < sections.size(); s++) {
            HarmonicSection sec = sections.get(s);
            Color accent = functionColor(sec.function());

            JPanel sectionBlock = new JPanel(new BorderLayout(0, 8));
            sectionBlock.setBackground(StudioTheme.CONTENT);
            sectionBlock.setAlignmentX(Component.LEFT_ALIGNMENT);

            JPanel secHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            secHeader.setBackground(StudioTheme.CONTENT);
            JPanel bar = new JPanel();
            bar.setBackground(accent);
            bar.setPreferredSize(new Dimension(3, 14));
            secHeader.add(bar);

            JLabel secTitle = new JLabel(sec.name().toUpperCase(Locale.ROOT));
            secTitle.setFont(StudioTheme.FONT_UI_BOLD);
            secTitle.setForeground(accent);
            secHeader.add(secTitle);

            JLabel secSub = new JLabel(sec.subtitle());
            secSub.setFont(StudioTheme.FONT_UI_SM);
            secSub.setForeground(StudioTheme.MUTED);
            secHeader.add(secSub);
            sectionBlock.add(secHeader, BorderLayout.NORTH);

            JPanel cardsRow = new JPanel(new GridLayout(1, 3, 10, 0));
            cardsRow.setBackground(StudioTheme.CONTENT);
            for (int c = 0; c < sec.slots().size(); c++) {
                cardsRow.add(buildChordCard(s, c, sec.slots().get(c), sec.function(), accent));
            }
            sectionBlock.add(cardsRow, BorderLayout.CENTER);

            sectionsContainer.add(sectionBlock);
            if (s < sections.size() - 1) {
                sectionsContainer.add(Box.createVerticalStrut(14));
            }
        }
        sectionsContainer.revalidate();
        sectionsContainer.repaint();
    }

    private JPanel buildChordCard(int secIdx, int slotIdx, GridSlot slot, HarmonicFunction fn, Color accent) {
        VoicedChord chord = chordForSlot(secIdx, slotIdx);
        boolean selected = (secIdx == selectedSection && slotIdx == selectedSlot);

        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setBackground(selected ? StudioTheme.surfaceTint(StudioTheme.CARD, StudioTheme.PRIMARY, 0.18f) : StudioTheme.CARD);
        card.setPreferredSize(new Dimension(220, 142));
        card.setMinimumSize(new Dimension(180, 138));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(selected ? StudioTheme.PRIMARY : StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        // Top row: Roman badge + formula + order badges + "+" button
        JPanel topRow = new JPanel(new BorderLayout(6, 0));
        topRow.setOpaque(false);

        JPanel topLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        topLeft.setOpaque(false);
        JLabel romanBadge = new JLabel(slot.roman());
        romanBadge.setFont(StudioTheme.FONT_MONO_BOLD);
        romanBadge.setForeground(accent);
        romanBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(accent, 1),
                BorderFactory.createEmptyBorder(1, 5, 1, 5)
        ));
        topLeft.add(romanBadge);

        JLabel formulaLbl = new JLabel(blindMode ? "Oculto" : chord.formula());
        formulaLbl.setFont(StudioTheme.FONT_MONO);
        formulaLbl.setForeground(StudioTheme.MUTED);
        topLeft.add(formulaLbl);
        topRow.add(topLeft, BorderLayout.WEST);

        JPanel topRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 0));
        topRight.setOpaque(false);
        List<Integer> positions = findBuilderPositions(slot.degreeOffset(), chord.quality());
        for (Integer pos : positions) {
            JLabel badge = new JLabel(String.valueOf(pos));
            badge.setFont(StudioTheme.FONT_MONO_BOLD);
            badge.setForeground(StudioTheme.PRIMARY_FG);
            badge.setBackground(StudioTheme.PRIMARY);
            badge.setOpaque(true);
            badge.setBorder(BorderFactory.createEmptyBorder(1, 5, 1, 5));
            topRight.add(badge);
        }

        JButton addBtn = StudioComponents.iconButton(StudioIcons.plus(StudioTheme.FG), "Adicionar à progressão");
        addBtn.setPreferredSize(new Dimension(24, 24));
        addBtn.addActionListener(e -> addToBuilder(slot.degreeOffset(), chord.quality(), fn));
        topRight.add(addBtn);
        topRow.add(topRight, BorderLayout.EAST);
        card.add(topRow, BorderLayout.NORTH);

        // Center: Chord symbol + notes
        JPanel mid = new JPanel();
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        mid.setOpaque(false);

        JLabel symLbl = new JLabel(blindMode ? StudioComponents.formatChordHtml("?", 22) : StudioComponents.formatChordHtml(chord.symbol(), 22));
        symLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        mid.add(symLbl);
        mid.add(Box.createVerticalStrut(3));

        JLabel notesLbl = new JLabel(blindMode ? "Modo Cego — clique para ouvir" : String.join(" · ", chord.noteNames()));
        notesLbl.setFont(StudioTheme.FONT_MONO);
        notesLbl.setForeground(StudioTheme.MUTED);
        notesLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        mid.add(notesLbl);
        card.add(mid, BorderLayout.CENTER);

        // South: MiniPianoPanel or Oculto bar
        if (blindMode) {
            JLabel hiddenBar = new JLabel("Oculto", SwingConstants.CENTER);
            hiddenBar.setFont(StudioTheme.FONT_MONO_BOLD);
            hiddenBar.setForeground(StudioTheme.MUTED);
            hiddenBar.setBackground(StudioTheme.BG);
            hiddenBar.setOpaque(true);
            hiddenBar.setPreferredSize(new Dimension(180, 34));
            hiddenBar.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER, 1));
            card.add(hiddenBar, BorderLayout.SOUTH);
        } else {
            PianoDockPanel.MiniPianoPanel mini = new PianoDockPanel.MiniPianoPanel();
            mini.setChord(chord);
            mini.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER, 1));
            card.add(mini, BorderLayout.SOUTH);
        }

        card.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                selectedSection = secIdx;
                selectedSlot = slotIdx;
                controller.playChord(chord);
                refresh();
            }
        });
        return card;
    }

    private void addToBuilder(int offset, ChordQuality q, HarmonicFunction fn) {
        if (builder.size() >= MAX_BUILDER) {
            controller.showToast("Limite máximo de " + MAX_BUILDER + " acordes na progressão.");
            return;
        }
        builder.add(new SavedChordEntry(NoteName.wrapPc(offset), q.key(), voicingStyle.name(), fn.name()));
        controller.setPanelBuilder(builder);
        refresh();
    }

    private void loadSuggestedProgression() {
        builder.clear();
        builder.add(new SavedChordEntry(2, ChordQuality.M9.key(), voicingStyle.name(), HarmonicFunction.SUBDOMINANT.name()));
        builder.add(new SavedChordEntry(7, ChordQuality.DOM13.key(), voicingStyle.name(), HarmonicFunction.DOMINANT.name()));
        builder.add(new SavedChordEntry(0, ChordQuality.MAJ9.key(), voicingStyle.name(), HarmonicFunction.TONIC.name()));
        builder.add(new SavedChordEntry(9, ChordQuality.M9.key(), voicingStyle.name(), HarmonicFunction.TONIC.name()));
        controller.setPanelBuilder(builder);
        controller.showToast("Progressão sugerida carregada (ii–V–I–vi).");
        refresh();
    }

    private void playBuilderSequence() {
        if (builder.isEmpty()) {
            return;
        }
        int keyPc = controller.getKeyPc();
        AccidentalMode acc = controller.getAccidentalMode();
        NotationStyle not = controller.getNotationStyle();
        List<VoicedChord> chords = new ArrayList<>(builder.size());
        for (SavedChordEntry entry : builder) {
            ChordQuality q = ChordQuality.fromKey(entry.getQualityKey()).orElse(ChordQuality.MAJ9);
            VoicingStyle vs = parseVoicing(entry.getVoicingName());
            int rootPc = NoteName.wrapPc(keyPc + entry.getOffset());
            chords.add(VoicingEngine.applyVoicing(rootPc, q, vs, acc, not, "", null));
        }
        controller.playChordSequence(chords, 84);
    }

    private void sendBuilderToMetronome() {
        if (builder.isEmpty()) {
            return;
        }
        controller.setCustomMetroChords(builder);
        controller.showToast("Progressão enviada ao Metrônomo.");
        if (navigate != null) {
            navigate.accept(ModeId.METRONOME);
        } else {
            controller.switchMode(ModeId.METRONOME);
        }
    }

    private void shuffleVariations(boolean announce) {
        String pref = controller.getPreferredStyle();
        List<ChordQuality> preferredPool = (pref == null || pref.equalsIgnoreCase("Nenhum"))
                ? List.of()
                : CurriculumCatalog.filteredLushQualities(pref);

        for (int s = 0; s < sections.size(); s++) {
            HarmonicSection sec = sections.get(s);
            ChordQuality[] arr = activeQualities.get(s);
            for (int c = 0; c < sec.slots().size(); c++) {
                List<ChordQuality> vars = sec.slots().get(c).variations();
                if (vars.isEmpty()) {
                    continue;
                }
                List<ChordQuality> candidates = new ArrayList<>();
                for (ChordQuality q : vars) {
                    if (preferredPool.contains(q)) {
                        candidates.add(q);
                    }
                }
                if (candidates.isEmpty()) {
                    candidates = vars;
                }
                arr[c] = candidates.get(rng.nextInt(candidates.size()));
            }
        }
        refresh();
        if (announce) {
            controller.showToast("Variações harmônicas atualizadas.");
        }
    }

    private List<PassingIdea> computePassingIdeas() {
        if (builder.size() < 2) {
            return List.of();
        }
        int keyPc = controller.getKeyPc();
        List<PassingIdea> result = new ArrayList<>();
        for (int i = 0; i < builder.size() - 1; i++) {
            SavedChordEntry from = builder.get(i);
            SavedChordEntry to = builder.get(i + 1);
            ChordQuality fromQ = ChordQuality.fromKey(from.getQualityKey()).orElse(ChordQuality.MAJ9);
            ChordQuality toQ = ChordQuality.fromKey(to.getQualityKey()).orElse(ChordQuality.MAJ9);
            List<ReharmEngine.PassingChord> pcs = CurriculumCatalog.suggestPassingIdeasForBuilder(
                    from.getOffset(), fromQ, to.getOffset(), toQ, keyPc
            );
            for (ReharmEngine.PassingChord pc : pcs) {
                result.add(new PassingIdea(i + 1, pc));
            }
        }
        return result;
    }

    private List<Integer> findBuilderPositions(int offset, ChordQuality quality) {
        int wrapped = NoteName.wrapPc(offset);
        String key = quality.key();
        List<Integer> positions = new ArrayList<>();
        for (int i = 0; i < builder.size(); i++) {
            SavedChordEntry e = builder.get(i);
            if (NoteName.wrapPc(e.getOffset()) == wrapped && key.equals(e.getQualityKey())) {
                positions.add(i + 1);
            }
        }
        return positions;
    }

    private VoicedChord chordForSlot(int secIdx, int slotIdx) {
        GridSlot slot = sections.get(secIdx).slots().get(slotIdx);
        ChordQuality q = activeQualities.get(secIdx)[slotIdx];
        int rootPc = NoteName.wrapPc(controller.getKeyPc() + slot.degreeOffset());
        return VoicingEngine.applyVoicing(
                rootPc, q, voicingStyle, controller.getAccidentalMode(), controller.getNotationStyle(), slot.roman(), null
        );
    }

    private static Color functionColor(HarmonicFunction fn) {
        return switch (fn) {
            case TONIC -> StudioTheme.PRIMARY;
            case SUBDOMINANT -> StudioTheme.SUCCESS;
            case DOMINANT -> StudioTheme.WARNING;
            case PASSING -> StudioTheme.CHART3;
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

    private static String toStoredStyle(String display) {
        if (display == null || display.startsWith("Nenhum")) {
            return "Nenhum";
        }
        if (display.startsWith("Jazz")) {
            return "Jazz";
        }
        return display;
    }

    private static String toDisplayStyle(String stored) {
        if (stored == null || stored.isBlank() || stored.equalsIgnoreCase("Nenhum")) {
            return STYLE_OPTIONS[0];
        }
        if (stored.equalsIgnoreCase("Jazz") || stored.equalsIgnoreCase("Lo-Fi")) {
            return STYLE_OPTIONS[2];
        }
        for (String opt : STYLE_OPTIONS) {
            if (opt.equalsIgnoreCase(stored)) {
                return opt;
            }
        }
        return STYLE_OPTIONS[0];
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
