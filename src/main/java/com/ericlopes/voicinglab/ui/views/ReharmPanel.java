package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.ChordParser;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.ReharmTemplate;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.ReharmEngine;
import com.ericlopes.voicinglab.theory.ReharmStyle;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.PianoDockPanel.MarkState;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioIcons;
import com.ericlopes.voicinglab.ui.StudioPopover;
import com.ericlopes.voicinglab.ui.StudioTheme;
import com.ericlopes.voicinglab.ui.views.ChordViews.ChordCard;
import com.ericlopes.voicinglab.ui.views.ChordViews.PlusButton;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Compor: up to eight chords side by side. Pick a style for all of them, change the colour of the
 * selected one, or let "+" place a passing chord before the next.
 */
@SuppressWarnings("serial")
public final class ReharmPanel extends JPanel implements ModeView {

    private static final int MAX_CHORDS = ChordParser.MAX_CHORDS;
    private static final int FILL_STEP_MS = 290;

    private static final List<ChordQuality> MINOR = List.of(
            ChordQuality.M7, ChordQuality.M9, ChordQuality.M11, ChordQuality.MIN_MAJ9);
    private static final List<ChordQuality> MAJOR = List.of(
            ChordQuality.MAJ7, ChordQuality.MAJ9, ChordQuality.SIX_NINE, ChordQuality.MAJ7_SHARP11, ChordQuality.ADD9);
    private static final List<ChordQuality> DOMINANT = List.of(
            ChordQuality.DOM7, ChordQuality.DOM13, ChordQuality.SUS9, ChordQuality.DOM7_SHARP11, ChordQuality.ALT_7SHARP9B13);

    private final AppController controller;
    private final PianoDockPanel dock;
    private final Consumer<ModeId> navigate;

    private final JPanel headerSub;
    private final ViewLayout.Column stage;
    private final ProgressionEditor editor;
    private final Map<ReharmStyle, JButton> styleChips = new EnumMap<>(ReharmStyle.class);
    private final JButton playAll;
    private final CardRow cards;
    private final ViewLayout.WrapRow inspector;
    private final ViewLayout.WrapRow details;

    private final List<Step> steps = new ArrayList<>();
    /** Style of the whole progression; {@code null} after a chord was changed by hand. */
    private ReharmStyle style = ReharmStyle.NEOSOUL;
    private int selected;

    private final List<Cue> queue = new ArrayList<>();
    private int cue;
    private boolean playingAll;
    private Timer timer;

    /**
     * A chord as it is now, with the plain one it came from.
     *
     * @param reason why the current chord works, or an empty text
     */
    private record Step(ChordSlot now, ChordSlot original, String reason, boolean passing) {
        private static Step plain(ChordSlot slot) {
            return new Step(slot, slot, "", false);
        }
    }

    /** One moment of a playback: the chord to sound and the card to select, or -1 for none. */
    private record Cue(VoicedChord chord, int card) {
    }

