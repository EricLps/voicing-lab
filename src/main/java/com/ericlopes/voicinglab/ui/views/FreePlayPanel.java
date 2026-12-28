package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.ChordDetector;
import com.ericlopes.voicinglab.theory.ChordDetector.DetectedChord;
import com.ericlopes.voicinglab.theory.ChordDetector.NextSuggestion;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.PianoDockPanel.MarkState;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioComponents.RoundedButton;
import com.ericlopes.voicinglab.ui.StudioTheme;
import com.ericlopes.voicinglab.ui.views.ChordViews.ChordTitle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Livre: play anything and read the name of the chord, what it feels like and three ways to go on.
 */
@SuppressWarnings("serial")
public final class FreePlayPanel extends JPanel implements ModeView {

    private final AppController controller;
    private final PianoDockPanel dock;

    private final JLabel lead;
    private final ChordTitle title;
    private final JLabel prompt;
    private final JLabel meaning;
    private final JButton release;
    private final JButton listen;
    private final JButton example;
    private final JButton sustain;
    private final JLabel nextTitle;
    private final List<NextRow> nextRows = new ArrayList<>();

    /** Keys under the fingers right now. */
    private final TreeSet<Integer> held = new TreeSet<>();
    /** Notes on screen. They stay after the keys are released, so there is time to read and to click. */
    private final TreeSet<Integer> shown = new TreeSet<>();
    /** {@code null} until the player chooses. */
    private Boolean sustainChoice;

