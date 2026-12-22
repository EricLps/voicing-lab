package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.ChordParser;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.ReharmStyle;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.VoicingStyle;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioIcons;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Spacious modal composer for typing or building chord progressions up to 8 bars.
 */
@SuppressWarnings("serial")
public final class CifraComposerDialog extends JDialog {

    private static final int MIN_BPM = 50;
    private static final int MAX_BPM = 150;
    private static final String[] QUICK_PRESETS = {
            "C G Am F", "Dm G C A", "F G Em Am", "G D Em C", "Am F C G"
    };
    private static final ChordQuality[] QUICK_QUALITIES = {
            ChordQuality.MAJ, ChordQuality.MIN, ChordQuality.DOM7, ChordQuality.MAJ7, ChordQuality.M7,
            ChordQuality.MAJ9, ChordQuality.M9, ChordQuality.M11, ChordQuality.SUS9, ChordQuality.ADD9
    };

    public record Result(String rawCifra, ReharmStyle style, int bpm, int beats) {
    }

    private final AppController controller;
    private final Consumer<Result> onApply;

    private final JTextField cifraField;
    private final Timer previewDebounceTimer;
    private final JPanel previewStrip;
    private final JLabel previewCountLabel;
    private final JButton[] rootButtons = new JButton[12];
    private final JButton[] qualityButtons = new JButton[QUICK_QUALITIES.length];
    private final JLabel pickerTrickLabel;
    private final JButton addPickedBtn;
    private final StudioComponents.SegmentedGroup styleGroup;
    private final JSlider bpmSlider;
    private final JLabel bpmLabel;
    private final StudioComponents.SegmentedGroup beatsGroup;
    private final JButton applyBtn;

    private int selectedRootPc;
    private ChordQuality selectedQuality = ChordQuality.MAJ;
    private ReharmStyle selectedStyle;
    private int selectedBpm;
    private int selectedBeats;