    public ReharmPanel(AppController controller, PianoDockPanel dock, Consumer<ModeId> navigate) {
        super(new BorderLayout());
        this.controller = Objects.requireNonNull(controller, "controller");
        this.dock = Objects.requireNonNull(dock, "dock");
        this.navigate = Objects.requireNonNull(navigate, "navigate");
        setBackground(StudioTheme.BG);

        // --- Page bar ---
        StudioComponents.Dropdown<ReharmTemplate> templates = StudioComponents.dropdown(
                CurriculumCatalog.reharmTemplates(), 0, ReharmTemplate::name, this::loadTemplate);
        templates.setPrefix("Modelo ");
        templates.setToolTipText("Começar de um modelo");
        JButton options = StudioComponents.iconButton(StudioIcons.vary(StudioTheme.FG), "Andamento, original e arpejos");
        options.addActionListener(e -> StudioPopover.toggle(options, optionsPanel(options), StudioPopover.Align.RIGHT, null));
        headerSub = new ViewLayout.WrapRow(8, 0);
        headerSub.add(templates);
        headerSub.add(options);

        stage = new ViewLayout.Column(StudioTheme.BG);
        stage.setBorder(BorderFactory.createEmptyBorder(8, 20, 12, 20));

        // --- Key, style and what to do with the result ---
        ViewLayout.WrapRow tools = new ViewLayout.WrapRow(4, 8);
        tools.add(StudioComponents.keyButton(controller));
        for (ReharmStyle s : ReharmStyle.values()) {
            JButton chip = ChordViews.chip(s == ReharmStyle.JAZZ ? "Jazz" : s.label(), () -> applyStyle(s));
            styleChips.put(s, chip);
            tools.add(chip);
        }
        JButton build = StudioComponents.studioButton("Montar acordes", null);
        build.addActionListener(e -> openEditor());
        playAll = StudioComponents.studioButton("Ouvir tudo", null);
        playAll.addActionListener(e -> toggleAll());
        JButton rhythm = StudioComponents.primaryButton("Treinar no ritmo", null);
        rhythm.addActionListener(e -> send(ModeId.METRONOME));
        tools.push(build);
        tools.add(playAll);
        tools.add(rhythm);
        stage.add(tools, 0);

        // --- Chords ---
        cards = new CardRow();
        stage.add(cards, 16);

        // --- Selected chord ---
        inspector = new ViewLayout.WrapRow(6, 6);
        stage.add(inspector, 16);
        details = new ViewLayout.WrapRow(4, 0);
        stage.add(details, 4);

        editor = new ProgressionEditor(controller, dock, this::useEdited, this::closeEditor);
        add(stage, BorderLayout.CENTER);
        loadTemplate(CurriculumCatalog.reharmTemplates().get(0));
    }

    // --- ModeView ---

    @Override
    public JComponent getHeaderSubComponent() {
        return headerSub;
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
        render();
    }

    @Override
    public void onModeHidden() {
        stopPlayback();
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (repeat || isEditing()) {
            return false;
        }
        switch (keyCode) {
            case KeyEvent.VK_SPACE -> toggleAll();
            case KeyEvent.VK_LEFT -> pick(Math.floorMod(selected - 1, steps.size()));
            case KeyEvent.VK_RIGHT -> pick((selected + 1) % steps.size());
            case KeyEvent.VK_DELETE -> removeSelected();
            default -> {
                return false;
            }
        }
        return true;
    }

    // --- Progression ---

    private void loadTemplate(ReharmTemplate template) {
        stopPlayback();
        closeEditor();
        steps.clear();
        for (CurriculumCatalog.ReharmTemplateChord c : template.chords()) {
            steps.add(Step.plain(new ChordSlot(c.degreeOffset(), c.quality())));
        }
        selected = 0;
        applyStyle(style == null ? ReharmStyle.ORIG : style);
    }

    /** Dresses every chord again from its plain version. Passing chords stay as they are. */
    private void applyStyle(ReharmStyle newStyle) {
        stopPlayback();
        style = newStyle;
        int keyPc = controller.getKeyPc();
        steps.replaceAll(step -> {
            if (step.passing()) {
                return step;
            }
            ChordSlot plain = step.original();
            ReharmEngine.ReharmBar bar = ReharmEngine.suggestForChord(plain.rootPc(controller), plain.quality(), newStyle,
                    keyPc, controller.getAccidentalMode(), controller.getNotationStyle());
            ChordSlot dressed = new ChordSlot(bar.rootPc() - keyPc, bar.quality(), plain.voicing());
            return new Step(dressed, plain, bar.reason(), false);
        });
        render();
    }

    private void pick(int index) {
        stopPlayback();
        selected = index;
        controller.playChord(steps.get(index).now().voice(controller));
        render();
    }

