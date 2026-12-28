package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.ArpeggioPattern;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.GridSlot;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.HarmonicSection;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.ReharmEngine;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoicingStyle;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioIcons;
import com.ericlopes.voicinglab.ui.StudioPopover;
import com.ericlopes.voicinglab.ui.StudioTheme;
import com.ericlopes.voicinglab.ui.views.ChordViews.ChordCard;
import com.ericlopes.voicinglab.ui.views.ChordViews.PlusButton;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Grade: nine chords sorted by what they do in the key. Click to hear, "+" to add to a sequence,
 * shuffle to try other colours of the same degrees, or hide the names and trust the ear.
 */
@SuppressWarnings("serial")
public final class GridPanel extends JPanel implements ModeView {

    private static final int MAX_CHORDS = AppState.MAX_PANEL_BUILDER_CHORDS;
    /** Stored preferred style and the name shown for it. */
    private static final List<String> STYLES = List.of("Nenhum", "Neo-Soul", "Jazz", "Worship", "Pop");

    private final AppController controller;
    private final PianoDockPanel dock;
    private final Consumer<ModeId> navigate;
    private final List<HarmonicSection> sections = CurriculumCatalog.harmonicSections();
    private final Random random = new Random();

    private final StudioComponents.Dropdown<String> styles;
    private final JButton blindButton;
    private final JButton ideasButton;
    private final JButton playButton;
    private final JButton rhythmButton;
    private final JPanel sequenceRow;
    private final ViewLayout.WrapRow sequenceActions;
    private final List<List<ChordCard>> cards = new ArrayList<>();

    private final List<ChordQuality[]> qualities = new ArrayList<>();
    private final List<ChordSlot> sequence = new ArrayList<>();
    private VoicingStyle voicing = VoicingStyle.ABERTO;
    private boolean blind;
    /** Chord on the piano; {@code null} before the first click. */
    private ChordSlot lit;
    private int gridSection = -1;
    private int gridIndex = -1;
    private int place = -1;

    public GridPanel(AppController controller, PianoDockPanel dock, Consumer<ModeId> navigate) {
        super(new BorderLayout());
        this.controller = Objects.requireNonNull(controller, "controller");
        this.dock = Objects.requireNonNull(dock, "dock");
        this.navigate = Objects.requireNonNull(navigate, "navigate");
        setBackground(StudioTheme.BG);
        for (HarmonicSection section : sections) {
            qualities.add(section.slots().stream().map(GridSlot::quality).toArray(ChordQuality[]::new));
        }

        ViewLayout.Column stage = new ViewLayout.Column(StudioTheme.BG);
        stage.setBorder(BorderFactory.createEmptyBorder(8, 20, 12, 20));

        // --- Tools ---
        ViewLayout.WrapRow tools = new ViewLayout.WrapRow(6, 8);
        tools.add(StudioComponents.keyButton(controller));
        StudioComponents.Dropdown<VoicingStyle> voicings = StudioComponents.dropdown(
                List.of(VoicingStyle.values()), 0, VoicingStyle::label, v -> {
                    voicing = v;
                    showGridChord();
                    render();
                });
        voicings.setToolTipText("Abertura dos acordes");
        tools.add(voicings);
        styles = StudioComponents.dropdown(STYLES, 0, s -> "Nenhum".equals(s) ? "Todos os estilos" : s, s -> {
            controller.setPreferredStyle(s);
            shuffle();
        });
        styles.setToolTipText("Estilo das cores sorteadas");
        tools.add(styles);
        JButton shuffle = StudioComponents.iconButton(StudioIcons.shuffle(StudioTheme.FG), "Sortear outras cores");
        shuffle.addActionListener(e -> shuffle());
        tools.add(shuffle);
        blindButton = StudioComponents.iconButton(StudioIcons.eyeOff(StudioTheme.FG), "Esconder os nomes e tocar de ouvido");
        blindButton.addActionListener(e -> {
            blind = !blind;
            render();
        });
        tools.add(blindButton);

        ideasButton = StudioComponents.studioButton("Sugestões", null);
        playButton = StudioComponents.studioButton("Ouvir tudo", null);
        playButton.addActionListener(e -> playSequence());
        rhythmButton = StudioComponents.primaryButton("Treinar no ritmo", null);
        rhythmButton.addActionListener(e -> sendToRhythm());
        ideasButton.addActionListener(e -> StudioPopover.toggle(ideasButton, ideasPanel(), StudioPopover.Align.RIGHT, null));
        tools.push(ideasButton);
        tools.add(playButton);
        tools.add(rhythmButton);
        stage.add(tools, 0);

        // --- Sequence ---
        sequenceRow = new ViewLayout.EqualRow(6, 44);
        stage.add(sequenceRow, 12);
        sequenceActions = new ViewLayout.WrapRow(4, 0);
        stage.add(sequenceActions, 2);

        // --- Three functions, three chords each ---
        JPanel columns = new JPanel(new GridLayout(1, sections.size(), 18, 0));
        columns.setBackground(StudioTheme.BG);
        for (int s = 0; s < sections.size(); s++) {
            HarmonicSection section = sections.get(s);
            ViewLayout.Column column = new ViewLayout.Column(StudioTheme.BG);
            JComponent name = ChordViews.heading(section.name());
            name.setToolTipText(section.subtitle());
            column.add(name, 0);
            List<ChordCard> sectionCards = new ArrayList<>();
            for (int i = 0; i < section.slots().size(); i++) {
                final int sec = s;
                final int index = i;
                ChordCard card = new ChordCard(() -> pickCard(sec, index));
                sectionCards.add(card);
                JPanel row = new JPanel(new BorderLayout(6, 0));
                row.setBackground(StudioTheme.BG);
                row.setPreferredSize(new Dimension(200, 68));
                row.add(card, BorderLayout.CENTER);
                PlusButton plus = new PlusButton("Juntar " + section.slots().get(i).roman() + " à sequência",
                        () -> append(chordAt(sec, index)));
                plus.setPreferredSize(new Dimension(36, 68));
                row.add(plus, BorderLayout.EAST);
                column.add(row, 6);
            }
            cards.add(sectionCards);
            columns.add(column);
        }
        stage.add(columns, 6);
        add(stage, BorderLayout.CENTER);
        loadSequence();
        render();
    }

