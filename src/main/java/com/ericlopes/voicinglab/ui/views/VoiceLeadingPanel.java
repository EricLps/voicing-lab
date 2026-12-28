package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.ChordTone;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.VlPair;
import com.ericlopes.voicinglab.theory.VoiceLeadingEngine;
import com.ericlopes.voicinglab.theory.VoiceLeadingEngine.VoiceLeadingResult;
import com.ericlopes.voicinglab.theory.VoiceLeadingEngine.VoiceLink;
import com.ericlopes.voicinglab.theory.VoicedChord;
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
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.CubicCurve2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Condução: two chords and the path of each voice between them, drawn right above the piano so that
 * every line starts and ends over its key. A thick line is a note that stays.
 */
@SuppressWarnings("serial")
public final class VoiceLeadingPanel extends JPanel implements ModeView {

    private static final int MIN_BPM = 50;
    private static final int MAX_BPM = 130;

    /** What the timer is doing. */
    private enum Playback {
        IDLE, PASSAGE, LOOP
    }

    private final AppController controller;
    private final PianoDockPanel pianoDock;
    private final List<VlPair> pairs = CurriculumCatalog.vlPairs();

    private final StudioComponents.Dropdown<VlPair> pairDropdown;
    private final JLabel summary = StudyKit.label("", StudioTheme.FONT_UI.deriveFont(15f), StudioTheme.MUTED);
    private final RoundedButton firstButton;
    private final RoundedButton secondButton;
    private final JButton passageButton;
    private final MovementDrawing drawing = new MovementDrawing();
    private final Timer timer;

    private int pairIndex;
    private int bpm = 76;
    private boolean broken;
    private boolean repeat;
    private Playback playback = Playback.IDLE;
    private boolean showingSecond;
    /** Next note of the current chord when the chords are broken. */
    private int noteIndex;
    private VoiceLeadingResult result;

