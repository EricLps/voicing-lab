package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ChordTone;
import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.LessonChord;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.LessonModule;
import com.ericlopes.voicinglab.theory.HarmonicFunction;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.VoicingStyle;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.PianoDockPanel.MarkState;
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
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Aulas: ten modules of four chords. Each chord can be heard, compared with its plain triad, opened in
 * five ways and played from memory. Finished modules are persisted.
 */
@SuppressWarnings("serial")
public final class LessonsPanel extends JPanel implements ModeView {

    private static final VoicingStyle[] VOICINGS = VoicingStyle.values();
    /** How long the plain triad stays before the lesson chord answers it. */
    private static final int COMPARE_MS = 1300;

    private final AppController controller;
    private final PianoDockPanel pianoDock;
    private final Consumer<ModeId> navigate;
    private final List<LessonModule> modules = CurriculumCatalog.lessonModules();

    private final StudioComponents.Dropdown<LessonModule> moduleDropdown;
    private final StudyKit.Chips degreeChips;
    private final StudyKit.Chips voicingChips;
    private final JLabel chordLabel = new JLabel();
    private final StudyKit.Paragraph statusText = new StudyKit.Paragraph(StudioTheme.FONT_UI, StudioTheme.MUTED, 1);
    private final StudyKit.Paragraph whyText = new StudyKit.Paragraph(StudioTheme.FONT_UI.deriveFont(19f), StudioTheme.FG, 2);
    private final StudyKit.Paragraph whereText = new StudyKit.Paragraph(StudioTheme.FONT_UI, StudioTheme.MUTED, 1);
    private final RoundedButton memoryButton;
    private final RoundedButton doneButton;
    private final Timer compareTimer;

    private int moduleIndex;
    private int chordIndex;
    private VoicingStyle voicingStyle = VoicingStyle.ABERTO;
    private boolean hidden;
    private boolean showingTriad;
    /** Keys played while the notes are hidden. */
    private final Set<Integer> played = new TreeSet<>();

    public LessonsPanel(AppController controller, PianoDockPanel pianoDock, Consumer<ModeId> navigate) {
        super(new BorderLayout());
        this.controller = Objects.requireNonNull(controller, "controller");
        this.pianoDock = Objects.requireNonNull(pianoDock, "pianoDock");
        this.navigate = navigate;
        setBackground(StudioTheme.BG);

        moduleDropdown = StudioComponents.dropdown(modules, 0, LessonModule::title, m -> openModule(modules.indexOf(m)))
                .setDetail(m -> controller.getCompletedLessons().contains(m.id()) ? "Concluída" : m.diff());
        moduleDropdown.setToolTipText("Escolher aula");
        degreeChips = new StudyKit.Chips(List.of("", "", "", ""), 0, false, this::openChord);
        StudyKit.Line top = new StudyKit.Line(10)
                .left(moduleDropdown, StudioComponents.keyButton(controller))
                .right(degreeChips);

        JButton listen = StudyKit.sized(StudioComponents.primaryButton("Ouvir", null), 44, 24);
        listen.setToolTipText("Ouvir o acorde (Espaço)");
        listen.addActionListener(e -> play());
        RoundedButton compare = StudyKit.iconButton(
                StudioIcons.compare(StudioTheme.FG), "Comparar com a tríade simples", 44);
        compare.addActionListener(e -> compareWithTriad());
        memoryButton = StudyKit.iconButton(StudioIcons.eye(StudioTheme.FG), "Tocar de memória", 44);
        memoryButton.addActionListener(e -> toggleMemory());
        doneButton = StudyKit.iconButton(StudioIcons.check(StudioTheme.FG), "Marcar a aula como concluída", 44);
        doneButton.addActionListener(e -> controller.toggleLessonCompleted(module().id()));
        RoundedButton details = StudyKit.iconButton(StudioIcons.details(StudioTheme.FG), "Como montar e mais", 44);
        details.addActionListener(e ->
                StudioPopover.toggle(details, detailsPanel(), StudioPopover.Align.LEFT, null));

        StudyKit.Column left = new StudyKit.Column()
                .row(chordLabel, 0)
                .row(new StudyKit.Line(8).left(listen, compare, memoryButton, doneButton, details), 18)
                .row(statusText, 14);

        List<String> openings = new ArrayList<>();
        for (VoicingStyle style : VOICINGS) {
            openings.add(style.label());
        }
        voicingChips = new StudyKit.Chips(openings, 0, true, this::openVoicing);
        StudyKit.Column right = new StudyKit.Column()
                .row(whyText, 6)
                .row(whereText, 10)
                .row(voicingChips, 14);

        StudyKit.Column body = new StudyKit.Column()
                .row(top, 0)
                .row(new StudyKit.Halves(left, right, 0.5, 40), 22);
        body.setBorder(BorderFactory.createEmptyBorder(12, StudyKit.SIDE, 12, StudyKit.SIDE));
        add(body, BorderLayout.CENTER);

        compareTimer = new Timer(COMPARE_MS, e -> {
            showingTriad = false;
            refresh();
            play();
        });
        compareTimer.setRepeats(false);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                sizeChord();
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
        refresh();
        moveTo(moduleIndex, chordIndex);
    }