    private void replaceSelected(ChordSlot slot, String reason) {
        stopPlayback();
        Step old = steps.get(selected);
        steps.set(selected, new Step(slot, old.passing() ? slot : old.original(), reason, old.passing()));
        style = null;
        controller.playChord(slot.voice(controller));
        render();
    }

    private void removeSelected() {
        if (steps.size() <= 1) {
            return;
        }
        stopPlayback();
        steps.remove(selected);
        selected = Math.max(0, selected - 1);
        render();
    }

    /** Places a passing chord after {@code index}, leading to the next chord or back to the first. */
    private void insertPassing(int index) {
        if (steps.size() >= MAX_CHORDS) {
            controller.showToast("Cabem até 8 acordes.");
            return;
        }
        stopPlayback();
        List<ReharmEngine.PassingChord> ideas = passingIdeas(index, (index + 1) % steps.size());
        // The tritone substitute walks into the target by semitone, whatever comes before.
        ReharmEngine.PassingChord idea = ideas.get(1);
        ChordSlot slot = new ChordSlot(idea.rootPc() - controller.getKeyPc(), idea.quality());
        selected = index + 1;
        steps.add(selected, new Step(slot, slot, idea.reason(), true));
        controller.playChord(slot.voice(controller));
        render();
    }

    private List<ReharmEngine.PassingChord> passingIdeas(int from, int to) {
        ChordSlot a = steps.get(from).now();
        ChordSlot b = steps.get(to).now();
        return ReharmEngine.passingChordsBetween(a.rootPc(controller), a.quality(), b.rootPc(controller), b.quality());
    }

    // --- Editor ---

    private void openEditor() {
        stopPlayback();
        editor.open(steps.stream().map(Step::now).toList(), selected);
        swap(stage, editor);
    }

    private void closeEditor() {
        if (isEditing()) {
            swap(editor, stage);
            render();
        }
    }

    private boolean isEditing() {
        return editor != null && editor.getParent() == this;
    }

    private void swap(JComponent from, JComponent to) {
        remove(from);
        add(to, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    /** Chords that were only moved keep their history; the others become plain chords. */
    private void useEdited(List<ChordSlot> edited, int index) {
        Map<ChordSlot, Step> known = new IdentityHashMap<>();
        steps.forEach(step -> known.put(step.now(), step));
        steps.clear();
        for (ChordSlot slot : edited) {
            Step step = known.get(slot);
            if (step == null) {
                style = null;
                step = Step.plain(slot);
            }
            steps.add(step);
        }
        selected = index;
    }

    // --- Playback ---

    private void toggleAll() {
        if (playingAll) {
            stopPlayback();
            render();
            return;
        }
        List<Cue> cues = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            cues.add(new Cue(steps.get(i).now().voice(controller), i));
        }
        play(cues, chordStepMs());
        playingAll = true;
        playAll.setText("Parar");
    }

    private void playOriginal() {
        List<Cue> cues = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            if (!steps.get(i).passing()) {
                cues.add(new Cue(steps.get(i).original().voice(controller), i));
            }
        }
        if (!cues.isEmpty()) {
            play(cues, chordStepMs());
        }
    }

    /** The chord before, the selected passing chord and the one it leads to. */
    private void playBridge() {
        int n = steps.size();
        List<Cue> cues = new ArrayList<>();
        for (int i : new int[]{Math.floorMod(selected - 1, n), selected, (selected + 1) % n}) {
            cues.add(new Cue(steps.get(i).now().voice(controller), -1));
        }
        play(cues, 720);
    }

    /** Two beats per chord. */
    private int chordStepMs() {
        return Math.max(250, 120_000 / controller.getReharmBpm());
    }

    private void play(List<Cue> cues, int stepMs) {
        stopPlayback();
        queue.addAll(cues);
        cue = 0;
        soundCue(stepMs);
        startTimer(stepMs, () -> {
            cue++;
            if (cue >= queue.size()) {
                stopPlayback();
                render();
            } else {
                soundCue(stepMs);
            }
        });
    }

