package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ArpeggioCatalog;
import com.ericlopes.voicinglab.theory.ArpeggioCatalog.Category;
import com.ericlopes.voicinglab.theory.ArpeggioCatalog.Pattern;
import com.ericlopes.voicinglab.theory.ArpeggioCatalog.PlayedNote;
import com.ericlopes.voicinglab.theory.ArpeggioCatalog.Step;
import com.ericlopes.voicinglab.theory.ArpeggioCatalog.Variation;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.VoicingStyle;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioComponents.RoundedButton;
import com.ericlopes.voicinglab.ui.StudioIcons;
import com.ericlopes.voicinglab.ui.StudioPopover;
import com.ericlopes.voicinglab.ui.StudioTheme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Arpejos: 26 patterns over one chord or over a progression of up to eight. The bar is drawn falling
 * onto the piano, can be heard in a loop and can be practised note by note.
 */
@SuppressWarnings("serial")
public final class ArpeggioPanel extends JPanel implements ModeView {

    private static final int MIN_BPM = 50;
    private static final int MAX_BPM = 150;
    private static final int ROW_HEIGHT = 72;
    private static final int MAX_CARDS = 6;

    private enum Playback {
        IDLE, ONE_BAR, LOOP
    }

    /** A next chord that usually works: semitones above the current root, type and reason. */
    private record Idea(int offset, ChordQuality quality, String why) {
    }

    private final AppController controller;
    private final PianoDockPanel pianoDock;

    private final StudyKit.Column mainView = new StudyKit.Column();
    private final JPanel pickerView = new JPanel(new BorderLayout());
    private final ChordPicker picker;

    private final StudyKit.Chips sourceChips;
    private final RoundedButton chordButton = new RoundedButton();
    private final ChordSlots slots;
    private final RoundedButton buildButton;
    private final JLabel bpmLabel = StudyKit.label("", StudioTheme.FONT_UI_BOLD, StudioTheme.FG);
    private final JSlider bpmSlider = new JSlider(MIN_BPM, MAX_BPM);
    private final JButton playButton;
    private final StudyKit.Chips categoryChips;
    private final StudioComponents.Dropdown<String> categoryDropdown;
    private final StudioComponents.Dropdown<Variation> variationDropdown;
    private final RoundedButton practiceButton;
    private final JLabel pageLabel = StudyKit.label("", StudioTheme.FONT_UI_SM, StudioTheme.FG);
    private final PatternCard[] cards = new PatternCard[MAX_CARDS];
    private final CardRow cardRow = new CardRow();
    private final ArpeggioDrawing drawing;
    private final Timer timer;

    private boolean progressionMode;
    private boolean pickerOpen;
    private int singleOffset;
    private ChordQuality singleQuality = ChordQuality.MAJ9;
    private VoicingStyle singleOpening = VoicingStyle.ABERTO;
    private int slotIndex;

    /** {@code null} shows every category. */
    private Category category;
    private int page;
    private Pattern pattern = ArpeggioCatalog.patterns().getFirst();
    private Variation variation = Variation.ORIGINAL;
    private int bpm = pattern.bpm();

    private Playback playback = Playback.IDLE;
    private boolean practice;
    private int step;
    private int rounds;
    private long nextStepAt;
    /** Keys of the current step already found while practising. */
    private final Set<Integer> found = new HashSet<>();
    private String mistake;
    private VoicedChord chord;
    private List<List<PlayedNote>> bar = List.of();
    private boolean updating;

