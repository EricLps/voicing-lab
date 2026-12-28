package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.LessonChord;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.LessonModule;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.VoicingStyle;
import com.ericlopes.voicinglab.theory.lessons.DailyPlan;
import com.ericlopes.voicinglab.theory.lessons.LessonCatalog;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioTheme;
import com.ericlopes.voicinglab.ui.views.StudyLayout.ListRow;
import com.ericlopes.voicinglab.ui.views.StudyLayout.TextBlock;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Hoje: a short plan built from the real progress, and the voicing the user stopped at. */
@SuppressWarnings("serial")
public final class HomePanel extends StudyLayout.Page implements ModeView {

    private static final int ROWS = 4;

    private final AppController controller;
    private final PianoDockPanel dock;
    private final Consumer<DailyPlan.Item> open;

    private final TextBlock title = TextBlock.headline(27, 2.7f, 40);
    private final List<ListRow> rows = new ArrayList<>();
    private final JLabel stopped = StudioComponents.plainLabel("", StudioTheme.FONT_UI, StudioTheme.MUTED);
    private final StudyLayout.ChordLabel symbol = new StudyLayout.ChordLabel(56, 6.4f, 92);
    private final TextBlock hands = new TextBlock(StudioTheme.FONT_UI.deriveFont(16f), StudioTheme.FG, 1.4f);
    private final JButton continueButton = StudyLayout.tall(StudioComponents.primaryButton("", null));

    private DailyPlan plan;
    private VoicedChord chord;

    /** @param open receives the chosen item of the plan */
    public HomePanel(AppController controller, PianoDockPanel dock, Consumer<DailyPlan.Item> open) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.dock = Objects.requireNonNull(dock, "dock");
        this.open = Objects.requireNonNull(open, "open");
        setBorder(BorderFactory.createEmptyBorder(28, StudyLayout.SIDE, 10, StudyLayout.SIDE));

        StudyLayout.Stack left = new StudyLayout.Stack();
        left.put(title, 0);
        for (int i = 0; i < ROWS; i++) {
            int position = i;
            ListRow row = new ListRow(StudioTheme.FONT_TITLE.deriveFont(17f), () -> choose(plan.items().get(position)));
            rows.add(row);
            left.fill(row, i == 0 ? 18 : 0);
        }

        StudyLayout.Stack right = new StudyLayout.Stack();
        right.put(stopped, 0);
        right.put(symbol, 10);
        right.put(hands, 10);
        StudyLayout.Row actions = new StudyLayout.Row(8);
        actions.put(continueButton);
        JButton listen = StudyLayout.tall(StudioComponents.studioButton("Ouvir", null));
        actions.put(listen);
        right.put(actions, 16);
        continueButton.addActionListener(e -> continueLesson());
        listen.addActionListener(e -> controller.playChord(chord));

        StudyLayout.Columns columns = new StudyLayout.Columns(64, 1.2, 1);
        columns.add(left);
        columns.add(right);
        put(columns, 0);
    }

    private void continueLesson() {
        plan.items().stream().filter(i -> i.target() == DailyPlan.Target.VOICING_LESSON).findFirst().ifPresent(this::choose);
    }

    private void choose(DailyPlan.Item item) {
        if (item.target() == DailyPlan.Target.VOICING_LESSON) {
            controller.setVoicingPosition(plan.voicingLesson().id(), chordIndex());
        }
        open.accept(item);
    }

    private int chordIndex() {
        return plan.resumed() ? Math.min(controller.getVoicingChord(), plan.voicingLesson().chords().size() - 1) : 0;
    }

    @Override
    public JComponent getHeaderSubComponent() {
        return null;
    }

    @Override
    public boolean showsKeyInPageBar() {
        return false;
    }

    @Override
    public void onModeShown() {
        refresh();
    }

    @Override
    public void onModeHidden() {
        // Nothing runs here.
    }

    @Override
    public boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        if (keyCode != KeyEvent.VK_SPACE || repeat) {
            return false;
        }
        controller.playChord(chord);
        return true;
    }

    @Override
    public void refresh() {
        plan = DailyPlan.of(LessonCatalog.get(), controller.getTheoryProgress(), controller.getChordMastery(),
                controller.getCompletedLessons(), controller.getVoicingLesson());
        title.setText("Seu treino de hoje, " + plan.minutes() + " minutos");
        for (int i = 0; i < ROWS; i++) {
            DailyPlan.Item item = plan.items().get(i);
            rows.get(i).setTexts("", item.title(), item.reason(), item.minutes() + " min");
        }

        LessonModule module = plan.voicingLesson();
        LessonChord lesson = module.chords().get(chordIndex());
        AccidentalMode acc = controller.getAccidentalMode();
        chord = VoicingEngine.applyVoicing(NoteName.wrapPc(controller.getKeyPc() + lesson.degreeOffset()),
                lesson.quality(), VoicingStyle.ABERTO, acc, controller.getNotationStyle(), lesson.roman(), null);
        stopped.setText((plan.resumed() ? "Você parou aqui: " : "Comece por aqui: ") + DailyPlan.name(module));
        symbol.setSymbol(chord.symbol());
        hands.setText(chord.handTrick().replace("Esq: ", "Esquerda ").replace(" · Dir: ", ", direita "));
        continueButton.setText(plan.resumed() ? "Continuar aula" : "Abrir aula");
        revalidate();
        repaint();
        dock.setActiveChord(chord, chord.symbol());
    }
}
