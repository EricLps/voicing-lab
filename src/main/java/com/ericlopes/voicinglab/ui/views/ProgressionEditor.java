package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.ChordParser;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoicingStyle;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioComponents.RoundedButton;
import com.ericlopes.voicinglab.ui.StudioIcons;
import com.ericlopes.voicinglab.ui.StudioPopover;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * Builds a progression of up to eight chords: pick a place, then a root and a quality, or type the
 * chord symbols. It takes the place of the screen that opened it, the piano stays in sight, and
 * every change is heard and reported at once.
 */
@SuppressWarnings("serial")
final class ProgressionEditor extends JPanel {

    static final int MAX_CHORDS = ChordParser.MAX_CHORDS;

    private static final int[] FIFTHS = NoteName.COF_ORDER;
    private static final ChordQuality MAJ = ChordQuality.MAJ;
    private static final ChordQuality MIN = ChordQuality.MIN;
    /** Common progressions, as distances from the tonic. */
    private static final List<List<ChordSlot>> MODELS = List.of(
            model(0, MAJ, 7, MAJ, 9, MIN, 5, MAJ),
            model(2, MIN, 7, MAJ, 0, MAJ, 9, MAJ),
            model(5, MAJ, 7, MAJ, 4, MIN, 9, MIN),
            model(7, MAJ, 2, MAJ, 4, MIN, 0, MAJ),
            model(9, MIN, 5, MAJ, 0, MAJ, 7, MAJ)
    );

    private final AppController controller;
    private final PianoDockPanel dock;
    private final BiConsumer<List<ChordSlot>, Integer> onChange;

    private final List<SlotButton> slotButtons = new ArrayList<>();
    private final Map<VoicingStyle, JButton> voicingChips = new EnumMap<>(VoicingStyle.class);
    private final Map<ChordQuality, JButton> qualityOptions = new EnumMap<>(ChordQuality.class);
    private final JButton[] rootOptions = new JButton[12];
    private final JButton moveBack;
    private final JButton moveForward;
    private final JButton remove;
    private final JButton order;
    private final JTextField cifra;
    private final JLabel message;

    private final List<ChordSlot> slots = new ArrayList<>();
    private int selected;
    private boolean byFifths;

