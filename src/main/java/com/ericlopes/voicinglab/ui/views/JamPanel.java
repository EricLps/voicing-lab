package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.ProgChord;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.Progression;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioTheme;
import com.ericlopes.voicinglab.ui.views.ChordViews.BarStrip;
import com.ericlopes.voicinglab.ui.views.ChordViews.ChordTitle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Jam: a progression in loop for five minutes. The first two are a warm-up at a steady tempo; then
 * the tempo goes up by itself every two rounds.
 */
@SuppressWarnings("serial")
public final class JamPanel extends JPanel implements ModeView {

    static final int TOTAL_SECONDS = 300;
    static final int PHASE_2_FROM = 180;
    static final int MAX_BPM = 160;
    private static final int BPM_STEP = 5;
    private static final int LOOPS_PER_STEP = 2;

    private final AppController controller;
    private final PianoDockPanel dock;

    private final StudioComponents.Dropdown<Progression> progressions;
    private final BarStrip strip;
    private final StudioComponents.RoundedProgressBar progress;
    private final ChordTitle title;
    private final JLabel nextSymbol;
    private final JLabel phaseLabel;
    private final JLabel clockLabel;
    private final JLabel summary;
    private final JButton phase2Button;
    private final JButton startButton;

    private final Timer beatTimer;
    private final Timer clockTimer;

    private Progression progression = CurriculumCatalog.progressions().get(0);
    private int remaining = TOTAL_SECONDS;
    private int bpm;
    private int bar;
    private int beat;
    private int loops;
    private int loopsSinceStep;
    private boolean phase2;
    private boolean running;

    public JamPanel(AppController controller, PianoDockPanel dock) {
        super(new BorderLayout());
        this.controller = Objects.requireNonNull(controller, "controller");
        this.dock = Objects.requireNonNull(dock, "dock");
        setBackground(StudioTheme.BG);
        bpm = progression.bpm();
        beatTimer = new Timer(beatDelayMs(), e -> nextBeat());
        clockTimer = new Timer(1000, e -> nextSecond());

        progressions = StudioComponents.dropdown(CurriculumCatalog.progressions(), 0, Progression::name, p -> {
            progression = p;
            reset();
        }).setDetail(p -> p.style() + ", " + p.bpm() + " BPM");
        progressions.setToolTipText("Escolher a progressão");

        ViewLayout.Column stage = new ViewLayout.Column(StudioTheme.BG);
        stage.setBorder(BorderFactory.createEmptyBorder(8, 20, 12, 20));
        strip = new BarStrip(this::pickBar);
        stage.add(strip, 0);
        progress = new StudioComponents.RoundedProgressBar(TOTAL_SECONDS);
        progress.setColors(StudioTheme.BORDER, StudioTheme.PRIMARY);
        progress.setPreferredSize(new Dimension(200, 4));
        stage.add(progress, 10);

        title = new ChordTitle(92);
        nextSymbol = StudioComponents.plainLabel("", StudioTheme.FONT_DISPLAY, StudioTheme.FG);
        phaseLabel = ChordViews.caption("");
        clockLabel = StudioComponents.plainLabel("", StudioTheme.FONT_DISPLAY, StudioTheme.FG);
        phase2Button = StudioComponents.studioButton("Pular aquecimento", null);
        phase2Button.setToolTipText("Vai direto para a fase em que o andamento sobe");
        phase2Button.addActionListener(e -> startPhase2());
        JButton again = StudioComponents.studioButton("Recomeçar", null);
        again.addActionListener(e -> reset());
        startButton = StudioComponents.primaryButton("Iniciar", null);
        startButton.setBorder(BorderFactory.createEmptyBorder(12, 22, 12, 22));
        startButton.addActionListener(e -> toggle());

        ViewLayout.WrapRow row = new ViewLayout.WrapRow(StudioTheme.BG, 24, 16, true);
        row.add(title);
        row.add(StudioComponents.keyButton(controller));
        row.add(ChordViews.stacked(ChordViews.caption("Depois, no contorno das teclas"), nextSymbol, 0));
        ViewLayout.WrapRow transport = new ViewLayout.WrapRow(StudioTheme.BG, 12, 8, true);
        transport.add(ChordViews.stacked(phaseLabel, clockLabel, 0));
        transport.add(phase2Button);
        transport.add(again);
        transport.add(startButton);
        row.push(transport);
        stage.add(row, 18);

        summary = ChordViews.caption("");
        stage.add(summary, 14);
        add(stage, BorderLayout.CENTER);
        render();
    }

    // --- ModeView ---