    public VoiceLeadingPanel(AppController controller, PianoDockPanel pianoDock) {
        super(new BorderLayout());
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");
        setBackground(StudioTheme.BG);
        result = build(pairs.getFirst());

        pairDropdown = StudioComponents.dropdown(pairs, 0, this::nameOf, p -> openPair(pairs.indexOf(p)))
                .setDetail(VlPair::tag);
        pairDropdown.setFace(this::titleOf);
        pairDropdown.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 14));
        pairDropdown.setToolTipText("Escolher a passagem");
        firstButton = StudyKit.sized(StudyKit.outlineButton("Primeiro", null), 44, 16);
        firstButton.addActionListener(e -> hear(false));
        secondButton = StudyKit.sized(StudyKit.outlineButton("Segundo", null), 44, 16);
        secondButton.addActionListener(e -> hear(true));
        passageButton = StudyKit.sized(StudioComponents.primaryButton("Ouvir passagem", null), 44, 20);
        passageButton.setToolTipText("Ouvir os dois acordes em sequência (Espaço)");
        passageButton.addActionListener(e -> togglePassage());
        RoundedButton optionsButton = StudyKit.iconButton(
                StudioIcons.vary(StudioTheme.FG), "Andamento, repetição e dedilhado", 44);
        optionsButton.addActionListener(e ->
                StudioPopover.toggle(optionsButton, optionsPanel(), StudioPopover.Align.RIGHT, null));

        StudyKit.Column top = new StudyKit.Column()
                .row(new StudyKit.Line(8)
                        .left(pairDropdown, StudioComponents.keyButton(controller))
                        .right(firstButton, secondButton, passageButton, optionsButton), 0)
                .row(summary, 8);
        top.setBorder(BorderFactory.createEmptyBorder(12, StudyKit.SIDE, 8, StudyKit.SIDE));
        add(new StudyKit.Column().row(top, 0).fill(drawing, 0), BorderLayout.CENTER);

        timer = new Timer(1000, e -> advance());
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                pairDropdown.setSelectedIndex(pairIndex);
            }
        });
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
        pianoDock.setStageVisible(false);
        refresh();
    }

    @Override
    public void onModeHidden() {
        stop();
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (repeat) {
            return false;
        }
        switch (keyCode) {
            case KeyEvent.VK_SPACE -> togglePassage();
            case KeyEvent.VK_LEFT -> hear(false);
            case KeyEvent.VK_RIGHT -> hear(true);
            default -> {
                return false;
            }
        }
        return true;
    }

    // --- Actions ---

    private void openPair(int index) {
        stop();
        pairIndex = index;
        showingSecond = false;
        refresh();
    }

    private void hear(boolean second) {
        stop();
        showingSecond = second;
        controller.playChord(currentChord());
        refresh();
    }

    private void togglePassage() {
        if (playback != Playback.IDLE) {
            stop();
            return;
        }
        playback = repeat ? Playback.LOOP : Playback.PASSAGE;
        showingSecond = false;
        noteIndex = 0;
        passageButton.setText("Parar");
        sound();
        timer.setInitialDelay(stepDelay());
        timer.setDelay(stepDelay());
        timer.restart();
    }

    private void advance() {
        if (broken && ++noteIndex < currentChord().tones().size()) {
            sound();
            return;
        }
        noteIndex = 0;
        if (playback == Playback.PASSAGE && showingSecond) {
            stop();
            return;
        }
        showingSecond = !showingSecond;
        sound();
        if (playback == Playback.PASSAGE && !broken) {
            stop();
        }
    }

    private void sound() {
        VoicedChord chord = currentChord();
        double seconds = stepDelay() / 1000.0;
        if (broken) {
            controller.playNote(chord.tones().get(noteIndex).midi(), Math.max(0.5, seconds * 2));
        } else {
            controller.playChordMidis(chord.midiNotes(), Math.max(1.0, seconds), controller.isArpeggio());
        }
        refresh();
    }

    private void stop() {
        timer.stop();
        playback = Playback.IDLE;
        noteIndex = 0;
        passageButton.setText("Ouvir passagem");
        refresh();
    }

    boolean isPlaying() {
        return timer.isRunning();
    }

    private int stepDelay() {
        int beat = 60_000 / bpm;
        return broken ? Math.max(190, beat / 2) : beat * 2;
    }

    // --- Rendering ---

    @Override
    public void refresh() {
        result = build(pairs.get(pairIndex));
        pairDropdown.setSelectedIndex(pairIndex);
        int distance = 0;
        int kept = 0;
        for (VoiceLink link : result.links()) {
            distance += Math.abs(link.semitoneDelta());
            kept += link.semitoneDelta() == 0 ? 1 : 0;
        }
        summary.setText(StudyKit.count(distance, "semitom", "semitons") + " no total, "
                + (kept == 0 ? "nenhuma nota fica" : StudyKit.count(kept, "nota fica", "notas ficam")) + " no lugar");
        summary.setToolTipText(pairs.get(pairIndex).desc());
        firstButton.setOutlineColor(showingSecond ? StudioTheme.BORDER : StudioTheme.FG);
        secondButton.setOutlineColor(showingSecond ? StudioTheme.FG : StudioTheme.BORDER);
        firstButton.getAccessibleContext().setAccessibleDescription(showingSecond ? null : "no teclado");
        secondButton.getAccessibleContext().setAccessibleDescription(showingSecond ? "no teclado" : null);

        List<Mark> marks = currentChord().tones().stream().map(Mark::of).toList();
        Set<Integer> other = new HashSet<>();
        for (int midi : (showingSecond ? result.chordA() : result.chordB()).midiNotes()) {
            other.add(midi);
        }
        pianoDock.showMarks(marks, other);
        drawing.describe();
        revalidate();
        repaint();
    }

    private VoicedChord currentChord() {
        return showingSecond ? result.chordB() : result.chordA();
    }

    private VoiceLeadingResult build(VlPair pair) {
        return VoiceLeadingEngine.buildPair(
                pair, controller.getKeyPc(), controller.getAccidentalMode(), controller.getNotationStyle());
    }

    private String nameOf(VlPair pair) {
        VoiceLeadingResult r = build(pair);
        return r.chordA().symbol() + " para " + r.chordB().symbol();
    }

    private Icon titleOf(VlPair pair) {
        VoiceLeadingResult r = build(pair);
        int size = Math.max(28, Math.min(42, Math.round(StudyKit.viewportWidth(this) * 0.033f)));
        Font strong = StudioTheme.FONT_DISPLAY.deriveFont((float) size);
        return new StudyKit.RichText()
                .add(r.chordA().symbol(), strong, StudioTheme.FG)
                .add(" para ", StudioTheme.FONT_UI.deriveFont((float) size), StudioTheme.MUTED)
                .add(r.chordB().symbol(), strong, StudioTheme.FG)
                .chevron(11);
    }

    private JComponent optionsPanel() {
        StudyKit.Column panel = new StudyKit.Column() {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(290, heightFor(290));
            }
        };
        panel.setBackground(StudioTheme.CARD);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));
        JLabel tempo = StudyKit.label(bpm + " BPM", StudioTheme.FONT_UI_BOLD, StudioTheme.FG);
        JSlider slider = new JSlider(MIN_BPM, MAX_BPM, bpm);
        slider.getAccessibleContext().setAccessibleName("Andamento");
        slider.addChangeListener(e -> {
            bpm = slider.getValue();
            tempo.setText(bpm + " BPM");
            timer.setDelay(stepDelay());
        });
        StudyKit.Chips[] chips = new StudyKit.Chips[2];
        chips[0] = new StudyKit.Chips(List.of("Uma vez", "Repetir"), repeat ? 1 : 0, true, i -> {
            chips[0].setChosen(i);
            repeat = i == 1;
            stop();
        });
        chips[1] = new StudyKit.Chips(List.of("Acorde inteiro", "Nota por nota"), broken ? 1 : 0, true, i -> {
            chips[1].setChosen(i);
            broken = i == 1;
            stop();
        });
        chips[0].setBackground(StudioTheme.CARD);
        chips[1].setBackground(StudioTheme.CARD);
        return panel.row(tempo, 0).row(slider, 2).row(chips[0], 10).row(chips[1], 4);
    }

    // --- Drawing ---

    /** First chord on top, second one below, and one curve per voice. */
    private final class MovementDrawing extends JPanel {
        private static final int MAX_HEIGHT = 270;
        private static final int NAME_HEIGHT = 38;
        private static final BasicStroke MOVES = new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        private static final BasicStroke STAYS = new BasicStroke(6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND);

        private MovementDrawing() {
            setOpaque(false);
            setMinimumSize(new Dimension(0, 190));
        }

        private void describe() {
            StringBuilder sb = new StringBuilder();
            for (VoiceLink link : result.links()) {
                ChordTone a = result.chordA().tones().get(link.indexA());
                ChordTone b = result.chordB().tones().get(link.indexB());
                sb.append(sb.isEmpty() ? "" : ", ").append(a.name())
                        .append(link.semitoneDelta() == 0 ? " fica" : " vai para " + b.name());
            }
            getAccessibleContext().setAccessibleName("Movimento das vozes");
            getAccessibleContext().setAccessibleDescription(sb.toString());
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int height = Math.min(MAX_HEIGHT, getHeight());
                int top = getHeight() - height;
                int from = top + NAME_HEIGHT + 6;
                int to = getHeight() - NAME_HEIGHT - 8;

                List<Object[]> tags = new ArrayList<>();
                for (VoiceLink link : result.links()) {
                    ChordTone a = result.chordA().tones().get(link.indexA());
                    ChordTone b = result.chordB().tones().get(link.indexB());
                    int x1 = StudyKit.keyX(pianoDock, this, a.midi());
                    int x2 = StudyKit.keyX(pianoDock, this, b.midi());
                    double middle = (from + to) / 2.0;
                    CubicCurve2D curve = new CubicCurve2D.Double(x1, from, x1, middle, x2, middle, x2, to);
                    g2.setColor(StudioTheme.colorForHand(a.hand()));
                    g2.setStroke(link.semitoneDelta() == 0 ? STAYS : MOVES);
                    g2.draw(curve);
                    tags.add(new Object[]{curve, tagOf(link.semitoneDelta())});
                }
                paintTags(g2, tags);
                for (ChordTone tone : result.chordA().tones()) {
                    paintName(g2, tone, top, !showingSecond);
                }
                for (ChordTone tone : result.chordB().tones()) {
                    paintName(g2, tone, to + 5, showingSecond);
                }
            } finally {
                g2.dispose();
            }
        }

        private static String tagOf(int semitones) {
            return semitones == 0 ? "fica" : (semitones > 0 ? "+" : "\u2212") + Math.abs(semitones);
        }

        /** Each number sits on its own curve, moved along it until it touches no other number. */
        private void paintTags(Graphics2D g2, List<Object[]> tags) {
            g2.setFont(StudioTheme.FONT_UI_BOLD.deriveFont(13f));
            FontMetrics fm = g2.getFontMetrics();
            List<Rectangle> placed = new ArrayList<>();
            for (Object[] tag : tags) {
                CubicCurve2D curve = (CubicCurve2D) tag[0];
                String text = (String) tag[1];
                int w = fm.stringWidth(text) + 10;
                Rectangle box = null;
                for (double t : new double[]{0.5, 0.36, 0.64, 0.26, 0.74, 0.18, 0.82}) {
                    double x = at(t, curve.getX1(), curve.getCtrlX1(), curve.getCtrlX2(), curve.getX2());
                    double y = at(t, curve.getY1(), curve.getCtrlY1(), curve.getCtrlY2(), curve.getY2());
                    Rectangle candidate = new Rectangle((int) Math.round(x) - w / 2, (int) Math.round(y) - 9, w, 18);
                    if (box == null || placed.stream().anyMatch(box::intersects)) {
                        box = candidate;
                    }
                }
                placed.add(box);
                g2.setColor(StudioTheme.BG);
                g2.fillRoundRect(box.x, box.y, box.width, box.height, 8, 8);
                g2.setColor(StudioTheme.FG);
                StudyKit.centred(g2, text, box.x + w / 2, box.y + 14);
            }
        }

        private static double at(double t, double a, double b, double c, double d) {
            double u = 1 - t;
            return u * u * u * a + 3 * u * u * t * b + 3 * u * t * t * c + t * t * t * d;
        }

        private void paintName(Graphics2D g2, ChordTone tone, int y, boolean current) {
            int x = StudyKit.keyX(pianoDock, this, tone.midi());
            Color color = StudioTheme.colorForHand(tone.hand());
            g2.setColor(color);
            g2.setFont(StudioTheme.FONT_UI_BOLD.deriveFont(19f));
            StudyKit.centred(g2, tone.name(), x, y + 17);
            g2.setFont(current ? StudioTheme.FONT_UI_BOLD.deriveFont(13f) : StudioTheme.FONT_UI_SM);
            StudyKit.centred(g2, tone.label(), x, y + 32);
        }
    }
}
