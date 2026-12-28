package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.ProgChord;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.Progression;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioIcons;
import com.ericlopes.voicinglab.ui.StudioPopover;
import com.ericlopes.voicinglab.ui.StudioTheme;
import com.ericlopes.voicinglab.ui.views.ChordViews.BarStrip;
import com.ericlopes.voicinglab.ui.views.ChordViews.ChordTitle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Ritmo: change chords in time. The bars run at the top, the current chord is the subject of the
 * screen and the next one is already outlined on the piano.
 */
@SuppressWarnings("serial")
public final class RhythmPanel extends JPanel implements ModeView {

    static final int MIN_BPM = 50;
    static final int MAX_BPM = 150;
    /** "Acelerar aos poucos" adds this much every {@link #LOOPS_PER_STEP} rounds. */
    static final int BPM_STEP = 5;
    static final int LOOPS_PER_STEP = 2;

    private static final int TICK_MS = 16;
    private static final String CUSTOM_ID = "custom";
    private static final int[] METERS = {4, 3, 2};

    private final AppController controller;
    private final PianoDockPanel dock;

    private final JPanel headerSub;
    private final List<Choice> choices = new ArrayList<>();
    private final StudioComponents.Dropdown<Choice> progression;
    private final ViewLayout.Column stage;
    private final ProgressionEditor editor;
    private final BarStrip strip;
    private final ChordTitle title;
    private final JLabel nextCaption;
    private final JLabel nextSymbol;
    private final JPanel nextBlock;
    private final JLabel bpmLabel;
    private final JSlider bpmSlider;
    private final JButton accelerate;
    private final JButton startButton;

    private final List<ChordSlot> bars = new ArrayList<>();
    /** Custom chords as last read or written here, to notice what another screen sent. */
    private List<SavedChordEntry> seenCustom;
    private String progressionId;
    private int bpm = 76;
    private int beatsPerBar = 4;
    private boolean clickOn = true;
    private boolean chordOn = true;
    private boolean countInOn = true;
    private boolean accelerating;

    private boolean playing;
    private boolean countingIn;
    private int bar;
    private int beat;
    private int loops;
    private long barStart;
    private final Timer timer;
    /** Nanosecond clock; tests replace it. */
    LongSupplier clock = System::nanoTime;

    private record Choice(String id, String name, String detail) {
    }

    public RhythmPanel(AppController controller, PianoDockPanel dock) {
        super(new BorderLayout());
        this.controller = Objects.requireNonNull(controller, "controller");
        this.dock = Objects.requireNonNull(dock, "dock");
        setBackground(StudioTheme.BG);
        timer = new Timer(TICK_MS, e -> tick());

        // --- Page bar: what to play ---
        choices.add(new Choice(CUSTOM_ID, "Minha progressão", ""));
        for (Progression p : CurriculumCatalog.progressions()) {
            choices.add(new Choice(p.id(), p.name(), p.style() + ", " + p.bpm() + " BPM"));
        }
        progression = StudioComponents.dropdown(choices, 0, Choice::name, c -> chooseProgression(c.id()))
                .setDetail(Choice::detail);
        progression.setToolTipText("Escolher a progressão");
        JButton build = StudioComponents.studioButton("Montar acordes", null);
        build.addActionListener(e -> openEditor());
        JButton options = StudioComponents.iconButton(StudioIcons.vary(StudioTheme.FG), "Compasso, clique e contagem");
        options.addActionListener(e -> StudioPopover.toggle(options, optionsPanel(), StudioPopover.Align.RIGHT, null));
        headerSub = new ViewLayout.WrapRow(8, 0);
        headerSub.add(progression);
        headerSub.add(build);
        headerSub.add(options);

        // --- Bars ---
        stage = new ViewLayout.Column(StudioTheme.BG);
        stage.setBorder(BorderFactory.createEmptyBorder(8, 20, 12, 20));
        strip = new BarStrip(this::pickBar);
        stage.add(strip, 0);

        // --- Now, next, tempo ---
        title = new ChordTitle(92);
        nextCaption = ChordViews.caption("Depois, no contorno das teclas");
        nextSymbol = StudioComponents.plainLabel("", StudioTheme.FONT_DISPLAY, StudioTheme.FG);
        nextBlock = ChordViews.stacked(nextCaption, nextSymbol, 0);
        bpmLabel = StudioComponents.plainLabel("", StudioTheme.FONT_CHORD_MD, StudioTheme.FG);
        // The track of a slider starts half a thumb after its edge.
        bpmLabel.setBorder(BorderFactory.createEmptyBorder(0, 9, 0, 0));
        bpmSlider = new JSlider(MIN_BPM, MAX_BPM, bpm);
        bpmSlider.setPreferredSize(new Dimension(180, 28));
        bpmSlider.getAccessibleContext().setAccessibleName("Andamento");
        bpmSlider.addChangeListener(e -> setBpm(bpmSlider.getValue()));
        accelerate = new ChordViews.OptionButton("", true);
        accelerate.addActionListener(e -> {
            accelerating = !accelerating;
            loops = 0;
            render();
        });
        startButton = StudioComponents.primaryButton("Começar", null);
        startButton.setBorder(BorderFactory.createEmptyBorder(12, 22, 12, 22));
        startButton.addActionListener(e -> togglePlay());

        ViewLayout.WrapRow row = new ViewLayout.WrapRow(StudioTheme.BG, 24, 16, true);
        row.add(title);
        row.add(StudioComponents.keyButton(controller));
        row.add(nextBlock);
        ViewLayout.WrapRow transport = new ViewLayout.WrapRow(StudioTheme.BG, 14, 8, true);
        transport.add(ChordViews.stacked(bpmLabel, bpmSlider, 0));
        transport.add(accelerate);
        transport.add(startButton);
        row.push(transport);
        stage.add(row, 22);

        editor = new ProgressionEditor(controller, dock, this::useEdited, this::closeEditor);

        seenCustom = controller.getCustomMetroChords();
        if (seenCustom.isEmpty()) {
            loadPreset(CurriculumCatalog.progressions().get(0));
        } else {
            loadCustom();
        }
        add(stage, BorderLayout.CENTER);
        render();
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
        // Aulas and Compor leave their chords in the shared custom progression.
        List<SavedChordEntry> saved = controller.getCustomMetroChords();
        if (!saved.isEmpty() && !saved.equals(seenCustom)) {
            loadCustom();
        }
        render();
    }