    public ArpeggioPanel(AppController controller, PianoDockPanel pianoDock) {
        super(new BorderLayout());
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");
        setBackground(StudioTheme.BG);

        // --- Where: one chord or a progression ---
        sourceChips = new StudyKit.Chips(List.of("Um acorde", "Progressão"), 0, true, i -> openSource(i == 1));
        for (RoundedButton b : sourceChips.buttons()) {
            b.setHorizontalAlignment(SwingConstants.LEFT);
        }
        chordButton.setBackground(StudioTheme.CARD);
        chordButton.setOutlineColor(StudioTheme.BORDER_STRONG);
        chordButton.setArc(StudioTheme.CARD_ARC);
        chordButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        chordButton.setBorder(BorderFactory.createEmptyBorder(0, 18, 0, 18));
        chordButton.setToolTipText("Trocar o acorde");
        chordButton.addActionListener(e -> openPicker());
        slots = new ChordSlots(this::openSlot, this::addChord);
        buildButton = StudyKit.outlineButton("Montar", null);
        buildButton.setBorder(BorderFactory.createEmptyBorder());
        buildButton.setToolTipText("Montar a progressão");
        buildButton.addActionListener(e -> openPicker());

        // --- Tempo and play ---
        bpmSlider.setValue(bpm);
        bpmSlider.getAccessibleContext().setAccessibleName("Andamento");
        bpmSlider.addChangeListener(e -> {
            bpm = bpmSlider.getValue();
            bpmLabel.setText(bpm + " BPM");
        });
        playButton = StudioComponents.primaryButton("Começar", null);
        playButton.setBorder(BorderFactory.createEmptyBorder());
        playButton.setToolTipText("Ouvir em repetição (Espaço)");
        playButton.addActionListener(e -> toggleLoop());

        // --- Patterns ---
        List<String> categories = new ArrayList<>(List.of("Todos"));
        for (Category c : Category.values()) {
            categories.add(c.label());
        }
        categoryChips = new StudyKit.Chips(categories, 0, true, this::openCategory);
        for (RoundedButton b : categoryChips.buttons()) {
            b.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        }
        List<String> longCategories = new ArrayList<>(categories);
        longCategories.set(0, "Todos os estilos");
        categoryDropdown = StudioComponents.dropdown(longCategories, 0, c -> c, c -> openCategory(longCategories.indexOf(c)));
        categoryDropdown.setToolTipText("Estilo dos padrões");
        variationDropdown = StudioComponents.dropdown(Arrays.asList(Variation.values()), 0, Variation::label, v -> {
            variation = v;
            startPattern();
        });
        variationDropdown.setToolTipText("Variar o padrão");
        RoundedButton ideasButton = StudyKit.iconButton(
                StudioIcons.idea(StudioTheme.FG), "Ideias de próximo acorde", StudioTheme.CONTROL_HEIGHT);
        ideasButton.addActionListener(e ->
                StudioPopover.toggle(ideasButton, ideasPanel(), StudioPopover.Align.RIGHT, null));
        practiceButton = StudyKit.iconButton(
                StudioIcons.target(StudioTheme.FG), "Treinar no teclado, nota por nota", StudioTheme.CONTROL_HEIGHT);
        practiceButton.addActionListener(e -> setPractice(!practice));
        RoundedButton previous = StudyKit.iconButton(
                StudioIcons.chevL(StudioTheme.FG), "Padrões anteriores", StudioTheme.CONTROL_HEIGHT);
        previous.addActionListener(e -> turnPage(-1));
        RoundedButton following = StudyKit.iconButton(
                StudioIcons.chevR(StudioTheme.FG), "Próximos padrões", StudioTheme.CONTROL_HEIGHT);
        following.addActionListener(e -> turnPage(1));
        pageLabel.setHorizontalAlignment(SwingConstants.CENTER);
        pageLabel.setPreferredSize(new Dimension(48, 20));
        StudyKit.Line patternLine = new StudyKit.Line(6)
                .left(categoryChips, categoryDropdown)
                .right(StudioComponents.keyButton(controller), variationDropdown, ideasButton, practiceButton,
                        previous, pageLabel, following);
        for (int i = 0; i < MAX_CARDS; i++) {
            final int position = i;
            cards[i] = new PatternCard();
            cards[i].addActionListener(e -> choosePattern(cards[position].pattern));
            cardRow.add(cards[i]);
        }

        // --- Assembly ---
        StudyKit.Column controls = new StudyKit.Column()
                .row(new ControlRow(), 0)
                .row(patternLine, 10)
                .row(cardRow, 10);
        controls.setBorder(BorderFactory.createEmptyBorder(8, StudyKit.SIDE, 8, StudyKit.SIDE));
        drawing = new ArpeggioDrawing(pianoDock, n -> controller.playNote(n.tone().midi(), 1.1));
        mainView.row(controls, 0).fill(drawing, 0);

        picker = new ChordPicker(new PickerListener());
        pickerView.setBackground(StudioTheme.BG);
        pickerView.add(picker, BorderLayout.NORTH);
        add(mainView, BorderLayout.CENTER);

        timer = new Timer(100, e -> advance());
        timer.setRepeats(false);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                showPatterns();
            }
        });
        refresh();
    }

    // --- Entry points of the other screens ---

    /** Opens one chord, given by its distance from the tonic, with a pattern that suits it. */
    public void loadSingleChord(int rootOffset, ChordQuality quality) {
        stop();
        closePicker();
        progressionMode = false;
        singleOffset = NoteName.wrapPc(rootOffset);
        singleQuality = quality == null ? ChordQuality.MAJ9 : quality;
        singleOpening = VoicingStyle.ABERTO;
        ArpeggioCatalog.byId(CurriculumCatalog.suggestArpPatternForBuilder(singleQuality).id())
                .ifPresent(p -> selectPattern(p, Variation.ORIGINAL));
        refresh();
    }

    /** Opens the progression shared with Ritmo and Compor. */
    public void loadCustomSource() {
        stop();
        closePicker();
        progressionMode = true;
        slotIndex = 0;
        refresh();
    }

    // --- Mode contract ---

    @Override
    public JComponent getHeaderSubComponent() {
        return null;
    }

    @Override
    public boolean hasOwnKeyButton() {
        return true;
    }

    @Override
    public void onModeShown() {
        pianoDock.setStageVisible(pickerOpen);
        refresh();
    }

    /** Also reached with Esc, which therefore closes the chord picker. */
    @Override
    public void onModeHidden() {
        stop();
        closePicker();
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (repeat || pickerOpen) {
            return false;
        }
        switch (keyCode) {
            case KeyEvent.VK_SPACE -> toggleLoop();
            case KeyEvent.VK_LEFT -> stepSlot(-1);
            case KeyEvent.VK_RIGHT -> stepSlot(1);
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Practice: the notes of a step may come in any order and in any octave. */
    @Override
    public void onMidiNoteOn(int midi, int velocity) {
        if (!practice || pickerOpen || bar.isEmpty()) {
            return;
        }
        if (playback != Playback.IDLE) {
            stop();
        }
        int pc = NoteName.wrapPc(midi);
        Set<Integer> wanted = new HashSet<>();
        bar.get(step).forEach(n -> wanted.add(n.tone().pc()));
        if (!wanted.contains(pc)) {
            mistake = "Você tocou " + NoteName.format(pc, controller.getAccidentalMode());
            showStep();
            return;
        }
        mistake = null;
        found.add(pc);
        if (found.containsAll(wanted)) {
            found.clear();
            if (step + 1 < bar.size()) {
                step++;
            } else {
                finishBar();
                if (!progressionMode || slotIndex == 0) {
                    controller.playSuccessChime();
                }
                refresh();
                return;
            }
        }
        showStep();
    }

    // --- Chords ---

    private List<SavedChordEntry> progression() {
        List<SavedChordEntry> saved = controller.getCustomMetroChords();
        if (!saved.isEmpty()) {
            return saved;
        }
        List<SavedChordEntry> first = new ArrayList<>();
        for (CurriculumCatalog.ProgChord c : CurriculumCatalog.progressions().getFirst().chords()) {
            first.add(entry(c.degreeOffset(), c.quality(), VoicingStyle.ABERTO));
        }
        return first;
    }

    private static SavedChordEntry entry(int offset, ChordQuality quality, VoicingStyle opening) {
        return new SavedChordEntry(offset, quality.key(), opening.name(),
                CurriculumCatalog.detectHarmonicFunction(offset, quality).name());
    }

    private static ChordQuality qualityOf(SavedChordEntry e) {
        return ChordQuality.fromKey(e.getQualityKey()).orElse(ChordQuality.MAJ9);
    }

    private static VoicingStyle openingOf(SavedChordEntry e) {
        for (VoicingStyle style : VoicingStyle.values()) {
            if (style.name().equalsIgnoreCase(e.getVoicingName())) {
                return style;
            }
        }
        return VoicingStyle.ABERTO;
    }

    /** A lone chord takes the usual name of its root; inside a progression the key decides. */
    private String rootName(int offset) {
        int key = controller.getKeyPc();
        AccidentalMode accidentals = controller.getAccidentalMode();
        return progressionMode
                ? NoteName.rootInKey(key, NoteName.wrapPc(key + offset), accidentals)
                : NoteName.format(NoteName.wrapPc(key + offset), accidentals);
    }

    private VoicedChord voice(int offset, ChordQuality quality, VoicingStyle opening) {
        return VoicingEngine.applyVoicing(rootName(offset), quality, opening, controller.getNotationStyle(), "", null);
    }

    private VoicedChord voice(SavedChordEntry e) {
        return voice(e.getOffset(), qualityOf(e), openingOf(e));
    }

    private SavedChordEntry currentEntry() {
        if (!progressionMode) {
            return entry(singleOffset, singleQuality, singleOpening);
        }
        List<SavedChordEntry> chords = progression();
        slotIndex = Math.min(slotIndex, chords.size() - 1);
        return chords.get(slotIndex);
    }

    private void openSource(boolean asProgression) {
        stop();
        progressionMode = asProgression;
        slotIndex = 0;
        refresh();
    }

    private void openSlot(int index) {
        stop();
        slotIndex = index;
        refresh();
        controller.playChord(chord);
    }

    private void stepSlot(int delta) {
        int next = slotIndex + delta;
        if (progressionMode && next >= 0 && next < progression().size()) {
            openSlot(next);
        }
    }

    private void addChord() {
        List<SavedChordEntry> chords = progression();
        if (chords.size() >= ChordSlots.COUNT) {
            return;
        }
        SavedChordEntry last = chords.getLast();
        Idea idea = ideasFor(qualityOf(last)).getFirst();
        append(NoteName.wrapPc(last.getOffset() + idea.offset()), idea.quality());
        openPicker();
        controller.playChord(chord);
    }

    private void append(int offset, ChordQuality quality) {
        List<SavedChordEntry> chords = progression();
        chords.add(entry(offset, quality, VoicingStyle.ABERTO));
        stop();
        slotIndex = chords.size() - 1;
        controller.setCustomMetroChords(chords);
        refresh();
    }

    private void edit(int offset, ChordQuality quality, VoicingStyle opening) {
        stop();
        if (progressionMode) {
            List<SavedChordEntry> chords = progression();
            chords.set(slotIndex, entry(offset, quality, opening));
            controller.setCustomMetroChords(chords);
        } else {
            singleOffset = offset;
            singleQuality = quality;
            singleOpening = opening;
        }
        refresh();
        controller.playChord(chord);
    }

    // --- Picker ---

    private void openPicker() {
        stop();
        pickerOpen = true;
        pianoDock.setStageVisible(true);
        remove(mainView);
        add(pickerView, BorderLayout.CENTER);
        refresh();
    }

    private void closePicker() {
        if (!pickerOpen) {
            return;
        }
        pickerOpen = false;
        pianoDock.setStageVisible(false);
        remove(pickerView);
        add(mainView, BorderLayout.CENTER);
        refresh();
    }

    private final class PickerListener implements ChordPicker.Listener {
        @Override
        public void rootChosen(int pc) {
            SavedChordEntry e = currentEntry();
            edit(NoteName.wrapPc(pc - controller.getKeyPc()), qualityOf(e), openingOf(e));
        }

        @Override
        public void qualityChosen(ChordQuality quality) {
            SavedChordEntry e = currentEntry();
            edit(e.getOffset(), quality, openingOf(e));
        }

        @Override
        public void openingChosen(VoicingStyle style) {
            SavedChordEntry e = currentEntry();
            edit(e.getOffset(), qualityOf(e), style);
        }

        @Override
        public void slotChosen(int index) {
            openSlot(index);
        }

        @Override
        public void addRequested() {
            addChord();
        }

        @Override
        public void moveRequested(int delta) {
            List<SavedChordEntry> chords = progression();
            int target = slotIndex + delta;
            if (target < 0 || target >= chords.size()) {
                return;
            }
            chords.add(target, chords.remove(slotIndex));
            slotIndex = target;
            controller.setCustomMetroChords(chords);
            refresh();
        }

        @Override
        public void removeRequested() {
            List<SavedChordEntry> chords = progression();
            if (chords.size() > 1) {
                chords.remove(slotIndex);
                slotIndex = Math.min(slotIndex, chords.size() - 1);
                controller.setCustomMetroChords(chords);
                refresh();
            }
        }

        @Override
        public void closed() {
            closePicker();
        }
    }

    // --- Patterns ---

    private void openCategory(int index) {
        category = index == 0 ? null : Category.values()[index - 1];
        page = 0;
        showPatterns();
    }

    private void turnPage(int delta) {
        page = Math.floorMod(page + delta, pages());
        showPatterns();
    }

    private int pages() {
        int perPage = cardRow.columns();
        return (ArpeggioCatalog.inCategory(category).size() + perPage - 1) / perPage;
    }

    private void choosePattern(Pattern chosen) {
        selectPattern(chosen, variation);
        startPattern();
    }

    private void selectPattern(Pattern chosen, Variation chosenVariation) {
        pattern = chosen;
        variation = chosenVariation;
        bpm = Math.max(MIN_BPM, Math.min(MAX_BPM, chosen.bpm()));
        bpmSlider.setValue(bpm);
        if (!ArpeggioCatalog.inCategory(category).contains(chosen)) {
            category = null;
        }
        page = ArpeggioCatalog.inCategory(category).indexOf(chosen) / cardRow.columns();
    }

    /** Lets the new pattern be heard at once: the loop goes on with it, or one bar is played. */
    private void startPattern() {
        Playback next = playback == Playback.LOOP ? Playback.LOOP : Playback.ONE_BAR;
        stop();
        refresh();
        start(next);
    }

    /** Chords that usually follow, by the role of the current one. */
    private static List<Idea> ideasFor(ChordQuality quality) {
        return switch (quality) {
            case DOM7, DOM13, SUS9, ALT_7SHARP9B13, DOM7_SHARP11 -> List.of(
                    new Idea(5, ChordQuality.MAJ9, "resolve em casa"),
                    new Idea(2, ChordQuality.M9, "engana a resolução"),
                    new Idea(6, ChordQuality.DOM7_SHARP11, "troca pelo trítono"));
            case MIN, M7, M9, M11, MIN_MAJ9 -> List.of(
                    new Idea(5, ChordQuality.DOM13, "prepara a resolução"),
                    new Idea(3, ChordQuality.MAJ9, "vai ao relativo maior"),
                    new Idea(10, ChordQuality.MAJ7, "abre com suavidade"));
            default -> List.of(
                    new Idea(5, ChordQuality.MAJ7_SHARP11, "sobe com brilho"),
                    new Idea(9, ChordQuality.M9, "escurece no relativo"),
                    new Idea(7, ChordQuality.SUS9, "cria expectativa"));
        };
    }

    private JComponent ideasPanel() {
        JPanel list = new JPanel(new GridLayout(0, 1, 0, 2));
        list.setBackground(StudioTheme.CARD);
        SavedChordEntry from = currentEntry();
        int seed = ArpeggioCatalog.patterns().indexOf(pattern) + from.getOffset();
        List<Idea> ideas = ideasFor(qualityOf(from));
        for (int i = 0; i < ideas.size(); i++) {
            Idea idea = ideas.get(i);
            int offset = NoteName.wrapPc(from.getOffset() + idea.offset());
            List<Pattern> suited = new ArrayList<>(ArpeggioCatalog.fitting(idea.quality()));
            suited.remove(pattern);
            Pattern with = suited.get((seed + i * 3) % suited.size());
            RoundedButton b = StudyKit.outlineButton("", null);
            b.setOutlineColor(null);
            b.setLayout(new BorderLayout(0, 2));
            b.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            b.add(StudyKit.label(voice(offset, idea.quality(), VoicingStyle.ABERTO).symbol() + ", " + idea.why(),
                    StudioTheme.FONT_UI_BOLD, StudioTheme.FG), BorderLayout.NORTH);
            b.add(StudyKit.label("com " + with.name(), StudioTheme.FONT_UI_SM, StudioTheme.MUTED), BorderLayout.SOUTH);
            b.setPreferredSize(new Dimension(290, 56));
            b.addActionListener(e -> {
                StudioPopover.closeAll(getRootPane());
                useIdea(offset, idea.quality(), with);
            });
            list.add(b);
        }
        return list;
    }

    private void useIdea(int offset, ChordQuality quality, Pattern with) {
        stop();
        selectPattern(with, Variation.ORIGINAL);
        if (!progressionMode) {
            singleOffset = offset;
            singleQuality = quality;
            singleOpening = VoicingStyle.ABERTO;
        } else if (progression().size() < ChordSlots.COUNT) {
            append(offset, quality);
        } else {
            controller.showToast("A progressão já tem " + ChordSlots.COUNT + " acordes.");
        }
        refresh();
        start(Playback.ONE_BAR);
    }

    // --- Playing ---

    private void toggleLoop() {
        if (playback == Playback.LOOP) {
            stop();
        } else {
            stop();
            start(Playback.LOOP);
        }
    }

    private void start(Playback how) {
        if (bar.isEmpty()) {
            return;
        }
        playback = how;
        step = 0;
        rounds = 0;
        mistake = null;
        found.clear();
        playButton.setText(how == Playback.LOOP ? "Pausar" : "Começar");
        nextStepAt = System.nanoTime();
        soundStep();
    }

    private void stop() {
        timer.stop();
        playback = Playback.IDLE;
        step = 0;
        rounds = 0;
        mistake = null;
        found.clear();
        playButton.setText("Começar");
        showStep();
    }

    boolean isPlaying() {
        return timer.isRunning();
    }

    private double beatSeconds() {
        return 60.0 / bpm;
    }

    private void soundStep() {
        List<PlayedNote> notes = bar.get(step);
        for (PlayedNote n : notes) {
            controller.playNote(n.tone().midi(), Math.max(0.6, n.duration() * beatSeconds() * 1.1));
        }
        showStep();
        double here = notes.getFirst().start();
        double next = step + 1 < bar.size()
                ? bar.get(step + 1).getFirst().start()
                : pattern.beats() + (playback == Playback.LOOP ? bar.getFirst().getFirst().start() : 0);
        // The due time is absolute, so late timer events do not add up.
        nextStepAt += Math.round((next - here) * beatSeconds() * 1e9);
        timer.setInitialDelay((int) Math.max(1, (nextStepAt - System.nanoTime()) / 1_000_000));
        timer.restart();
    }

    private void advance() {
        if (playback == Playback.IDLE) {
            return;
        }
        if (step + 1 < bar.size()) {
            step++;
        } else if (playback == Playback.ONE_BAR) {
            stop();
            return;
        } else {
            finishBar();
            refresh();
        }
        soundStep();
    }

    /** Goes back to the first step, on the next chord when there is a progression. */
    private void finishBar() {
        step = 0;
        if (progressionMode) {
            slotIndex = (slotIndex + 1) % progression().size();
        }
        if (!progressionMode || slotIndex == 0) {
            rounds++;
        }
    }

    private void setPractice(boolean on) {
        stop();
        practice = on;
        refresh();
    }

    // --- Rendering ---

    @Override
    public void refresh() {
        SavedChordEntry entry = currentEntry();
        chord = voice(entry);
        bar = groupByStart(ArpeggioCatalog.play(pattern, variation, chord));
        step = Math.min(step, Math.max(0, bar.size() - 1));

        sourceChips.setChosen(progressionMode ? 1 : 0);
        chordButton.setVisible(!progressionMode);
        slots.setVisible(progressionMode);
        buildButton.setVisible(progressionMode);
        chordButton.setIcon(StudyKit.chordName(chord.symbol(), 42).chevron(12));
        chordButton.getAccessibleContext().setAccessibleName("Trocar o acorde, agora " + chord.symbol());
        List<String> symbols = progressionMode
                ? progression().stream().map(e -> voice(e).symbol()).toList() : null;
        if (progressionMode) {
            slots.show(symbols, slotIndex);
        }
        bpmLabel.setText(bpm + " BPM");
        variationDropdown.setSelectedIndex(variation.ordinal());
        practiceButton.setIcon(StudioIcons.target(practice ? StudioTheme.PRIMARY_FG : StudioTheme.FG));
        practiceButton.setToolTipText(practice ? "Sair do treino" : "Treinar no teclado, nota por nota");
        StudyKit.setChosen(practiceButton, practice, false);
        showPatterns();
        if (pickerOpen) {
            int offset = entry.getOffset();
            picker.show(new ChordPicker.State(chord.symbol(), NoteName.wrapPc(controller.getKeyPc() + offset),
                            qualityOf(entry), openingOf(entry), symbols, slotIndex),
                    pc -> rootName(pc - controller.getKeyPc()),
                    q -> q.formatSymbol(rootName(offset), controller.getNotationStyle()));
        }
        drawing.showBar(bar, pattern.beats());
        showStep();
        revalidate();
        repaint();
    }

    private static List<List<PlayedNote>> groupByStart(List<PlayedNote> notes) {
        List<List<PlayedNote>> groups = new ArrayList<>();
        for (PlayedNote n : notes) {
            if (groups.isEmpty() || n.start() - groups.getLast().getFirst().start() > 1e-6) {
                groups.add(new ArrayList<>());
            }
            groups.getLast().add(n);
        }
        return groups;
    }

    private void showPatterns() {
        if (updating) {
            return;
        }
        updating = true;
        boolean narrow = StudyKit.isNarrow(StudyKit.viewportWidth(this));
        categoryChips.setVisible(!narrow);
        categoryDropdown.setVisible(narrow);
        int chosenCategory = category == null ? 0 : category.ordinal() + 1;
        categoryChips.setChosen(chosenCategory);
        categoryDropdown.setSelectedIndex(chosenCategory);

        page = Math.min(page, pages() - 1);
        pageLabel.setText((page + 1) + " de " + pages());
        List<Pattern> list = ArpeggioCatalog.inCategory(category);
        int columns = cardRow.columns();
        for (int i = 0; i < MAX_CARDS; i++) {
            int index = page * columns + i;
            boolean used = i < columns && index < list.size();
            cards[i].setVisible(used);
            if (used) {
                Pattern p = list.get(index);
                cards[i].show(p, variation, ArpeggioCatalog.fits(p, chord.quality()), p == pattern);
            }
        }
        cardRow.revalidate();
        updating = false;
    }

    /** Everything that changes while the pattern moves. */
    private void showStep() {
        if (chord == null || bar.isEmpty()) {
            return;
        }
        boolean moving = playback != Playback.IDLE;
        boolean stepping = moving || practice;
        drawing.showStep(stepping ? step : -1, stepping ? statusText(moving) : "");
        if (pickerOpen || !stepping) {
            pianoDock.setActiveChord(chord, chord.symbol() + ", " + pattern.name());
            return;
        }
        List<Mark> marks = bar.get(step).stream().map(n -> Mark.of(n.tone())).toList();
        Set<Integer> outline = new HashSet<>();
        for (int midi : chord.midiNotes()) {
            outline.add(midi);
        }
        pianoDock.showMarks(marks, outline);
    }

    private String statusText(boolean moving) {
        if (moving) {
            return rounds == 0 ? "" : StudyKit.count(rounds, "volta", "voltas");
        }
        List<String> names = new ArrayList<>();
        for (PlayedNote n : bar.get(step)) {
            names.add(n.tone().name() + (bar.get(step).size() == 1 ? " com o dedo " + n.finger() : ""));
        }
        String ask = String.join(" + ", names);
        if (mistake != null) {
            return mistake + ". Agora é " + ask;
        }
        return "Toque " + ask + (rounds == 0 ? "" : ", " + StudyKit.count(rounds, "volta feita", "voltas feitas"));
    }

    // --- Pieces ---

    /** Source, chord or slots, tempo and play. The places are fixed, so changing the source moves nothing. */
    private final class ControlRow extends JPanel {
        private ControlRow() {
            super(null);
            setBackground(StudioTheme.BG);
            for (RoundedButton b : sourceChips.buttons()) {
                add(b);
            }
            add(chordButton);
            add(slots);
            add(buildButton);
            add(bpmLabel);
            add(bpmSlider);
            add(playButton);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(900, ROW_HEIGHT);
        }

        @Override
        public void doLayout() {
            boolean narrow = StudyKit.isNarrow(getWidth() + 2 * StudyKit.SIDE);
            int half = ROW_HEIGHT / 2;
            sourceChips.buttons().get(0).setBounds(0, 0, 104, half);
            sourceChips.buttons().get(1).setBounds(0, half, 104, half);
            int playWidth = narrow ? 96 : 116;
            int tempoWidth = narrow ? 104 : 150;
            int right = getWidth();
            playButton.setBounds(right - playWidth, (ROW_HEIGHT - 48) / 2, playWidth, 48);
            right -= playWidth + (narrow ? 12 : 20) + tempoWidth;
            bpmLabel.setBounds(right, 12, tempoWidth, 20);
            // The track starts a few pixels inside the slider.
            bpmSlider.setBounds(right - 11, 34, tempoWidth + 18, 24);
            right -= narrow ? 12 : 24;
            int left = 104 + (narrow ? 12 : 20);
            chordButton.setBounds(left, 0, Math.min(right - left, chordButton.getPreferredSize().width), ROW_HEIGHT);
            int build = 66;
            slots.setBounds(left, 0, right - left - build - 6, ROW_HEIGHT);
            buildButton.setBounds(right - build, 0, build, ROW_HEIGHT);
        }
    }

    /** Five or six cards of equal width; missing cards leave their place empty. */
    private final class CardRow extends JPanel implements StudyKit.WidthAware {
        private static final int GAP = 8;

        private CardRow() {
            super(null);
            setBackground(StudioTheme.BG);
        }

        private int columns() {
            return StudyKit.isNarrow(StudyKit.viewportWidth(ArpeggioPanel.this)) ? MAX_CARDS - 1 : MAX_CARDS;
        }

        @Override
        public int heightFor(int width) {
            return columns() == MAX_CARDS ? 98 : 82;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(900, heightFor(900));
        }

        @Override
        public void doLayout() {
            int n = columns();
            double w = (getWidth() - GAP * (n - 1.0)) / n;
            for (int i = 0; i < n; i++) {
                int x = (int) Math.round(i * (w + GAP));
                cards[i].setBounds(x, 0, (int) Math.round(w), getHeight());
            }
        }
    }

    /** Name, style and a small piano roll of one bar. */
    private static final class PatternCard extends RoundedButton {
        private Pattern pattern;
        private List<Step> steps = List.of();
        private String caption = "";
        private boolean chosen;

        private PatternCard() {
            setBackground(StudioTheme.CARD);
            setArc(StudioTheme.CARD_ARC);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        private void show(Pattern pattern, Variation variation, boolean fits, boolean chosen) {
            this.pattern = pattern;
            this.steps = ArpeggioCatalog.steps(pattern, variation);
            this.caption = pattern.style() + (fits ? ", combina" : "");
            this.chosen = chosen;
            setToolTipText(pattern.desc());
            getAccessibleContext().setAccessibleName(pattern.name() + ", " + caption);
            getAccessibleContext().setAccessibleDescription(chosen ? "selecionado" : null);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (pattern == null) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int w = getWidth();
                int h = getHeight();
                int arc = StudioTheme.CARD_ARC;
                g2.setColor(chosen ? StudioTheme.FG : getModel().isRollover() ? StudioTheme.BORDER_STRONG : StudioTheme.BORDER);
                g2.setStroke(StudioTheme.STROKE_2);
                g2.draw(new RoundRectangle2D.Float(1, 1, w - 2f, h - 2f, arc, arc));
                g2.setFont(StudioTheme.FONT_UI_BOLD.deriveFont(13.5f));
                g2.setColor(StudioTheme.FG);
                g2.drawString(StudyKit.fit(pattern.name(), g2.getFontMetrics(), w - 22), 12, 21);
                g2.setFont(StudioTheme.FONT_UI_SM);
                g2.setColor(StudioTheme.MUTED);
                g2.drawString(StudyKit.fit(caption, g2.getFontMetrics(), w - 22), 12, 38);
                double rollTop = 46;
                double rollHeight = h - rollTop - 14;
                double beatWidth = (w - 24.0) / pattern.beats();
                double noteWidth = Math.min(beatWidth * 0.36, 11);
                for (Step s : steps) {
                    double tone = s.toneIndex() == ArpeggioCatalog.OCTAVE_TONE ? 1.4 : s.toneIndex();
                    double y = rollTop + rollHeight * (1 - tone / 4.0);
                    g2.setColor(StudioTheme.colorForHand(s.hand()));
                    g2.fill(new RoundRectangle2D.Double(12 + s.start() * beatWidth, y, noteWidth, 4, 4, 4));
                }
                StudioComponents.paintFocusRing(g2, this, arc);
            } finally {
                g2.dispose();
            }
        }
    }
}