    /**
     * @param onChange receives the new list and the selected place after every edit. Chords that were
     *                 not touched are the same instances as before
     */
    ProgressionEditor(
            AppController controller,
            PianoDockPanel dock,
            BiConsumer<List<ChordSlot>, Integer> onChange,
            Runnable onDone
    ) {
        super(new BorderLayout());
        this.controller = Objects.requireNonNull(controller, "controller");
        this.dock = Objects.requireNonNull(dock, "dock");
        this.onChange = Objects.requireNonNull(onChange, "onChange");
        setBackground(StudioTheme.BG);

        ViewLayout.Column column = new ViewLayout.Column(StudioTheme.BG);
        column.setBorder(BorderFactory.createEmptyBorder(4, 20, 6, 20));
        add(column, BorderLayout.CENTER);

        // --- Eight places ---
        JPanel places = new ViewLayout.EqualRow(6, 52);
        for (int i = 0; i < MAX_CHORDS; i++) {
            final int index = i;
            SlotButton b = new SlotButton(() -> pickSlot(index));
            slotButtons.add(b);
            places.add(b);
        }
        JPanel top = new JPanel(new BorderLayout(14, 0));
        top.setBackground(StudioTheme.BG);
        top.add(places, BorderLayout.CENTER);
        JButton done = StudioComponents.primaryButton("Pronto", null);
        done.addActionListener(e -> onDone.run());
        top.add(ChordViews.fixedWidth(done, 100), BorderLayout.EAST);
        column.add(top, 0);

        // --- Voicing and order ---
        ViewLayout.WrapRow tools = new ViewLayout.WrapRow(4, 6);
        for (VoicingStyle style : VoicingStyle.values()) {
            JButton chip = ChordViews.chip(style.label(), () -> edit(new ChordSlot(current().offset(), current().quality(), style)));
            voicingChips.put(style, chip);
            tools.add(chip);
        }
        moveBack = StudioComponents.iconButton(StudioIcons.chevL(StudioTheme.FG), "Mover para trás");
        moveBack.addActionListener(e -> move(-1));
        moveForward = StudioComponents.iconButton(StudioIcons.chevR(StudioTheme.FG), "Mover para frente");
        moveForward.addActionListener(e -> move(1));
        remove = StudioComponents.studioButton("Remover", null);
        remove.addActionListener(e -> removeSelected());
        order = StudioComponents.studioButton("Ordenar por quintas", null);
        order.addActionListener(e -> {
            byFifths = !byFifths;
            render();
        });
        tools.push(moveBack);
        tools.add(moveForward);
        tools.add(remove);
        tools.add(order);
        column.add(tools, 7);

        // --- Twelve roots ---
        JPanel roots = new ViewLayout.EqualRow(5, 40);
        for (int i = 0; i < 12; i++) {
            final int place = i;
            JButton b = ChordViews.chordOption("C", () ->
                    edit(new ChordSlot(rootAt(place) - controller.getKeyPc(), current().quality(), current().voicing())));
            b.setFont(StudioTheme.FONT_UI_BOLD.deriveFont(18f));
            b.setBorder(BorderFactory.createEmptyBorder(6, 2, 6, 2));
            rootOptions[i] = b;
            roots.add(b);
        }
        column.add(roots, 7);

        // --- Eighteen qualities in three tiers ---
        JPanel tiers = new JPanel(new GridLayout(1, 3, 16, 0));
        tiers.setBackground(StudioTheme.BG);
        for (CurriculumCatalog.TrailTier tier : CurriculumCatalog.trailTiers()) {
            JPanel box = new JPanel(new BorderLayout(0, 4));
            box.setBackground(StudioTheme.BG);
            box.add(StudioComponents.plainLabel(tier.name(), StudioTheme.FONT_UI_BOLD, StudioTheme.FG), BorderLayout.NORTH);
            JPanel grid = new JPanel(new GridLayout(0, 2, 4, 4));
            grid.setBackground(StudioTheme.BG);
            for (ChordQuality q : tier.qualities()) {
                // With no text the tooltip would become the accessible name for good.
                JButton b = ChordViews.chordOption(q.key(), () -> edit(new ChordSlot(current().offset(), q, current().voicing())));
                b.setHorizontalAlignment(JButton.LEFT);
                b.setToolTipText(q.vibe());
                qualityOptions.put(q, b);
                grid.add(b);
            }
            box.add(grid, BorderLayout.CENTER);
            tiers.add(box);
        }
        column.add(tiers, 6);

        // --- Typed chord symbols ---
        ViewLayout.WrapRow typed = new ViewLayout.WrapRow(8, 6);
        cifra = new JTextField();
        cifra.putClientProperty("JTextField.placeholderText", "Ou digite: C7M(9) Am7 F7M G7");
        cifra.getAccessibleContext().setAccessibleName("Digitar a cifra");
        cifra.setToolTipText("Até 8 acordes separados por espaço. Vale cifra brasileira, americana ou de jazz.");
        if (cifra.getDocument() instanceof AbstractDocument doc) {
            doc.setDocumentFilter(new LengthLimitFilter(ChordParser.MAX_INPUT_LENGTH));
        }
        cifra.setFont(StudioTheme.FONT_UI);
        cifra.addActionListener(e -> applyCifra());
        JButton apply = StudioComponents.studioButton("Usar cifra", null);
        apply.addActionListener(e -> applyCifra());
        JButton models = StudioComponents.studioButton("Modelos", null);
        models.addActionListener(e -> StudioPopover.toggle(models, modelList(models), StudioPopover.Align.LEFT, null));
        message = StudioComponents.plainLabel("", StudioTheme.FONT_UI_SM, StudioTheme.FG);
        typed.add(ChordViews.fixedWidth(cifra, 420));
        typed.add(apply);
        typed.add(models);
        typed.add(message);
        column.add(typed, 8);
    }