    @Override
    public void onModeHidden() {
        stop();
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (repeat || isEditing()) {
            return false;
        }
        switch (keyCode) {
            case KeyEvent.VK_SPACE -> togglePlay();
            case KeyEvent.VK_LEFT -> pickBar(Math.floorMod(bar - 1, bars.size()));
            case KeyEvent.VK_RIGHT -> pickBar((bar + 1) % bars.size());
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Loads the progression another screen has just stored, with the tempo and meter chosen there. */
    public void loadSentProgression() {
        stop();
        closeEditor();
        loadCustom();
        bpm = clampBpm(controller.getReharmBpm());
        int beats = controller.getReharmBeats();
        beatsPerBar = beats == 2 || beats == 3 ? beats : 4;
        render();
    }

    // --- Progression ---

    private void chooseProgression(String id) {
        stop();
        closeEditor();
        if (CUSTOM_ID.equals(id)) {
            if (controller.getCustomMetroChords().isEmpty()) {
                // Nothing saved yet: start from the chords on screen.
                progressionId = CUSTOM_ID;
            } else {
                loadCustom();
            }
        } else {
            CurriculumCatalog.progressions().stream().filter(p -> p.id().equals(id)).findFirst().ifPresent(this::loadPreset);
        }
        render();
    }

    private void loadPreset(Progression p) {
        progressionId = p.id();
        bars.clear();
        for (ProgChord c : p.chords()) {
            bars.add(new ChordSlot(c.degreeOffset(), c.quality()));
        }
        bpm = clampBpm(p.bpm());
        bar = 0;
    }

    private void loadCustom() {
        seenCustom = controller.getCustomMetroChords();
        progressionId = CUSTOM_ID;
        bars.clear();
        for (SavedChordEntry e : seenCustom) {
            bars.add(ChordSlot.of(e));
        }
        if (bars.isEmpty()) {
            loadPreset(CurriculumCatalog.progressions().get(0));
        }
        bar = 0;
    }

    private void openEditor() {
        if (isEditing()) {
            closeEditor();
            return;
        }
        stop();
        editor.open(bars, bar);
        swap(stage, editor);
    }

    private void closeEditor() {
        if (isEditing()) {
            swap(editor, stage);
            render();
        }
    }

    private boolean isEditing() {
        return editor.getParent() == this;
    }

    private void swap(JComponent from, JComponent to) {
        remove(from);
        add(to, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    private void useEdited(List<ChordSlot> edited, int selected) {
        bars.clear();
        bars.addAll(edited);
        bar = selected;
        progressionId = CUSTOM_ID;
        seenCustom = bars.stream().map(ChordSlot::toEntry).toList();
        controller.setCustomMetroChords(seenCustom);
        render();
    }

    // --- Playback ---

    private void togglePlay() {
        if (playing) {
            stop();
        } else {
            start();
        }
    }

    private void start() {
        closeEditor();
        playing = true;
        countingIn = countInOn;
        beat = 0;
        loops = 0;
        barStart = clock.getAsLong();
        soundBeat();
        render();
        timer.start();
    }

    private void stop() {
        timer.stop();
        if (playing) {
            playing = false;
            countingIn = false;
            beat = 0;
            render();
        }
    }

    boolean isPlaying() {
        return playing;
    }

    boolean isTimerRunning() {
        return timer.isRunning();
    }

    /** Moves the playback to where the clock is. Runs on every timer tick. */
    void tick() {
        if (!playing) {
            return;
        }
        long beatNs = 60_000_000_000L / bpm;
        long elapsed = clock.getAsLong() - barStart;
        if (elapsed >= beatNs * beatsPerBar) {
            // After a long pause of the event queue, go on from here instead of rushing through bars.
            barStart = elapsed < 2 * beatNs * beatsPerBar ? barStart + beatNs * beatsPerBar : clock.getAsLong();
            beat = 0;
            if (countingIn) {
                countingIn = false;
            } else {
                nextBar();
            }
        } else if (elapsed / beatNs != beat) {
            beat = (int) (elapsed / beatNs);
        } else {
            return;
        }
        soundBeat();
        render();
    }

    private void nextBar() {
        bar = (bar + 1) % bars.size();
        if (bar == 0) {
            loops++;
            if (accelerating && loops % LOOPS_PER_STEP == 0) {
                bpm = clampBpm(bpm + BPM_STEP);
            }
        }
    }

    private void soundBeat() {
        if (clickOn) {
            controller.playClick(beat == 0);
        }
        if (beat == 0 && !countingIn && chordOn) {
            double seconds = 60.0 / bpm * beatsPerBar;
            controller.playChordMidis(bars.get(bar).voice(controller).midiNotes(), Math.max(0.5, seconds * 0.92),
                    controller.isArpeggio());
        }
    }

    private void pickBar(int index) {
        bar = index;
        beat = 0;
        countingIn = false;
        barStart = clock.getAsLong();
        if (playing) {
            soundBeat();
        } else {
            controller.playChord(bars.get(bar).voice(controller));
        }
        render();
    }

    private void setBpm(int value) {
        if (value == bpm) {
            return;
        }
        if (playing) {
            // Keep the place inside the bar when the beats change length.
            long now = clock.getAsLong();
            barStart = now - Math.round((now - barStart) * (double) bpm / value);
        }
        bpm = value;
        render();
    }

    int bpm() {
        return bpm;
    }

    private static int clampBpm(int value) {
        return Math.max(MIN_BPM, Math.min(MAX_BPM, value));
    }

    // --- Drawing ---

    private void render() {
        bar = Math.max(0, Math.min(bars.size() - 1, bar));
        progression.setSelectedIndex(choices.stream().map(Choice::id).toList().indexOf(progressionId));
        if (isEditing()) {
            editor.refresh();
            return;
        }
        VoicedChord now = bars.get(bar).voice(controller);
        VoicedChord next = bars.get((bar + 1) % bars.size()).voice(controller);
        strip.setBars(bars.stream().map(b -> b.symbol(controller)).toList(), Collections.nCopies(bars.size(), beatsPerBar));
        strip.setActive(bar, countingIn ? 0 : beat + 1);
        title.setText(now.symbol());
        nextBlock.setVisible(bars.size() > 1 || countingIn);
        nextCaption.setText(countingIn ? "Contagem, " + (beat + 1) + " de " + beatsPerBar : "Depois, no contorno das teclas");
        nextSymbol.setText(next.symbol());
        bpmLabel.setText(bpm + " BPM");
        bpmSlider.setValue(bpm);
        accelerate.setText(accelerating ? "Acelerando: +5 a cada 2 voltas" : "Acelerar aos poucos");
        ChordViews.setSelected(accelerate, accelerating);
        startButton.setText(playing ? "Pausar" : "Começar");

        Set<Integer> ghosts = new HashSet<>();
        if (bars.size() > 1) {
            for (int midi : next.midiNotes()) {
                ghosts.add(midi);
            }
        }
        dock.showMarks(now.tones().stream().map(Mark::of).toList(), ghosts);
        stage.revalidate();
        stage.repaint();
    }

    private JPanel optionsPanel() {
        ViewLayout.Column body = ChordViews.popoverBody();
        body.add(ChordViews.caption("Compasso"), 0);
        int active = beatsPerBar == 4 ? 0 : beatsPerBar == 3 ? 1 : 2;
        body.add(StudioComponents.segmentedGroup(List.of("4/4", "3/4", "2/4"), active, i -> {
            beatsPerBar = METERS[i];
            beat = 0;
            barStart = clock.getAsLong();
            render();
        }), 6);
        body.add(toggle("Clique do metrônomo", clickOn, on -> clickOn = on), 10);
        body.add(toggle("Tocar os acordes", chordOn, on -> chordOn = on), 0);
        body.add(toggle("Contar um compasso antes de começar", countInOn, on -> countInOn = on), 0);
        return body;
    }

    private static JCheckBox toggle(String text, boolean on, Consumer<Boolean> onChange) {
        JCheckBox box = new JCheckBox(text, on);
        box.setFont(StudioTheme.FONT_UI);
        box.setForeground(StudioTheme.FG);
        box.setBackground(StudioTheme.CARD);
        box.setIconTextGap(10);
        box.setPreferredSize(new Dimension(box.getPreferredSize().width, StudioTheme.CONTROL_HEIGHT));
        box.addActionListener(e -> onChange.accept(box.isSelected()));
        return box;
    }
}