    @Override
    public void onModeHidden() {
        if (compareTimer.isRunning()) {
            compareTimer.stop();
            showingTriad = false;
            refresh();
        }
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (repeat) {
            return false;
        }
        switch (keyCode) {
            case KeyEvent.VK_SPACE -> play();
            case KeyEvent.VK_LEFT -> step(-1);
            case KeyEvent.VK_RIGHT -> step(1);
            // Without Shift these letters are piano keys.
            case KeyEvent.VK_V -> {
                if (shift) {
                    openVoicing((voicingStyle.ordinal() + 1) % VOICINGS.length);
                }
                return shift;
            }
            case KeyEvent.VK_R -> {
                if (shift) {
                    toggleMemory();
                }
                return shift;
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public void onMidiNoteOn(int midi, int velocity) {
        if (!hidden || showingTriad) {
            return;
        }
        VoicedChord chord = lessonChord();
        int pc = NoteName.wrapPc(midi);
        if (toneOf(chord, pc) == null) {
            showStatus(NoteName.format(pc, controller.getAccidentalMode()) + " não faz parte deste acorde.");
            return;
        }
        played.add(midi);
        Set<Integer> found = new TreeSet<>();
        played.forEach(m -> found.add(NoteName.wrapPc(m)));
        Set<Integer> wanted = new TreeSet<>();
        for (int p : chord.pitchClasses()) {
            wanted.add(p);
        }
        if (found.equals(wanted)) {
            hidden = false;
            played.clear();
            refresh();
            showStatus("Certo, " + chord.symbol() + " de memória.");
        } else {
            showNotes(chord);
            showStatus(found.size() + " de " + wanted.size() + " notas certas.");
        }
    }

    // --- Actions ---

    private void openModule(int index) {
        moveTo(index, 0);
        startChord();
        refresh();
    }

    private void openChord(int index) {
        moveTo(moduleIndex, index);
        startChord();
        refresh();
        play();
    }

    private void moveTo(int module, int chord) {
        moduleIndex = module;
        chordIndex = chord;
        controller.setVoicingPosition(modules.get(module).id(), chord);
    }

    /** Follows the saved position, which the home screen also changes. */
    private void restorePosition() {
        for (int i = 0; i < modules.size(); i++) {
            if (modules.get(i).id().equals(controller.getVoicingLesson())) {
                moduleIndex = i;
                chordIndex = Math.max(0, Math.min(controller.getVoicingChord(), modules.get(i).chords().size() - 1));
            }
        }
    }

    private void startChord() {
        cancelCompare();
        played.clear();
    }

    private void step(int delta) {
        int next = chordIndex + delta;
        if (next >= 0 && next < module().chords().size()) {
            openChord(next);
        }
    }

    private void openVoicing(int index) {
        voicingStyle = VOICINGS[index];
        startChord();
        refresh();
        play();
    }

    private void toggleMemory() {
        hidden = !hidden;
        startChord();
        refresh();
    }

    private void play() {
        cancelCompare();
        controller.playChord(lessonChord());
    }

    private void compareWithTriad() {
        showingTriad = true;
        refresh();
        controller.playChord(triad());
        compareTimer.restart();
    }

    private void cancelCompare() {
        compareTimer.stop();
        if (showingTriad) {
            showingTriad = false;
            refresh();
        }
    }

    private void sendToRhythm() {
        List<SavedChordEntry> entries = new ArrayList<>();
        for (LessonChord lc : module().chords()) {
            HarmonicFunction function = CurriculumCatalog.detectHarmonicFunction(lc.degreeOffset(), lc.quality());
            entries.add(new SavedChordEntry(lc.degreeOffset(), lc.quality().key(), voicingStyle.name(), function.name()));
        }
        controller.setCustomMetroChords(entries);
        if (navigate != null) {
            navigate.accept(ModeId.METRONOME);
        } else {
            controller.switchMode(ModeId.METRONOME);
        }
        controller.showToast("Os acordes da aula estão no Ritmo.");
    }

    // --- Rendering ---

    @Override
    public void refresh() {
        restorePosition();
        LessonModule module = module();
        moduleDropdown.setSelectedIndex(moduleIndex);

        List<String> labels = new ArrayList<>();
        for (LessonChord lc : module.chords()) {
            labels.add(lc.roman() + "  " + voice(lc, voicingStyle).symbol());
        }
        degreeChips.setLabels(labels);
        degreeChips.setChosen(chordIndex);
        voicingChips.setChosen(voicingStyle.ordinal());

        VoicedChord chord = showingTriad ? triad() : lessonChord();
        sizeChord();

        LessonChord lesson = lesson();
        whyText.setText(lesson.why());
        whereText.setText("Combina com: " + lowerFirst(lesson.where()) + ".");
        showStatus(showingTriad ? "Tríade simples. O acorde da aula vem em seguida."
                : hidden ? "Notas escondidas. Toque o acorde de memória." : " ");

        String memory = hidden ? "Mostrar as notas" : "Tocar de memória";
        memoryButton.setIcon(hidden ? StudioIcons.eyeOff(StudioTheme.PRIMARY_FG) : StudioIcons.eye(StudioTheme.FG));
        memoryButton.setToolTipText(memory + " (Shift + R)");
        StudyKit.setChosen(memoryButton, hidden, false);
        boolean done = controller.getCompletedLessons().contains(module.id());
        doneButton.setIcon(StudioIcons.check(done ? StudioTheme.PRIMARY_FG : StudioTheme.FG));
        doneButton.setToolTipText(done ? "Aula concluída. Clique para reabrir" : "Marcar a aula como concluída");
        StudyKit.setChosen(doneButton, done, false);

        showNotes(chord);
        revalidate();
        repaint();
    }

    private void sizeChord() {
        String symbol = (showingTriad ? triad() : lessonChord()).symbol();
        int size = Math.max(72, Math.min(104, Math.round(StudyKit.viewportWidth(this) * 0.082f)));
        chordLabel.setIcon(StudyKit.chordName(symbol, size));
        chordLabel.getAccessibleContext().setAccessibleName(symbol);
    }

    private void showNotes(VoicedChord chord) {
        if (!hidden || showingTriad) {
            pianoDock.setActiveChord(chord, chord.symbol() + ", " + chord.formula());
            return;
        }
        List<Mark> marks = new ArrayList<>();
        for (int midi : played) {
            ChordTone tone = toneOf(chord, NoteName.wrapPc(midi));
            if (tone != null) {
                marks.add(new Mark(midi, tone.label(), tone.name(),
                        midi < PianoDockPanel.HAND_SPLIT ? MarkState.LEFT : MarkState.RIGHT));
            }
        }
        pianoDock.showMarks(marks, Set.of());
    }

    private void showStatus(String text) {
        statusText.setText(text);
    }

    private JComponent detailsPanel() {
        final int width = 300;
        LessonModule module = module();
        LessonChord lesson = lesson();
        StudyKit.Column panel = new StudyKit.Column() {
            @Override
            public java.awt.Dimension getPreferredSize() {
                return new java.awt.Dimension(width + 24, heightFor(width + 24));
            }
        };
        panel.setBackground(StudioTheme.CARD);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));
        panel.row(paragraph(module.subtitle(), StudioTheme.FONT_CHORD_SM, StudioTheme.FG), 0);
        panel.row(paragraph(module.diff(), StudioTheme.FONT_UI_SM, StudioTheme.MUTED), 4);
        String[] hands = lesson.hands().split(" · ");
        panel.row(paragraph(hands[0].replace("Esq:", "Mão esquerda:"), StudioTheme.FONT_UI, StudioTheme.LEFT_HAND), 14);
        if (hands.length > 1) {
            panel.row(paragraph(hands[1].replace("Dir:", "Mão direita:"), StudioTheme.FONT_UI, StudioTheme.RIGHT_HAND), 4);
        }
        RoundedButton rhythm = StudyKit.outlineButton("Praticar estes acordes no Ritmo", null);
        rhythm.addActionListener(e -> sendToRhythm());
        panel.row(rhythm, 16);
        int done = (int) modules.stream().filter(m -> controller.getCompletedLessons().contains(m.id())).count();
        panel.row(paragraph(done + " de " + modules.size() + " aulas concluídas", StudioTheme.FONT_UI_SM, StudioTheme.MUTED), 12);
        return panel;
    }

    private static StudyKit.Paragraph paragraph(String text, java.awt.Font font, Color color) {
        StudyKit.Paragraph p = new StudyKit.Paragraph(font, color, 1);
        p.setText(text);
        return p;
    }

    /** Lower case after a colon, except for names such as "Jazz" or "Bossa Nova". */
    private static String lowerFirst(String text) {
        for (String name : List.of("Bossa", "Jazz", "MPB", "Worship", "Neo-Soul", "Lo-Fi")) {
            if (text.startsWith(name)) {
                return text;
            }
        }
        return text.isEmpty() ? text : Character.toLowerCase(text.charAt(0)) + text.substring(1);
    }

    // --- Chords ---

    private LessonModule module() {
        return modules.get(moduleIndex);
    }

    private LessonChord lesson() {
        return module().chords().get(chordIndex);
    }

    private VoicedChord lessonChord() {
        return voice(lesson(), voicingStyle);
    }

    private VoicedChord triad() {
        LessonChord lc = lesson();
        ChordQuality plain = switch (lc.quality()) {
            case MIN, M7, M9, M11, MIN_MAJ9 -> ChordQuality.MIN;
            default -> ChordQuality.MAJ;
        };
        return voice(new LessonChord(lc.degreeOffset(), plain, lc.roman(), "", "", ""), VoicingStyle.FECHADO);
    }

    private VoicedChord voice(LessonChord lc, VoicingStyle style) {
        return VoicingEngine.applyVoicing(NoteName.wrapPc(controller.getKeyPc() + lc.degreeOffset()), lc.quality(), style,
                controller.getAccidentalMode(), controller.getNotationStyle(), lc.roman(), null);
    }

    private static ChordTone toneOf(VoicedChord chord, int pc) {
        return chord.tones().stream().filter(t -> t.pc() == pc).findFirst().orElse(null);
    }
}