    private void soundCue(int stepMs) {
        Cue now = queue.get(cue);
        controller.playChordMidis(now.chord().midiNotes(), stepMs / 1000.0 * 1.15, controller.isArpeggio());
        if (now.card() >= 0) {
            selected = now.card();
            render();
        }
        // The original version may differ from the card, so the piano follows what is heard.
        light(now.chord());
    }

    private void playFill(ReharmEngine.PassingFill fill) {
        stopPlayback();
        int[] midis = fill.midis();
        cue = 0;
        soundFillNote(fill, midis[0], 0);
        startTimer(FILL_STEP_MS, () -> {
            cue++;
            if (cue >= midis.length) {
                stopPlayback();
                render();
            } else {
                soundFillNote(fill, midis[cue], cue);
            }
        });
    }

    private void soundFillNote(ReharmEngine.PassingFill fill, int midi, int index) {
        controller.playNote(midi, 0.55);
        String name = fill.labels().get(index).replaceAll("\\d+$", "");
        dock.showMarks(List.of(new Mark(midi, name, null, isLeft(fill) ? MarkState.LEFT : MarkState.RIGHT)),
                Set.of());
    }

    private static boolean isLeft(ReharmEngine.PassingFill fill) {
        return "LH".equals(fill.hand());
    }

    private void startTimer(int delayMs, Runnable step) {
        timer = new Timer(delayMs, e -> step.run());
        timer.start();
    }

    private void stopPlayback() {
        controller.stopSequence();
        if (timer != null) {
            timer.stop();
            timer = null;
        }
        queue.clear();
        playingAll = false;
        playAll.setText("Ouvir tudo");
    }

    boolean isTimerRunning() {
        return timer != null && timer.isRunning();
    }

    private void send(ModeId target) {
        stopPlayback();
        controller.setCustomMetroChords(steps.stream().map(s -> s.now().toEntry()).toList());
        navigate.accept(target);
    }

    // --- Drawing ---

    private void render() {
        if (isEditing()) {
            editor.refresh();
            return;
        }
        selected = Math.max(0, Math.min(steps.size() - 1, selected));
        styleChips.forEach((s, chip) -> ChordViews.setSelected(chip, s == style));
        cards.sync();
        ViewLayout.rebuild(inspector, this::fillInspector);
        ViewLayout.rebuild(details, this::fillDetails);
        light(steps.get(selected).now().voice(controller));
        stage.revalidate();
        stage.repaint();
    }

    private void light(VoicedChord chord) {
        dock.setActiveChord(chord, chord.symbol() + ", " + chord.formula());
    }

    private void fillInspector() {
        Step step = steps.get(selected);
        ChordSlot now = step.now();
        List<JButton> elsewhere = new ArrayList<>();
        if (step.passing()) {
            int target = (selected + 1) % steps.size();
            inspector.add(ChordViews.heading("Passagem para " + steps.get(target).now().symbol(controller) + "  "));
            List<ChordSlot> seen = new ArrayList<>();
            for (ReharmEngine.PassingChord idea : passingIdeas(Math.floorMod(selected - 1, steps.size()), target)) {
                ChordSlot slot = new ChordSlot(idea.rootPc() - controller.getKeyPc(), idea.quality());
                if (!seen.contains(slot)) {
                    seen.add(slot);
                    inspector.add(option(slot, idea.reason(), idea.reason(), now));
                }
            }
        } else {
            inspector.add(ChordViews.heading("Trocar a cor de " + now.symbol(controller) + "  "));
            List<ChordSlot> seen = new ArrayList<>();
            for (ChordQuality q : coloursOf(now.quality())) {
                ChordSlot slot = new ChordSlot(now.offset(), q, now.voicing());
                seen.add(slot);
                inspector.add(option(slot, q.vibe(), "", now));
            }
            ChordSlot plain = step.original();
            for (ReharmEngine.SubstitutionOption o : ReharmEngine.substitutionOptions(
                    plain.rootPc(controller), plain.quality(), controller.getKeyPc())) {
                ChordSlot slot = new ChordSlot(o.rootPc() - controller.getKeyPc(), o.quality(), now.voicing());
                if (!seen.contains(slot)) {
                    seen.add(slot);
                    JButton b = option(slot, o.reason(), o.reason(), now);
                    if (slot.offset() == now.offset()) {
                        inspector.add(b);
                    } else {
                        elsewhere.add(b);
                    }
                }
            }
            if (!seen.contains(plain) && plain.offset() != now.offset()) {
                elsewhere.add(option(plain, "O acorde original.", "", now));
            }
        }
        if (!elsewhere.isEmpty()) {
            inspector.add(ChordViews.caption("  ou troque por  "));
            elsewhere.forEach(inspector::add);
        }
        if (steps.size() > 1) {
            inspector.add(ChordViews.link("Remover acorde", this::removeSelected));
        }
    }