    // --- ModeView ---

    @Override
    public JComponent getHeaderSubComponent() {
        return null;
    }

    @Override
    public boolean hasOwnKeyButton() {
        return true;
    }

    @Override
    public void refresh() {
        render();
    }

    @Override
    public void onModeShown() {
        loadSequence();
        render();
    }

    @Override
    public void onModeHidden() {
        controller.stopSequence();
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (keyCode != KeyEvent.VK_SPACE || repeat || sequence.isEmpty()) {
            return false;
        }
        playSequence();
        return true;
    }

    // --- Grid ---

    private ChordSlot chordAt(int section, int index) {
        return new ChordSlot(sections.get(section).slots().get(index).degreeOffset(), qualities.get(section)[index], voicing);
    }

    private void pickCard(int section, int index) {
        gridSection = section;
        gridIndex = index;
        place = -1;
        showGridChord();
        controller.playChord(lit.voice(controller));
        render();
    }

    private void showGridChord() {
        if (gridSection >= 0) {
            lit = chordAt(gridSection, gridIndex);
        }
    }

    private void shuffle() {
        String style = controller.getPreferredStyle();
        List<ChordQuality> preferred = "Nenhum".equalsIgnoreCase(style)
                ? List.of() : CurriculumCatalog.filteredLushQualities(style);
        for (int s = 0; s < sections.size(); s++) {
            List<GridSlot> slots = sections.get(s).slots();
            for (int i = 0; i < slots.size(); i++) {
                List<ChordQuality> all = slots.get(i).variations();
                List<ChordQuality> fitting = all.stream().filter(preferred::contains).toList();
                List<ChordQuality> pool = fitting.isEmpty() ? all : fitting;
                if (!pool.isEmpty()) {
                    qualities.get(s)[i] = pool.get(random.nextInt(pool.size()));
                }
            }
        }
        showGridChord();
        render();
    }

    // --- Sequence ---

    private void loadSequence() {
        sequence.clear();
        for (SavedChordEntry e : controller.getPanelBuilder()) {
            sequence.add(ChordSlot.of(e));
        }
        place = Math.min(place, sequence.size() - 1);
    }

    private void append(ChordSlot slot) {
        insert(sequence.size(), slot);
    }

    private void insert(int index, ChordSlot slot) {
        if (sequence.size() >= MAX_CHORDS) {
            controller.showToast("Cabem até " + MAX_CHORDS + " acordes.");
            return;
        }
        sequence.add(index, slot);
        saveSequence();
    }

    private void saveSequence() {
        controller.setPanelBuilder(sequence.stream().map(ChordSlot::toEntry).toList());
        render();
    }

    private void pickPlace(int index) {
        place = index;
        gridSection = -1;
        lit = sequence.get(index);
        controller.playChord(lit.voice(controller));
        render();
    }

    private void removePlace() {
        sequence.remove(place);
        place = -1;
        saveSequence();
    }

    private void playSequence() {
        controller.playChordSequence(sequence.stream().map(s -> s.voice(controller)).toList(), controller.getReharmBpm());
    }

    private void sendToRhythm() {
        controller.stopSequence();
        controller.setCustomMetroChords(sequence.stream().map(ChordSlot::toEntry).toList());
        navigate.accept(ModeId.METRONOME);
    }

    private void useSuggested() {
        sequence.clear();
        sequence.add(new ChordSlot(2, ChordQuality.M9, voicing));
        sequence.add(new ChordSlot(7, ChordQuality.DOM13, voicing));
        sequence.add(new ChordSlot(0, ChordQuality.MAJ9, voicing));
        sequence.add(new ChordSlot(9, ChordQuality.M9, voicing));
        place = -1;
        saveSequence();
    }

    // --- Drawing ---