    private static List<ChordSlot> model(Object... pairs) {
        List<ChordSlot> out = new ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) {
            out.add(new ChordSlot((Integer) pairs[i], (ChordQuality) pairs[i + 1]));
        }
        return List.copyOf(out);
    }

    /** Starts editing. Nothing is reported until something changes. */
    void open(List<ChordSlot> initial, int index) {
        slots.clear();
        slots.addAll(initial.subList(0, Math.min(MAX_CHORDS, initial.size())));
        if (slots.isEmpty()) {
            slots.add(new ChordSlot(0, ChordQuality.MAJ9));
        }
        selected = Math.max(0, Math.min(slots.size() - 1, index));
        message.setText("");
        render();
    }

    /** Shows the same chords after a change of key, accidentals or notation. */
    void refresh() {
        render();
    }

    private ChordSlot current() {
        return slots.get(selected);
    }

    private int rootAt(int place) {
        return byFifths ? FIFTHS[place] : place;
    }

    // --- Edits ---

    private void pickSlot(int index) {
        if (index < slots.size()) {
            selected = index;
            changed();
        } else if (index == slots.size()) {
            slots.add(following(slots.get(slots.size() - 1)));
            selected = index;
            changed();
        }
    }

    /** A chord that goes well after {@code last}: down a fifth, with a quality that keeps things moving. */
    private static ChordSlot following(ChordSlot last) {
        ChordQuality next = switch (last.quality()) {
            case DOM7, DOM13, SUS9, ALT_7SHARP9B13, DOM7_SHARP11 -> ChordQuality.MAJ9;
            case MIN, M7, M9, M11, MIN_MAJ9 -> ChordQuality.DOM13;
            default -> ChordQuality.MAJ7_SHARP11;
        };
        return new ChordSlot(last.offset() + 5, next, last.voicing());
    }

    private void edit(ChordSlot slot) {
        slots.set(selected, slot);
        changed();
    }

    private void move(int by) {
        int target = selected + by;
        if (target < 0 || target >= slots.size()) {
            return;
        }
        ChordSlot moved = slots.remove(selected);
        slots.add(target, moved);
        selected = target;
        changed();
    }

    private void removeSelected() {
        if (slots.size() <= 1) {
            return;
        }
        slots.remove(selected);
        selected = Math.min(selected, slots.size() - 1);
        changed();
    }

    private void applyCifra() {
        List<String> unknown = new ArrayList<>();
        List<ChordSlot> parsed = new ArrayList<>();
        for (String token : cifra.getText().split("[\\s,;|\u2192\u2013\u2014]+")) {
            if (token.isBlank()) {
                continue;
            }
            ChordParser.parseSingleChord(token).ifPresentOrElse(
                    c -> parsed.add(new ChordSlot(c.rootPc() - controller.getKeyPc(), c.quality())),
                    () -> unknown.add(token.length() > 16 ? token.substring(0, 16) : token));
        }
        if (parsed.isEmpty()) {
            message.setText(unknown.isEmpty() ? "Digite pelo menos um acorde." : "Não entendi " + unknown.get(0) + ".");
            revalidate();
            return;
        }
        boolean cut = parsed.size() > MAX_CHORDS;
        useAll(cut ? parsed.subList(0, MAX_CHORDS) : parsed);
        message.setText(!unknown.isEmpty() ? "Não entendi " + String.join(", ", unknown.subList(0, Math.min(3, unknown.size()))) + "."
                : cut ? "Cabem 8 acordes. Fiquei com os primeiros." : "");
        cifra.setText("");
    }

    private void useAll(List<ChordSlot> chords) {
        slots.clear();
        slots.addAll(chords);
        selected = 0;
        message.setText("");
        changed();
    }

    private JPanel modelList(JButton anchor) {
        ViewLayout.Column list = ChordViews.popoverBody();
        for (List<ChordSlot> model : MODELS) {
            StringBuilder text = new StringBuilder();
            for (ChordSlot slot : model) {
                text.append(text.isEmpty() ? "" : "  ").append(slot.symbol(controller));
            }
            JButton b = ChordViews.chip(text.toString(), () -> {
                StudioPopover.closeTop(anchor.getRootPane());
                useAll(model);
            });
            b.setHorizontalAlignment(JButton.LEFT);
            list.add(b, 2);
        }
        return list;
    }

    private void changed() {
        render();
        controller.playChord(current().voice(controller));
        onChange.accept(List.copyOf(slots), selected);
    }

    // --- Drawing ---

    private void render() {
        for (int i = 0; i < MAX_CHORDS; i++) {
            slotButtons.get(i).show(i < slots.size() ? slots.get(i).symbol(controller) : null, i == slots.size(), i == selected, i);
        }
        ChordSlot slot = current();
        voicingChips.forEach((style, chip) -> ChordViews.setSelected(chip, style == slot.voicing()));
        moveBack.setEnabled(selected > 0);
        moveForward.setEnabled(selected < slots.size() - 1);
        remove.setEnabled(slots.size() > 1);
        order.setText(byFifths ? "Ordem cromática" : "Ordenar por quintas");
        int keyPc = controller.getKeyPc();
        for (int i = 0; i < 12; i++) {
            int pc = rootAt(i);
            rootOptions[i].setText(NoteName.rootInKey(keyPc, pc, controller.getAccidentalMode()));
            ChordViews.setSelected(rootOptions[i], pc == slot.rootPc(controller));
        }
        qualityOptions.forEach((q, b) -> {
            b.setText(new ChordSlot(slot.offset(), q).symbol(controller));
            ChordViews.setSelected(b, q == slot.quality());
        });
        VoicedChord chord = slot.voice(controller);
        dock.setActiveChord(chord, chord.symbol() + ", " + chord.formula());
        revalidate();
        repaint();
    }

    /** One place of the progression: a chord, the next free place, or a place still out of reach. */
    private static final class SlotButton extends RoundedButton {
        private String symbol;
        private boolean next;
        private boolean active;

        private SlotButton(Runnable onClick) {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addActionListener(e -> onClick.run());
        }

        private void show(String symbol, boolean next, boolean active, int index) {
            this.symbol = symbol;
            this.next = next;
            this.active = active && symbol != null;
            setEnabled(symbol != null || next);
            getAccessibleContext().setAccessibleName(symbol != null ? "Acorde " + (index + 1) + ", " + symbol
                    : next ? "Adicionar acorde" : "Lugar livre");
            getAccessibleContext().setAccessibleDescription(this.active ? "selecionado" : null);
            setToolTipText(next ? "Adicionar acorde" : null);
            setFilled(symbol != null);
            setBackground(this.active ? StudioTheme.PRIMARY : StudioTheme.CARD);
            setOutlineColor(symbol == null ? null : this.active ? StudioTheme.PRIMARY : StudioTheme.BORDER);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int w = getWidth();
                int h = getHeight();
                if (symbol == null) {
                    ChordViews.paintDashedFrame(g2, w, h, StudioTheme.CONTROL_ARC, next ? StudioTheme.MUTED : StudioTheme.BORDER);
                    if (next) {
                        g2.setColor(StudioTheme.FG);
                        g2.setStroke(StudioTheme.STROKE_1_6_ROUND);
                        g2.drawLine(w / 2 - 5, h / 2, w / 2 + 5, h / 2);
                        g2.drawLine(w / 2, h / 2 - 5, w / 2, h / 2 + 5);
                    }
                    return;
                }
                g2.setColor(active ? StudioTheme.PRIMARY_FG : StudioTheme.FG);
                String suffix = ChordViews.suffixOf(symbol);
                center(g2, ChordViews.rootOf(symbol), 21f, suffix.isEmpty() ? h / 2 + 8 : h / 2 + 1, w);
                if (!suffix.isEmpty()) {
                    center(g2, suffix, 13f, h / 2 + 18, w);
                }
            } finally {
                g2.dispose();
            }
        }

        private static void center(Graphics2D g2, String text, float size, int baseline, int w) {
            java.awt.Font font = StudioTheme.FONT_UI_BOLD.deriveFont(size);
            FontMetrics fm = g2.getFontMetrics(font);
            int tw = Math.min(w - 8, fm.stringWidth(text));
            ChordViews.drawFitted(g2, text, font, (w - tw) / 2, baseline, w - 8);
        }
    }

    private static final class LengthLimitFilter extends DocumentFilter {
        private final int maxLength;

        private LengthLimitFilter(int maxLength) {
            this.maxLength = maxLength;
        }

        @Override
        public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr)
                throws BadLocationException {
            replace(fb, offset, 0, string, attr);
        }

        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                throws BadLocationException {
            int room = Math.max(0, maxLength - (fb.getDocument().getLength() - length));
            String safe = text == null || text.length() <= room ? text : text.substring(0, room);
            super.replace(fb, offset, length, safe, attrs);
        }
    }
}
