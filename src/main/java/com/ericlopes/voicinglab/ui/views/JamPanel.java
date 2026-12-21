package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.ChordDetector;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ChordTone;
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
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Mode 9: Free jam sandbox with real-time chord detection and continuation suggestions.
 */
@SuppressWarnings("serial")
public final class JamPanel extends JPanel implements ModeView {

    private final AppController controller;
    private final PianoDockPanel pianoDock;

    private final JButton sustainBtn;
    private final JLabel statusBadge;
    private final JLabel symbolLabel;
    private final JLabel formulaLabel;
    private final JLabel vibeLabel;
    private final JPanel notesStrip;
    private final JPanel suggestionsGrid;

    private final TreeSet<Integer> heldNotes = new TreeSet<>();
    private boolean sustainEnabled;

    public JamPanel(AppController controller, PianoDockPanel pianoDock) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");

        setLayout(new BorderLayout(0, 14));
        setBackground(StudioTheme.CONTENT);
        setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        // --- Top toolbar ---
        JPanel topBar = new JPanel(new BorderLayout(10, 0));
        topBar.setBackground(StudioTheme.CARD);
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)
        ));

        JLabel title = new JLabel("Toque livremente no teclado MIDI, PC ou clique nas teclas para detectar acordes.");
        title.setFont(StudioTheme.FONT_UI_SM);
        title.setForeground(StudioTheme.MUTED);
        topBar.add(title, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setBackground(StudioTheme.CARD);

        sustainBtn = StudioComponents.studioButton("Sustain", null);
        sustainBtn.addActionListener(e -> {
            sustainEnabled = !sustainEnabled;
            StudioComponents.setToggleOn(sustainBtn, sustainEnabled);
            updateDisplay();
        });
        actions.add(sustainBtn);

        JButton exampleBtn = StudioComponents.studioButton("Exemplo (ii11)", StudioIcons.spark(StudioTheme.PRIMARY));
        exampleBtn.addActionListener(e -> loadExampleIi11());
        actions.add(exampleBtn);

        JButton clearBtn = StudioComponents.studioButton("Limpar", StudioIcons.trash(StudioTheme.MUTED));
        clearBtn.addActionListener(e -> {
            heldNotes.clear();
            updateDisplay();
        });
        actions.add(clearBtn);

        topBar.add(actions, BorderLayout.EAST);

        // --- Hero detection zone ---
        JPanel heroCard = new JPanel();
        heroCard.setBackground(StudioTheme.CARD);
        heroCard.setLayout(new BoxLayout(heroCard, BoxLayout.Y_AXIS));
        heroCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(26, 22, 24, 22)
        ));

        statusBadge = new JLabel("Toque 2+ notas");
        statusBadge.setFont(StudioTheme.FONT_MONO_BOLD);
        statusBadge.setForeground(StudioTheme.MUTED);
        statusBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                BorderFactory.createEmptyBorder(3, 10, 3, 10)
        ));
        statusBadge.setAlignmentX(Component.CENTER_ALIGNMENT);

        symbolLabel = new JLabel(StudioComponents.formatChordHtml("--", 48));
        symbolLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        formulaLabel = new JLabel("Aguardando notas no teclado");
        formulaLabel.setFont(StudioTheme.FONT_MONO);
        formulaLabel.setForeground(StudioTheme.MUTED);
        formulaLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        vibeLabel = new JLabel(" ");
        vibeLabel.setFont(StudioTheme.FONT_UI);
        vibeLabel.setForeground(StudioTheme.MUTED);
        vibeLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        notesStrip = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 4));
        notesStrip.setBackground(StudioTheme.CARD);
        notesStrip.setAlignmentX(Component.CENTER_ALIGNMENT);

        heroCard.add(statusBadge);
        heroCard.add(Box.createVerticalStrut(12));
        heroCard.add(symbolLabel);
        heroCard.add(Box.createVerticalStrut(8));
        heroCard.add(formulaLabel);
        heroCard.add(Box.createVerticalStrut(6));
        heroCard.add(vibeLabel);
        heroCard.add(Box.createVerticalStrut(14));
        heroCard.add(notesStrip);

        // --- 3-column continuation suggestions ---
        JPanel suggSection = new JPanel(new BorderLayout(0, 8));
        suggSection.setBackground(StudioTheme.CONTENT);

        JLabel suggTitle = new JLabel("Continuações sugeridas (clique para ouvir e carregar)");
        suggTitle.setFont(StudioTheme.FONT_UI_BOLD);
        suggTitle.setForeground(StudioTheme.MUTED);
        suggSection.add(suggTitle, BorderLayout.NORTH);

        suggestionsGrid = new JPanel(new GridLayout(1, 3, 12, 0));
        suggestionsGrid.setBackground(StudioTheme.CONTENT);
        suggestionsGrid.setPreferredSize(new Dimension(0, 120));
        suggSection.add(suggestionsGrid, BorderLayout.CENTER);

        JPanel stack = new JPanel(new BorderLayout(0, 14));
        stack.setBackground(StudioTheme.CONTENT);
        stack.add(heroCard, BorderLayout.NORTH);
        stack.add(suggSection, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 0));
        center.setBackground(StudioTheme.CONTENT);
        center.add(stack, BorderLayout.NORTH);

        add(topBar, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);

        updateDisplay();
    }

    @Override
    public JComponent getHeaderSubComponent() {
        return null;
    }

    @Override
    public void refresh() {
        updateDisplay();
    }

    @Override
    public void onModeShown() {
        updateDisplay();
    }

    @Override
    public void onModeHidden() {
        // No mode-local timers in JamPanel.
    }

    @Override
    public void onMidiNoteOn(int midi, int velocity) {
        if (midi < 0 || midi > 127) {
            return;
        }
        if (sustainEnabled && heldNotes.contains(midi)) {
            heldNotes.remove(midi);
        } else {
            heldNotes.add(midi);
        }
        updateDisplay();
    }

    @Override
    public void onMidiNoteOff(int midi) {
        if (!sustainEnabled) {
            if (heldNotes.remove(midi)) {
                updateDisplay();
            }
        }
    }

    private void loadExampleIi11() {
        int iiRoot = NoteName.wrapPc(controller.getKeyPc() + 2);
        VoicedChord ii11 = VoicingEngine.applyVoicing(
                iiRoot, ChordQuality.M11, VoicingStyle.ABERTO,
                controller.getAccidentalMode(), controller.getNotationStyle(), "ii", null
        );
        heldNotes.clear();
        for (int m : ii11.midiNotes()) {
            heldNotes.add(m);
        }
        controller.playChord(ii11);
        updateDisplay();
    }

    private void updateDisplay() {
        notesStrip.removeAll();
        for (int midi : heldNotes) {
            String noteLbl = NoteName.midiToLabel(midi, controller.getAccidentalMode());
            JButton pill = StudioComponents.studioButton(noteLbl, null);
            pill.setFont(StudioTheme.FONT_MONO_BOLD);
            pill.addActionListener(e -> controller.playNote(midi, 0.9));
            notesStrip.add(pill);
        }
        notesStrip.revalidate();
        notesStrip.repaint();

        Optional<ChordDetector.DetectedChord> detectedOpt = ChordDetector.detect(
                heldNotes, controller.getAccidentalMode(), controller.getNotationStyle()
        );

        suggestionsGrid.removeAll();
        boolean exact = false;
        String dockReadout;

        if (detectedOpt.isEmpty()) {
            statusBadge.setText("Toque 2+ notas");
            statusBadge.setForeground(StudioTheme.MUTED);
            statusBadge.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                    BorderFactory.createEmptyBorder(3, 10, 3, 10)
            ));
            symbolLabel.setText(StudioComponents.formatChordHtml(heldNotes.isEmpty() ? "--" : NoteName.format(heldNotes.first(), controller.getAccidentalMode()), 48));
            formulaLabel.setText(heldNotes.isEmpty() ? "Nenhuma nota pressionada" : "Toque mais uma nota para identificar o acorde");
            vibeLabel.setText("Dica: clique em Exemplo (ii11) para testar uma sonoridade aberta.");
            dockReadout = heldNotes.isEmpty() ? "Jam livre · toque no teclado" : heldNotes.size() + " nota ativa";
            populateEmptySuggestions();
        } else {
            ChordDetector.DetectedChord detected = detectedOpt.get();
            exact = detected.exact();
            statusBadge.setText(exact ? "Exato" : "Mais próximo");
            Color badgeColor = exact ? StudioTheme.SUCCESS : StudioTheme.WARNING;
            statusBadge.setForeground(badgeColor);
            statusBadge.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(badgeColor, 1),
                    BorderFactory.createEmptyBorder(3, 10, 3, 10)
            ));
            symbolLabel.setText(StudioComponents.formatChordHtml(detected.symbol(), 48));
            formulaLabel.setText(detected.formula());
            vibeLabel.setText(detected.vibe());
            dockReadout = detected.symbol() + "  ·  " + (exact ? "Exato" : "Mais próximo");

            List<ChordDetector.NextSuggestion> suggs = detected.suggestions();
            for (ChordDetector.NextSuggestion s : suggs) {
                suggestionsGrid.add(buildSuggestionCard(s));
            }
        }
        suggestionsGrid.revalidate();
        suggestionsGrid.repaint();

        Map<Integer, PianoDockPanel.KeyColor> colorMap = new HashMap<>(heldNotes.size() * 2);
        Color keyColor = exact ? StudioTheme.SUCCESS : StudioTheme.PRIMARY;
        for (int midi : heldNotes) {
            colorMap.put(midi, new PianoDockPanel.KeyColor(keyColor));
        }
        pianoDock.setState(null, dockReadout, "input", colorMap, Collections.emptySet(), Collections.emptySet(), controller.isShowPianoQwerty());
    }

    private void populateEmptySuggestions() {
        int keyPc = controller.getKeyPc();
        List<ChordDetector.NextSuggestion> starters = List.of(
                new ChordDetector.NextSuggestion("Tônica acolhedora", VoicingEngine.applyVoicing(keyPc, ChordQuality.MAJ9, VoicingStyle.ABERTO, controller.getAccidentalMode(), controller.getNotationStyle(), "I", null)),
                new ChordDetector.NextSuggestion("Subdominante aberto", VoicingEngine.applyVoicing(NoteName.wrapPc(keyPc + 5), ChordQuality.MAJ7_SHARP11, VoicingStyle.ABERTO, controller.getAccidentalMode(), controller.getNotationStyle(), "IV", null)),
                new ChordDetector.NextSuggestion("Dominante suspenso", VoicingEngine.applyVoicing(NoteName.wrapPc(keyPc + 7), ChordQuality.SUS9, VoicingStyle.ABERTO, controller.getAccidentalMode(), controller.getNotationStyle(), "V", null))
        );
        for (ChordDetector.NextSuggestion s : starters) {
            suggestionsGrid.add(buildSuggestionCard(s));
        }
    }

    private JPanel buildSuggestionCard(ChordDetector.NextSuggestion suggestion) {
        VoicedChord chord = suggestion.chord();
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(StudioTheme.CARD);
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));

        JLabel romanLbl = new JLabel(chord.roman().isEmpty() ? "Sugestão" : chord.roman());
        romanLbl.setFont(StudioTheme.FONT_MONO_BOLD);
        romanLbl.setForeground(StudioTheme.PRIMARY);
        romanLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel symLbl = new JLabel(StudioComponents.formatChordHtml(chord.symbol(), 28));
        symLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel whyLbl = new JLabel("<html><body style='width:200px'>" + StudioComponents.escapeHtml(suggestion.why()) + "</body></html>");
        whyLbl.setFont(StudioTheme.FONT_UI_SM);
        whyLbl.setForeground(StudioTheme.FG);
        whyLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel trickLbl = new JLabel(chord.handTrick());
        trickLbl.setFont(StudioTheme.FONT_MONO);
        trickLbl.setForeground(StudioTheme.MUTED);
        trickLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        card.add(romanLbl);
        card.add(Box.createVerticalStrut(6));
        card.add(symLbl);
        card.add(Box.createVerticalStrut(8));
        card.add(whyLbl);
        card.add(Box.createVerticalStrut(6));
        card.add(trickLbl);

        card.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                card.setBackground(StudioTheme.ACCENT);
                card.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                        BorderFactory.createEmptyBorder(14, 16, 14, 16)
                ));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                card.setBackground(StudioTheme.CARD);
                card.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                        BorderFactory.createEmptyBorder(14, 16, 14, 16)
                ));
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                heldNotes.clear();
                for (int m : chord.midiNotes()) {
                    heldNotes.add(m);
                }
                controller.playChord(chord);
                updateDisplay();
            }
        });
        return card;
    }
}