    public FreePlayPanel(AppController controller, PianoDockPanel dock) {
        super(new BorderLayout());
        this.controller = Objects.requireNonNull(controller, "controller");
        this.dock = Objects.requireNonNull(dock, "dock");
        setBackground(StudioTheme.BG);

        ViewLayout.Column left = new ViewLayout.Column(StudioTheme.BG);
        lead = StudioComponents.plainLabel("", StudioTheme.FONT_UI, StudioTheme.MUTED);
        lead.setPreferredSize(new Dimension(300, 22));
        title = new ChordTitle(104);
        prompt = StudioComponents.plainLabel("", StudioTheme.FONT_DISPLAY, StudioTheme.FG);
        meaning = StudioComponents.plainLabel("", StudioTheme.FONT_UI.deriveFont(17f), StudioTheme.FG);
        left.add(lead, 0);
        left.add(prompt, 2);
        left.add(title, 0);
        left.add(meaning, 10);

        release = StudioComponents.studioButton("Soltar todas as notas", null);
        release.addActionListener(e -> showNotes(Set.of()));
        listen = StudioComponents.studioButton("Ouvir", null);
        listen.addActionListener(e -> controller.playChordMidis(
                shown.stream().mapToInt(Integer::intValue).toArray(), 1.85, controller.isArpeggio()));
        example = StudioComponents.studioButton("Ver um exemplo", null);
        example.addActionListener(e -> go(new ChordSlot(2, ChordQuality.M11).voice(controller)));
        sustain = new ChordViews.OptionButton("Sustain", true);
        sustain.setToolTipText("Ligado, cada tecla fica até ser tocada de novo. Desligado, vale o acorde que está na mão.");
        sustain.addActionListener(e -> {
            sustainChoice = !isSustained();
            render();
        });
        ViewLayout.WrapRow actions = new ViewLayout.WrapRow(8, 8);
        actions.add(example);
        actions.add(listen);
        actions.add(release);
        actions.add(sustain);
        left.add(actions, 16);

        ViewLayout.Column right = new ViewLayout.Column(StudioTheme.BG);
        nextTitle = ChordViews.heading("");
        right.add(nextTitle, 0);
        for (int i = 0; i < 3; i++) {
            NextRow row = new NextRow();
            nextRows.add(row);
            right.add(row, i == 0 ? 8 : 0);
        }

        TwoColumns columns = new TwoColumns(left, right);
        columns.setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));
        add(columns, BorderLayout.CENTER);
        render();
    }

    // --- ModeView ---

    @Override
    public JComponent getHeaderSubComponent() {
        return null;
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
        // Releases that happen on another screen never arrive here.
        held.clear();
    }

    @Override
    public void onMidiNoteOn(int midi, int velocity) {
        if (midi < 0 || midi > 127) {
            return;
        }
        held.add(midi);
        if (isSustained()) {
            if (!shown.remove(midi)) {
                shown.add(midi);
            }
        } else {
            shown.clear();
            shown.addAll(held);
        }
        render();
    }

    @Override
    public void onMidiNoteOff(int midi) {
        held.remove(midi);
    }

    /** With a mouse or letters one builds the chord key by key; a MIDI player has the whole hand on it. */
    private boolean isSustained() {
        return sustainChoice != null ? sustainChoice : !controller.isMidiConnected();
    }

    private void go(VoicedChord chord) {
        controller.playChord(chord);
        List<Integer> notes = new ArrayList<>();
        for (int midi : chord.midiNotes()) {
            notes.add(midi);
        }
        showNotes(notes);
    }

    private void showNotes(Collection<Integer> notes) {
        shown.clear();
        shown.addAll(notes);
        render();
    }

    // --- Drawing ---

    private void render() {
        Optional<DetectedChord> detected = ChordDetector.detectInKey(
                shown, controller.getKeyPc(), controller.getAccidentalMode(), controller.getNotationStyle());
        title.setVisible(!shown.isEmpty());
        prompt.setVisible(shown.isEmpty());
        lead.setVisible(!shown.isEmpty());
        listen.setVisible(!shown.isEmpty());
        release.setVisible(!shown.isEmpty());
        example.setVisible(shown.isEmpty());
        ChordViews.setSelected(sustain, isSustained());

        List<NextSuggestion> next;
        if (detected.isPresent()) {
            DetectedChord chord = detected.get();
            lead.setText(chord.exact() ? "Você está tocando" : "Parece com");
            title.setText(chord.symbol());
            title.setToolTipText(chord.formula());
            meaning.setText(chord.vibe());
            next = chord.suggestions();
            nextTitle.setText("Para onde ir agora");
        } else {
            if (shown.isEmpty()) {
                prompt.setText("Toque duas notas ou mais");
                meaning.setText("Vale MIDI, letras do PC ou clique nas teclas.");
            } else {
                lead.setText("Falta mais uma nota");
                title.setText(spell(shown.first()));
                title.setToolTipText(null);
                meaning.setText("Um acorde começa com duas notas diferentes.");
            }
            next = starters();
            nextTitle.setText("Para começar");
        }
        for (int i = 0; i < nextRows.size(); i++) {
            nextRows.get(i).show(next.get(i));
        }
        dock.showMarks(shown.stream().map(midi -> markFor(midi, detected.orElse(null))).toList(), Set.of());
        revalidate();
        repaint();
    }

    private List<NextSuggestion> starters() {
        return List.of(
                new NextSuggestion("casa, com brilho", new ChordSlot(0, ChordQuality.MAJ9).voice(controller)),
                new NextSuggestion("abertura", new ChordSlot(5, ChordQuality.MAJ7_SHARP11).voice(controller)),
                new NextSuggestion("suspense suave", new ChordSlot(7, ChordQuality.SUS9).voice(controller))
        );
    }

    private String spell(int midi) {
        return NoteName.rootInKey(controller.getKeyPc(), NoteName.wrapPc(midi), controller.getAccidentalMode());
    }

    private Mark markFor(int midi, DetectedChord chord) {
        MarkState hand = midi < PianoDockPanel.HAND_SPLIT ? MarkState.LEFT : MarkState.RIGHT;
        if (chord != null) {
            int offset = NoteName.wrapPc(midi - NoteName.parseNotePc(chord.rootName()));
            if ((chord.quality().pcMask() & 1 << offset) != 0) {
                String degree = chord.quality().labelForOffset(offset);
                return new Mark(midi, degree, NoteName.spellDegree(chord.rootName(), degree, NoteName.wrapPc(midi)), hand);
            }
        }
        return new Mark(midi, null, spell(midi), hand);
    }

    /** Suggested chord: a line of the list that plays and shows it. */
    private final class NextRow extends RoundedButton {
        private final JLabel symbol = StudioComponents.plainLabel("", StudioTheme.FONT_CHORD_MD.deriveFont(24f), StudioTheme.FG);
        private final JLabel why = StudioComponents.plainLabel("", StudioTheme.FONT_UI, StudioTheme.MUTED);
        private VoicedChord chord;

        private NextRow() {
            setLayout(new BorderLayout(16, 0));
            setFilled(false);
            setBackground(StudioTheme.ACCENT);
            setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 2));
            setPreferredSize(new Dimension(300, 60));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            add(symbol, BorderLayout.CENTER);
            add(why, BorderLayout.EAST);
            addActionListener(e -> go(chord));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    setFilled(true);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    setFilled(false);
                }
            });
        }

        private void show(NextSuggestion next) {
            chord = next.chord();
            symbol.setText(chord.symbol());
            why.setText(next.why());
            getAccessibleContext().setAccessibleName(chord.symbol() + ", " + next.why());
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.setColor(StudioTheme.BORDER);
            g.fillRect(0, 0, getWidth(), 1);
        }
    }

    /** Subject at the left, ideas at the right. */
    private static final class TwoColumns extends JPanel implements ViewLayout.HeightForWidth {
        private static final int GAP = 48;
        private final JComponent left;
        private final JComponent right;

        private TwoColumns(JComponent left, JComponent right) {
            super(null);
            this.left = left;
            this.right = right;
            setBackground(StudioTheme.BG);
            add(left);
            add(right);
        }

        private int leftWidth(int width) {
            return (width - getInsets().left - getInsets().right - GAP) * 56 / 100;
        }

        @Override
        public int heightFor(int width) {
            int inner = width - getInsets().left - getInsets().right - GAP;
            int l = leftWidth(width);
            return getInsets().top + getInsets().bottom
                    + Math.max(ViewLayout.heightOf(left, l), ViewLayout.heightOf(right, inner - l));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(900, heightFor(getWidth() > 0 ? getWidth() : 1240));
        }

        @Override
        public void doLayout() {
            int l = leftWidth(getWidth());
            int x = getInsets().left;
            int y = getInsets().top;
            int h = getHeight() - y - getInsets().bottom;
            left.setBounds(x, y, l, h);
            right.setBounds(x + l + GAP, y, getWidth() - getInsets().right - x - l - GAP, h);
        }
    }
}