    private JButton option(ChordSlot slot, String hint, String reason, ChordSlot now) {
        JButton b = ChordViews.chordOption(slot.symbol(controller), () -> replaceSelected(slot, reason));
        b.setToolTipText(hint);
        ChordViews.setSelected(b, slot.equals(now));
        return b;
    }

    private static List<ChordQuality> coloursOf(ChordQuality q) {
        List<ChordQuality> family = ChordSlot.isMinor(q) ? MINOR : DOMINANT.contains(q) ? DOMINANT : MAJOR;
        if (family.contains(q)) {
            return family;
        }
        List<ChordQuality> out = new ArrayList<>();
        out.add(q);
        out.addAll(family);
        return out;
    }

    private void fillDetails() {
        Step step = steps.get(selected);
        boolean changed = !step.now().equals(step.original());
        StringBuilder text = new StringBuilder(step.now().quality().vibe());
        if (changed) {
            text.append(" Era ").append(step.original().symbol(controller)).append(step.reason().isEmpty() ? "." : ":");
        }
        if (!step.reason().isEmpty() && (changed || step.passing())) {
            text.append(' ').append(step.reason());
        }
        details.add(ChordViews.caption(text + "  "));
        if (step.passing()) {
            details.add(ChordViews.link("Ouvir a passagem", this::playBridge));
        }
        if (steps.size() > 1) {
            JButton[] anchor = new JButton[1];
            anchor[0] = ChordViews.link("Frases de ligação",
                    () -> StudioPopover.toggle(anchor[0], fillsPanel(), StudioPopover.Align.LEFT, null));
            details.add(anchor[0]);
        }
    }

    private JPanel fillsPanel() {
        ChordSlot from = steps.get(selected).now();
        ChordSlot to = steps.get((selected + 1) % steps.size()).now();
        ViewLayout.Column body = ChordViews.popoverBody();
        body.add(ChordViews.heading("De " + from.symbol(controller) + " para " + to.symbol(controller)), 0);
        for (ReharmEngine.PassingFill fill : ReharmEngine.passingFillsInKey(from.rootPc(controller), from.quality(),
                to.rootPc(controller), to.quality(), controller.getKeyPc(), controller.getAccidentalMode())) {
            StudioComponents.ExampleRow row = StudioComponents.exampleRow(fill.title(),
                    String.join(" ", fill.labels()) + (isLeft(fill) ? ", esquerda" : ", direita"), () -> playFill(fill));
            row.setToolTipText(fill.desc());
            body.add(row, 8);
        }
        JButton practise = StudioComponents.studioButton("Treinar nos arpejos", null);
        practise.addActionListener(e -> send(ModeId.ARPEGGIO));
        body.add(practise, 8);
        return body;
    }