    public CifraComposerDialog(
            Window owner,
            AppController controller,
            String initialCifra,
            ReharmStyle initialStyle,
            int initialBpm,
            int initialBeats,
            Consumer<Result> onApply
    ) {
        super(owner, "Digitar / Montar Cifra", ModalityType.APPLICATION_MODAL);
        this.controller = Objects.requireNonNull(controller, "controller");
        this.onApply = Objects.requireNonNull(onApply, "onApply");
        this.selectedRootPc = controller.getKeyPc();
        this.selectedStyle = initialStyle == null ? ReharmStyle.NEOSOUL : initialStyle;
        this.selectedBpm = Math.max(MIN_BPM, Math.min(MAX_BPM, initialBpm));
        this.selectedBeats = (initialBeats == 2 || initialBeats == 3) ? initialBeats : 4;

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(new Dimension(680, 640));
        setMinimumSize(new Dimension(620, 560));
        getContentPane().setBackground(StudioTheme.CONTENT);
        setLayout(new BorderLayout());

        previewDebounceTimer = new Timer(60, e -> updatePreview());
        previewDebounceTimer.setRepeats(false);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                previewDebounceTimer.stop();
                controller.stopSequence();
            }
        });

        // Escape closes cleanly
        getRootPane().registerKeyboardAction(
                e -> {
                    previewDebounceTimer.stop();
                    controller.stopSequence();
                    dispose();
                },
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW
        );

        JPanel body = new JPanel();
        body.setBackground(StudioTheme.CONTENT);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(16, 18, 12, 18));

        // --- Section 1: Monospace text input + live preview ---
        JPanel inputCard = StudioComponents.sectionCard("CIFRA (ATÉ 8 ACORDES · BR / US / JAZZ)", StudioTheme.PRIMARY);
        JPanel inputInner = new JPanel();
        inputInner.setBackground(StudioTheme.CARD);
        inputInner.setLayout(new BoxLayout(inputInner, BoxLayout.Y_AXIS));

        cifraField = new JTextField(initialCifra == null ? "" : initialCifra);
        if (cifraField.getDocument() instanceof AbstractDocument doc) {
            doc.setDocumentFilter(new LengthLimitFilter(ChordParser.MAX_INPUT_LENGTH));
        }
        cifraField.setFont(StudioTheme.FONT_MONO_BOLD.deriveFont(15.0f));
        cifraField.setBackground(StudioTheme.BG);
        cifraField.setForeground(StudioTheme.FG);
        cifraField.setCaretColor(StudioTheme.FG);
        cifraField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
        ));
        cifraField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        cifraField.setAlignmentX(Component.LEFT_ALIGNMENT);
        cifraField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                previewDebounceTimer.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                previewDebounceTimer.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                previewDebounceTimer.restart();
            }
        });
        inputInner.add(cifraField);
        inputInner.add(Box.createVerticalStrut(8));

        // Quick edit + count row
        JPanel editRow = new JPanel(new BorderLayout(8, 0));
        editRow.setBackground(StudioTheme.CARD);
        editRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel editBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        editBtns.setBackground(StudioTheme.CARD);
        JButton popBtn = StudioComponents.studioButton("Remover último", StudioIcons.chevL(StudioTheme.MUTED));
        popBtn.setFont(StudioTheme.FONT_UI_SM);
        popBtn.addActionListener(e -> removeLastToken());
        JButton clearBtn = StudioComponents.studioButton("Limpar", StudioIcons.trash(StudioTheme.MUTED));
        clearBtn.setFont(StudioTheme.FONT_UI_SM);
        clearBtn.addActionListener(e -> {
            cifraField.setText("");
            cifraField.requestFocusInWindow();
        });
        editBtns.add(popBtn);
        editBtns.add(clearBtn);
        editRow.add(editBtns, BorderLayout.WEST);

        previewCountLabel = new JLabel("0/8");
        previewCountLabel.setFont(StudioTheme.FONT_MONO_BOLD);
        previewCountLabel.setForeground(StudioTheme.MUTED);
        editRow.add(previewCountLabel, BorderLayout.EAST);
        inputInner.add(editRow);
        inputInner.add(Box.createVerticalStrut(8));

        // Live preview strip
        previewStrip = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        previewStrip.setBackground(StudioTheme.BG);
        previewStrip.setBorder(BorderFactory.createLineBorder(StudioTheme.BORDER, 1));
        previewStrip.setAlignmentX(Component.LEFT_ALIGNMENT);
        previewStrip.setMinimumSize(new Dimension(200, 46));
        inputInner.add(previewStrip);
        inputInner.add(Box.createVerticalStrut(8));

        // 5 quick presets
        JPanel presetRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        presetRow.setBackground(StudioTheme.CARD);
        presetRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel pLbl = new JLabel("Modelos:");
        pLbl.setFont(StudioTheme.FONT_UI_SM);
        pLbl.setForeground(StudioTheme.MUTED);
        presetRow.add(pLbl);
        for (String preset : QUICK_PRESETS) {
            JButton pb = StudioComponents.studioButton(preset, null);
            pb.setFont(StudioTheme.FONT_MONO);
            pb.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(3, 8, 3, 8)
            ));
            pb.addActionListener(e -> cifraField.setText(preset));
            presetRow.add(pb);
        }
        inputInner.add(presetRow);

        inputCard.add(inputInner, BorderLayout.CENTER);
        inputCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(inputCard);
        body.add(Box.createVerticalStrut(12));

        // --- Section 2: Visual chord picker ---
        JPanel pickerCard = StudioComponents.sectionCard("MONTAR ACORDE VISUALMENTE", StudioTheme.CHART3);
        JPanel pickerInner = new JPanel();
        pickerInner.setBackground(StudioTheme.CARD);
        pickerInner.setLayout(new BoxLayout(pickerInner, BoxLayout.Y_AXIS));

        JPanel rootGrid = new JPanel(new GridLayout(1, 12, 4, 0));
        rootGrid.setBackground(StudioTheme.CARD);
        rootGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (int pc = 0; pc < 12; pc++) {
            final int notePc = pc;
            String label = NoteName.format(pc, controller.getAccidentalMode());
            JButton rb = StudioComponents.studioButton(label, null);
            rb.setFont(StudioTheme.FONT_MONO_BOLD);
            rb.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(5, 2, 5, 2)
            ));
            rb.addActionListener(e -> {
                selectedRootPc = notePc;
                refreshPickerVisuals();
            });
            rootButtons[pc] = rb;
            rootGrid.add(rb);
        }
        pickerInner.add(rootGrid);
        pickerInner.add(Box.createVerticalStrut(8));

        JPanel qualGrid = new JPanel(new GridLayout(2, 5, 6, 6));
        qualGrid.setBackground(StudioTheme.CARD);
        qualGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (int i = 0; i < QUICK_QUALITIES.length; i++) {
            final ChordQuality q = QUICK_QUALITIES[i];
            JButton qb = StudioComponents.studioButton("", null);
            qb.setFont(StudioTheme.FONT_UI_SM);
            qb.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(6, 4, 6, 4)
            ));
            qb.addActionListener(e -> {
                selectedQuality = q;
                refreshPickerVisuals();
            });
            qualityButtons[i] = qb;
            qualGrid.add(qb);
        }
        pickerInner.add(qualGrid);
        pickerInner.add(Box.createVerticalStrut(8));

        JPanel pickerFooter = new JPanel(new BorderLayout(10, 0));
        pickerFooter.setBackground(StudioTheme.CARD);
        pickerFooter.setAlignmentX(Component.LEFT_ALIGNMENT);
        pickerTrickLabel = new JLabel();
        pickerTrickLabel.setFont(StudioTheme.FONT_MONO);
        pickerTrickLabel.setForeground(StudioTheme.MUTED);
        pickerFooter.add(pickerTrickLabel, BorderLayout.CENTER);

        JPanel pickerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        pickerActions.setBackground(StudioTheme.CARD);
        JButton hearPickedBtn = StudioComponents.studioButton("Ouvir", StudioIcons.play(StudioTheme.FG));
        hearPickedBtn.addActionListener(e -> controller.playChord(buildPickedChord()));
        addPickedBtn = StudioComponents.studioButton("+ Adicionar à cifra", StudioIcons.plus(StudioTheme.PRIMARY));
        addPickedBtn.addActionListener(e -> appendPickedChord());
        pickerActions.add(hearPickedBtn);
        pickerActions.add(addPickedBtn);
        pickerFooter.add(pickerActions, BorderLayout.EAST);

        pickerInner.add(pickerFooter);
        pickerCard.add(pickerInner, BorderLayout.CENTER);
        pickerCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(pickerCard);
        body.add(Box.createVerticalStrut(12));

        // --- Section 3: Style, BPM, Time Signature ---
        JPanel settingsCard = StudioComponents.sectionCard("ESTILO E ANDAMENTO", StudioTheme.WARNING);
        JPanel settingsInner = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 4));
        settingsInner.setBackground(StudioTheme.CARD);

        styleGroup = StudioComponents.segmentedGroup(
                List.of("Original", "Neo-Soul", "Worship", "Jazz / Subs"),
                selectedStyle.ordinal(),
                idx -> {
                    ReharmStyle[] values = ReharmStyle.values();
                    if (idx >= 0 && idx < values.length) {
                        selectedStyle = values[idx];
                    }
                }
        );
        settingsInner.add(styleGroup);

        JPanel bpmWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        bpmWrap.setBackground(StudioTheme.CARD);
        bpmSlider = new JSlider(MIN_BPM, MAX_BPM, selectedBpm);
        bpmSlider.setPreferredSize(new Dimension(110, 24));
        bpmSlider.setBackground(StudioTheme.CARD);
        bpmSlider.setFocusable(false);
        bpmLabel = new JLabel(selectedBpm + " BPM");
        bpmLabel.setFont(StudioTheme.FONT_MONO_BOLD);
        bpmLabel.setForeground(StudioTheme.FG);
        bpmLabel.setPreferredSize(new Dimension(58, 22));
        bpmLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        bpmSlider.addChangeListener(e -> {
            selectedBpm = bpmSlider.getValue();
            bpmLabel.setText(selectedBpm + " BPM");
        });
        bpmWrap.add(bpmSlider);
        bpmWrap.add(bpmLabel);
        settingsInner.add(bpmWrap);

        int beatsIdx = selectedBeats == 3 ? 1 : (selectedBeats == 2 ? 2 : 0);
        beatsGroup = StudioComponents.segmentedGroup(
                List.of("4/4", "3/4", "2/4"),
                beatsIdx,
                idx -> selectedBeats = (idx == 1 ? 3 : (idx == 2 ? 2 : 4))
        );
        settingsInner.add(beatsGroup);

        settingsCard.add(settingsInner, BorderLayout.CENTER);
        settingsCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(settingsCard);

        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(StudioTheme.CONTENT);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        add(scroll, BorderLayout.CENTER);

        // --- Footer ---
        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.setBackground(StudioTheme.SIDEBAR);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, StudioTheme.BORDER),
                BorderFactory.createEmptyBorder(10, 16, 10, 16)
        ));

        JButton cancelBtn = StudioComponents.studioButton("Cancelar", null);
        cancelBtn.addActionListener(e -> {
            controller.stopSequence();
            dispose();
        });
        footer.add(cancelBtn, BorderLayout.WEST);

        JPanel footerRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footerRight.setBackground(StudioTheme.SIDEBAR);
        JButton previewBtn = StudioComponents.studioButton("Ouvir prévia", StudioIcons.play(StudioTheme.FG));
        previewBtn.addActionListener(e -> playPreview());
        applyBtn = StudioComponents.primaryButton("Aplicar & Re-harmonizar", StudioIcons.check(StudioTheme.PRIMARY_FG));
        applyBtn.addActionListener(e -> applyAndClose());
        footerRight.add(previewBtn);
        footerRight.add(applyBtn);
        footer.add(footerRight, BorderLayout.EAST);

        add(footer, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(applyBtn);

        refreshPickerVisuals();
        updatePreview();
        setLocationRelativeTo(owner);
    }

    private VoicedChord buildPickedChord() {
        return VoicingEngine.applyVoicing(
                selectedRootPc, selectedQuality, VoicingStyle.ABERTO,
                controller.getAccidentalMode(), controller.getNotationStyle(), "", null
        );
    }

    private void refreshPickerVisuals() {
        for (int pc = 0; pc < 12; pc++) {
            boolean active = (pc == selectedRootPc);
            JButton rb = rootButtons[pc];
            rb.setBackground(active ? StudioTheme.PRIMARY : StudioTheme.BG);
            rb.setForeground(active ? StudioTheme.PRIMARY_FG : StudioTheme.FG);
            rb.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(active ? StudioTheme.PRIMARY : StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(5, 2, 5, 2)
            ));
        }
        for (int i = 0; i < QUICK_QUALITIES.length; i++) {
            ChordQuality q = QUICK_QUALITIES[i];
            boolean active = (q == selectedQuality);
            JButton qb = qualityButtons[i];
            qb.setText(q.formatSymbol(selectedRootPc, controller.getAccidentalMode(), controller.getNotationStyle()));
            qb.setBackground(active ? StudioTheme.ACCENT : StudioTheme.BG);
            qb.setForeground(active ? StudioTheme.FG : StudioTheme.MUTED);
            qb.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(active ? StudioTheme.PRIMARY : StudioTheme.BORDER, 1),
                    BorderFactory.createEmptyBorder(6, 4, 6, 4)
            ));
        }
        pickerTrickLabel.setText(selectedQuality.handTrick());
    }

    private void appendPickedChord() {
        List<ChordParser.ParsedChord> parsed = ChordParser.parseProgression(cifraField.getText());
        if (parsed.size() >= ChordParser.MAX_CHORDS) {
            return;
        }
        String sym = selectedQuality.formatSymbol(selectedRootPc, controller.getAccidentalMode(), controller.getNotationStyle());
        String current = cifraField.getText().trim();
        cifraField.setText(current.isEmpty() ? sym : current + " " + sym);
    }

    private void removeLastToken() {
        String current = cifraField.getText().trim();
        if (current.isEmpty()) {
            return;
        }
        int lastSpace = Math.max(current.lastIndexOf(' '), Math.max(current.lastIndexOf('|'), current.lastIndexOf(',')));
        if (lastSpace < 0) {
            cifraField.setText("");
        } else {
            cifraField.setText(current.substring(0, lastSpace).trim());
        }
    }

    private void updatePreview() {
        List<ChordParser.ParsedChord> parsed = ChordParser.parseProgression(cifraField.getText());
        previewStrip.removeAll();
        if (parsed.isEmpty()) {
            JLabel empty = new JLabel("Digite acordes separados por espaço (ex.: C7M(9) Am7 F7M G7)");
            empty.setFont(StudioTheme.FONT_UI_SM);
            empty.setForeground(StudioTheme.MUTED);
            previewStrip.add(empty);
        } else {
            for (ChordParser.ParsedChord pc : parsed) {
                String sym = pc.quality().formatSymbol(pc.rootPc(), controller.getAccidentalMode(), controller.getNotationStyle());
                JLabel pill = new JLabel(StudioComponents.formatChordHtml(sym, 16));
                pill.setOpaque(true);
                pill.setBackground(StudioTheme.CARD);
                pill.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(StudioTheme.BORDER_STRONG, 1),
                        BorderFactory.createEmptyBorder(4, 10, 4, 10)
                ));
                previewStrip.add(pill);
            }
        }
        previewCountLabel.setText(parsed.size() + "/" + ChordParser.MAX_CHORDS);
        previewCountLabel.setForeground(parsed.isEmpty() ? StudioTheme.ERROR : StudioTheme.SUCCESS);
        addPickedBtn.setEnabled(parsed.size() < ChordParser.MAX_CHORDS);
        applyBtn.setEnabled(!parsed.isEmpty());
        previewStrip.revalidate();
        previewStrip.repaint();
    }

    private void playPreview() {
        List<ChordParser.ParsedChord> parsed = ChordParser.parseProgression(cifraField.getText());
        if (parsed.isEmpty()) {
            return;
        }
        List<VoicedChord> chords = new ArrayList<>(parsed.size());
        for (ChordParser.ParsedChord pc : parsed) {
            chords.add(VoicingEngine.applyVoicing(
                    pc.rootPc(), pc.quality(), VoicingStyle.ABERTO,
                    controller.getAccidentalMode(), controller.getNotationStyle(), "", null
            ));
        }
        controller.playChordSequence(chords, selectedBpm);
    }

    @Override
    public void dispose() {
        previewDebounceTimer.stop();
        super.dispose();
    }

    private void applyAndClose() {
        List<ChordParser.ParsedChord> parsed = ChordParser.parseProgression(cifraField.getText());
        if (parsed.isEmpty()) {
            return;
        }
        previewDebounceTimer.stop();
        controller.stopSequence();
        Result result = new Result(cifraField.getText().trim(), selectedStyle, selectedBpm, selectedBeats);
        onApply.accept(result);
        dispose();
    }

    private static final class LengthLimitFilter extends DocumentFilter {
        private final int maxLength;

        private LengthLimitFilter(int maxLength) {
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
}