    @Override
    public JComponent getHeaderSubComponent() {
        return progressions;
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
        pause();
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (keyCode != KeyEvent.VK_SPACE || repeat) {
            return false;
        }
        toggle();
        return true;
    }

    // --- Session ---

    private void toggle() {
        if (running) {
            pause();
            return;
        }
        if (remaining == 0) {
            reset();
        }
        running = true;
        beat = 0;
        soundBeat();
        beatTimer.setDelay(beatDelayMs());
        beatTimer.setInitialDelay(beatDelayMs());
        beatTimer.start();
        clockTimer.start();
        render();
    }

    private void pause() {
        beatTimer.stop();
        clockTimer.stop();
        if (running) {
            running = false;
            beat = 0;
            render();
        }
    }

    private void reset() {
        pause();
        remaining = TOTAL_SECONDS;
        bpm = progression.bpm();
        bar = 0;
        beat = 0;
        loops = 0;
        loopsSinceStep = 0;
        phase2 = false;
        render();
    }

    private void startPhase2() {
        phase2 = true;
        loopsSinceStep = 0;
        remaining = Math.min(remaining, PHASE_2_FROM);
        render();
    }

    /** One second of the session. */
    void nextSecond() {
        remaining = Math.max(0, remaining - 1);
        if (!phase2 && remaining <= PHASE_2_FROM) {
            startPhase2();
        }
        if (remaining == 0) {
            pause();
            controller.playSuccessChime();
            controller.setCompletedWorkouts(controller.getCompletedWorkouts() + 1);
            controller.showToast("Jam completa. Descanse as mãos.");
        }
        render();
    }

    void nextBeat() {
        beat++;
        if (beat >= progression.chords().get(bar).beats()) {
            beat = 0;
            bar = (bar + 1) % progression.chords().size();
            if (bar == 0) {
                nextLoop();
            }
        }
        soundBeat();
        render();
    }

    private void nextLoop() {
        loops++;
        if (phase2 && ++loopsSinceStep >= LOOPS_PER_STEP) {
            loopsSinceStep = 0;
            bpm = Math.min(MAX_BPM, bpm + BPM_STEP);
            beatTimer.setDelay(beatDelayMs());
        }
    }

    private void soundBeat() {
        controller.playClick(beat == 0);
        if (beat == 0) {
            controller.playChordMidis(chordAt(bar).midiNotes(), Math.max(0.5, beatDelayMs() * 3.2 / 1000.0),
                    controller.isArpeggio());
        }
    }

    private void pickBar(int index) {
        bar = index;
        beat = 0;
        if (running) {
            soundBeat();
            beatTimer.restart();
        } else {
            controller.playChord(chordAt(bar));
        }
        render();
    }

    private int beatDelayMs() {
        return Math.round(60_000f / bpm);
    }

    boolean isTimerRunning() {
        return beatTimer.isRunning() || clockTimer.isRunning();
    }

    int bpm() {
        return bpm;
    }

    // --- Drawing ---

    private VoicedChord chordAt(int index) {
        ProgChord c = progression.chords().get(index);
        return new ChordSlot(c.degreeOffset(), c.quality()).voice(controller);
    }

    private void render() {
        List<ProgChord> chords = progression.chords();
        VoicedChord now = chordAt(bar);
        VoicedChord next = chordAt((bar + 1) % chords.size());
        strip.setBars(chords.stream().map(c -> new ChordSlot(c.degreeOffset(), c.quality()).symbol(controller)).toList(),
                chords.stream().map(ProgChord::beats).toList());
        strip.setActive(bar, beat + 1);
        progress.setValue(TOTAL_SECONDS - remaining);
        title.setText(now.symbol());
        nextSymbol.setText(next.symbol());
        phaseLabel.setText(phase2 ? "Subindo, " + bpm + " BPM" : "Aquecimento, " + bpm + " BPM");
        clockLabel.setText(String.format(Locale.ROOT, "%d:%02d", remaining / 60, remaining % 60));
        phase2Button.setVisible(!phase2);
        startButton.setText(running ? "Pausar" : "Iniciar");
        int done = controller.getCompletedWorkouts();
        summary.setText((loops == 1 ? "1 volta" : loops + " voltas") + " nesta jam, "
                + (done == 1 ? "1 jam completa" : done + " jams completas") + " até hoje");

        Set<Integer> ghosts = new HashSet<>();
        for (int midi : next.midiNotes()) {
            ghosts.add(midi);
        }
        dock.showMarks(now.tones().stream().map(Mark::of).toList(), ghosts);
        revalidate();
        repaint();
    }
}