    private JPanel optionsPanel(JButton anchor) {
        ViewLayout.Column body = ChordViews.popoverBody();
        JLabel tempo = ChordViews.caption("");
        JSlider slider = new JSlider(RhythmPanel.MIN_BPM, RhythmPanel.MAX_BPM,
                Math.max(RhythmPanel.MIN_BPM, Math.min(RhythmPanel.MAX_BPM, controller.getReharmBpm())));
        slider.getAccessibleContext().setAccessibleName("Andamento");
        slider.setPreferredSize(new Dimension(240, StudioTheme.CONTROL_HEIGHT));
        tempo.setText("Andamento, " + slider.getValue() + " BPM");
        slider.addChangeListener(e -> {
            tempo.setText("Andamento, " + slider.getValue() + " BPM");
            if (!slider.getValueIsAdjusting()) {
                controller.setReharmBpm(slider.getValue());
            }
        });
        body.add(tempo, 0);
        body.add(slider, 0);
        body.add(ChordViews.caption("Compasso no Ritmo"), 8);
        int[] meters = {4, 3, 2};
        int active = controller.getReharmBeats() == 3 ? 1 : controller.getReharmBeats() == 2 ? 2 : 0;
        body.add(StudioComponents.segmentedGroup(List.of("4/4", "3/4", "2/4"), active,
                i -> controller.setReharmBeats(meters[i])), 6);
        JButton original = StudioComponents.studioButton("Ouvir o original", null);
        original.addActionListener(e -> playOriginal());
        body.add(original, 14);
        JButton practise = StudioComponents.studioButton("Treinar nos arpejos", null);
        practise.addActionListener(e -> {
            StudioPopover.closeTop(anchor.getRootPane());
            send(ModeId.ARPEGGIO);
        });
        body.add(practise, 6);
        return body;
    }

    /** Cards that share the width, each followed by a narrow "+" while there is room for more chords. */
    private final class CardRow extends JPanel {
        private static final int HEIGHT = 132;
        private static final int GAP = 6;
        private static final int MAX_CARD = 320;

        private final List<ChordCard> chordCards = new ArrayList<>();
        private final List<PlusButton> pluses = new ArrayList<>();

        private CardRow() {
            super(null);
            setBackground(StudioTheme.BG);
            for (int i = 0; i < MAX_CHORDS; i++) {
                final int index = i;
                chordCards.add(new ChordCard(() -> pick(index)));
                pluses.add(new PlusButton("Inserir passagem", () -> insertPassing(index)));
                add(chordCards.get(i));
                add(pluses.get(i));
            }
        }

        private void sync() {
            int n = steps.size();
            for (int i = 0; i < MAX_CHORDS; i++) {
                boolean used = i < n;
                chordCards.get(i).setVisible(used);
                pluses.get(i).setVisible(used && n < MAX_CHORDS);
                if (used) {
                    Step step = steps.get(i);
                    chordCards.get(i).show(step.now().voice(controller), step.passing() ? "passagem" : step.now().roman(), i == selected);
                    pluses.get(i).setToolTipText("Inserir passagem para " + steps.get((i + 1) % n).now().symbol(controller));
                }
            }
            revalidate();
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(600, HEIGHT);
        }

        @Override
        public void doLayout() {
            int n = steps.size();
            boolean open = n < MAX_CHORDS;
            int plus = open ? (getWidth() < 1100 ? 26 : 36) : 0;
            int fixed = open ? n * (plus + GAP) + (n - 1) * GAP : (n - 1) * GAP;
            int cardWidth = Math.min(MAX_CARD, (getWidth() - fixed) / n);
            // Spread the pixels lost in the division, so the last card ends at the margin.
            int spare = cardWidth == MAX_CARD ? 0 : getWidth() - fixed - cardWidth * n;
            int x = 0;
            for (int i = 0; i < n; i++) {
                int w = cardWidth + (i < spare ? 1 : 0);
                chordCards.get(i).setBounds(x, 0, w, getHeight());
                x += w + GAP;
                if (open) {
                    pluses.get(i).setBounds(x, 0, plus, getHeight());
                    x += plus + GAP;
                }
            }
        }
    }
}