    private void render() {
        styles.setSelectedIndex(Math.max(0, STYLES.indexOf(controller.getPreferredStyle())));
        StudioComponents.setToggleOn(blindButton, blind);
        playButton.setEnabled(!sequence.isEmpty());
        rhythmButton.setEnabled(!sequence.isEmpty());

        for (int s = 0; s < sections.size(); s++) {
            for (int i = 0; i < cards.get(s).size(); i++) {
                ChordSlot slot = chordAt(s, i);
                cards.get(s).get(i).show(slot.voice(controller), sections.get(s).slots().get(i).roman(), positionsOf(slot),
                        s == gridSection && i == gridIndex, blind);
            }
        }
        ViewLayout.rebuild(sequenceRow, this::fillSequence);
        ViewLayout.rebuild(sequenceActions, this::fillSequenceActions);

        if (blind || lit == null) {
            dock.clearMarks();
        } else {
            VoicedChord chord = lit.voice(controller);
            dock.setActiveChord(chord, chord.symbol() + ", " + chord.formula());
        }
        revalidate();
        repaint();
    }

    /** Places this chord has in the sequence, such as "1, 4". */
    private String positionsOf(ChordSlot slot) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < sequence.size(); i++) {
            if (sequence.get(i).offset() == slot.offset() && sequence.get(i).quality() == slot.quality()) {
                out.append(out.isEmpty() ? "" : ", ").append(i + 1);
            }
        }
        return out.toString();
    }

    private void fillSequence() {
        for (int i = 0; i < MAX_CHORDS; i++) {
            if (i < sequence.size()) {
                final int index = i;
                JButton b = ChordViews.chordOption(blind ? "?" : sequence.get(i).symbol(controller), () -> pickPlace(index));
                b.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
                b.getAccessibleContext().setAccessibleName((i + 1) + ", " + b.getText());
                ChordViews.setSelected(b, i == place);
                sequenceRow.add(b);
            } else {
                sequenceRow.add(new ChordViews.EmptyPlace());
            }
        }
    }

    private void fillSequenceActions() {
        if (sequence.isEmpty()) {
            sequenceActions.add(ChordViews.caption("Use o + dos acordes para montar a sua sequência, ou"));
            sequenceActions.add(ChordViews.link("comece com ii V I vi", this::useSuggested));
            return;
        }
        if (place >= 0) {
            sequenceActions.add(ChordViews.link("Remover acorde " + (place + 1), this::removePlace));
        }
        sequenceActions.add(ChordViews.link("Limpar a sequência", () -> {
            sequence.clear();
            place = -1;
            saveSequence();
        }));
    }

    /** An arpeggio for the first chord and passing chords for the gaps. */
    private JPanel ideasPanel() {
        ViewLayout.Column body = ChordViews.popoverBody();
        if (sequence.isEmpty()) {
            body.add(ChordViews.heading("Uma sequência para começar"), 0);
            body.add(StudioComponents.exampleRow("ii V I vi", "neo-soul", () -> {
                StudioPopover.closeTop(getRootPane());
                useSuggested();
            }), 8);
            return body;
        }
        ArpeggioPattern pattern = CurriculumCatalog.suggestArpPatternForBuilder(sequence.get(0).quality());
        body.add(ChordViews.heading("Dedilhado que combina"), 0);
        JButton open = StudioComponents.studioButton(pattern.name() + ", " + pattern.bpm() + " BPM", null);
        open.setToolTipText(pattern.desc());
        open.addActionListener(e -> {
            controller.setCustomMetroChords(sequence.stream().map(ChordSlot::toEntry).toList());
            navigate.accept(ModeId.ARPEGGIO);
        });
        body.add(open, 8);

        body.add(ChordViews.heading("Acordes de passagem"), 16);
        if (sequence.size() < 2) {
            body.add(ChordViews.caption("Junte dois acordes para ver as passagens."), 6);
            return body;
        }
        int shown = 0;
        for (int i = 0; i + 1 < sequence.size() && shown < 6; i++) {
            ChordSlot from = sequence.get(i);
            ChordSlot to = sequence.get(i + 1);
            for (ReharmEngine.PassingChord idea : ReharmEngine.passingChordsBetween(
                    from.rootPc(controller), from.quality(), to.rootPc(controller), to.quality()).subList(0, 2)) {
                if (shown++ < 6) {
                    body.add(ideaRow(i + 1, new ChordSlot(idea.rootPc() - controller.getKeyPc(), idea.quality(), voicing), to, idea), 6);
                }
            }
        }
        return body;
    }

    private JPanel ideaRow(int index, ChordSlot slot, ChordSlot target, ReharmEngine.PassingChord idea) {
        String symbol = slot.symbol(controller);
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setBackground(StudioTheme.CARD);
        StudioComponents.ExampleRow listen = StudioComponents.exampleRow(symbol, "antes de " + target.symbol(controller),
                () -> controller.playChord(slot.voice(controller)));
        listen.setToolTipText(idea.reason());
        row.add(listen, BorderLayout.CENTER);
        PlusButton add = new PlusButton("Inserir " + symbol, () -> {
            StudioPopover.closeTop(getRootPane());
            insert(index, slot);
        });
        add.setEnabled(sequence.size() < MAX_CHORDS);
        add.setPreferredSize(new Dimension(40, 40));
        row.add(add, BorderLayout.EAST);
        return row;
    }
}
