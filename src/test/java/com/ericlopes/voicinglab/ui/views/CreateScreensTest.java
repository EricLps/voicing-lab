package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.ShellHarness;
import com.ericlopes.voicinglab.persistence.SavedChordEntry;
import com.ericlopes.voicinglab.persistence.StateRepository;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.MainFrame;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.StudioPopover;
import com.ericlopes.voicinglab.ui.views.ChordViews.BarStrip;
import com.ericlopes.voicinglab.ui.views.ChordViews.ChordCard;
import com.ericlopes.voicinglab.ui.views.ChordViews.ChordTitle;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ritmo, Compor, Grade, Jam and Livre driven through the assembled window. */
class CreateScreensTest {

    @TempDir
    Path tempDir;

    private AppController controller;
    private MainFrame frame;

    @BeforeEach
    void build() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");
        controller = new AppController(new StateRepository(tempDir.resolve("state.json")), new ShellHarness.SilentAudio());
        onEdt(() -> {
            frame = ShellHarness.build(controller);
            frame.setSize(980, 640);
            frame.setVisible(true);
        });
    }

    @AfterEach
    void dispose() throws Exception {
        if (frame != null) {
            onEdt(() -> frame.detachForRebuild());
            controller.close();
        }
    }

    // --- Ritmo ---

    @Test
    void rhythmFollowsTheClockAndSpeedsUpEveryTwoRounds() throws Exception {
        onEdt(() -> {
            RhythmPanel rhythm = open(ModeId.METRONOME);
            long[] now = {0};
            rhythm.clock = () -> now[0];
            click("Acelerar aos poucos");
            assertTrue(rhythm.onKeyAction(KeyEvent.VK_SPACE, false, false));
            BarStrip strip = all(rhythm, BarStrip.class).get(0);
            assertTrue(rhythm.isPlaying());
            assertEquals(0, strip.bar(0).litBeats(), "the first bar is the count-in");

            long beat = 60_000_000_000L / rhythm.bpm();
            for (int i = 0; i < 4; i++) {
                now[0] += beat;
                rhythm.tick();
            }
            assertTrue(strip.bar(0).isActive());
            assertEquals(1, strip.bar(0).litBeats());
            now[0] += 2 * beat;
            rhythm.tick();
            assertEquals(3, strip.bar(0).litBeats());
            now[0] += 2 * beat;
            rhythm.tick();
            assertTrue(strip.bar(1).isActive());
            assertEquals("G7(4/9)", title(rhythm));

            assertEquals(76, rhythm.bpm());
            for (int i = 0; i < 7 * 4; i++) {
                now[0] += beat;
                rhythm.tick();
            }
            assertEquals(76 + RhythmPanel.BPM_STEP, rhythm.bpm());
        });
    }

    @Test
    void rhythmOutlinesTheNextChordOnThePiano() throws Exception {
        onEdt(() -> {
            RhythmPanel rhythm = open(ModeId.METRONOME);
            assertEquals("Dm11", title(rhythm));
            ChordSlot next = new ChordSlot(7, ChordQuality.SUS9);
            for (int midi : next.voice(controller).midiNotes()) {
                assertTrue(frame.getPianoDock().getGhosts().contains(midi));
            }
        });
    }

    @Test
    void timersStopWhenTheirScreenIsLeft() throws Exception {
        onEdt(() -> {
            RhythmPanel rhythm = open(ModeId.METRONOME);
            rhythm.onKeyAction(KeyEvent.VK_SPACE, false, false);
            assertTrue(rhythm.isTimerRunning());
            JamPanel jam = open(ModeId.JAM);
            assertFalse(rhythm.isTimerRunning());
            jam.onKeyAction(KeyEvent.VK_SPACE, false, false);
            assertTrue(jam.isTimerRunning());
            ReharmPanel compose = open(ModeId.REHARM);
            assertFalse(jam.isTimerRunning());
            compose.onKeyAction(KeyEvent.VK_SPACE, false, false);
            assertTrue(compose.isTimerRunning());
            controller.switchMode(ModeId.INPUT);
            assertFalse(compose.isTimerRunning());
        });
    }

    @Test
    void aPresetStaysChosenAfterLeavingAndNewCustomChordsReplaceIt() throws Exception {
        controller.setCustomMetroChords(List.of(new SavedChordEntry(0, "maj7", "ABERTO", "TONIC")));
        onEdt(() -> {
            RhythmPanel rhythm = open(ModeId.METRONOME);
            assertEquals("C7M", title(rhythm));
            controller.switchMode(ModeId.INPUT);
            controller.setCustomMetroChords(List.of(new SavedChordEntry(4, "m7", "ABERTO", "TONIC")));
            open(ModeId.METRONOME);
            assertEquals("Em7", title(rhythm));
        });
    }

    // --- Compor ---

    @Test
    void composeSpellsRootsInsideTheKeyAndFollowsIt() throws Exception {
        controller.setAccidentalMode(AccidentalMode.FLAT);
        onEdt(() -> {
            ReharmPanel compose = open(ModeId.REHARM);
            assertEquals(List.of("Dm11", "G7(4/9)", "C7M(9)", "Am7(9)"), symbols(compose));
            controller.setKeyPc(2, false);
            assertEquals(List.of("Em11", "A7(4/9)", "D7M(9)", "Bm7(9)"), symbols(compose));
            type("D F#m7 Bm C#7");
            assertEquals(List.of("D", "F#m7", "Bm", "C#7"), symbolsAfterDone(compose));
        });
    }

    @Test
    void eightChordsFitWithoutOverlapAndThePlusButtonsGoAway() throws Exception {
        onEdt(() -> {
            ReharmPanel compose = open(ModeId.REHARM);
            for (int i = 0; i < 4; i++) {
                AbstractButton plus = buttons(compose).stream()
                        .filter(b -> b.isShowing() && String.valueOf(b.getToolTipText()).startsWith("Inserir passagem")).findFirst().orElseThrow();
                plus.doClick();
            }
            frame.validate();
            List<ChordCard> cards = cards(compose);
            assertEquals(8, cards.size());
            int right = 0;
            for (ChordCard card : cards) {
                assertTrue(card.getX() >= right, "cards must not overlap");
                assertTrue(card.getWidth() >= 90, "cards must stay readable: " + card.getWidth());
                right = card.getX() + card.getWidth();
            }
            assertTrue(right <= cards.get(0).getParent().getWidth());
            assertTrue(buttons(compose).stream().noneMatch(b -> b.isShowing()
                    && String.valueOf(b.getToolTipText()).startsWith("Inserir passagem")));
        });
    }

    @Test
    void colourRemoveAndStyleActOnTheRightChords() throws Exception {
        onEdt(() -> {
            ReharmPanel compose = open(ModeId.REHARM);
            click("Dm7(9)");
            assertEquals("Dm7(9)", symbols(compose).get(0));
            compose.onKeyAction(KeyEvent.VK_RIGHT, false, false);
            assertTrue(cards(compose).get(1).isShownSelected());
            click("Remover acorde");
            assertEquals(List.of("Dm7(9)", "C7M(9)", "Am7(9)"), symbols(compose));
            click("Original");
            assertEquals(List.of("Dm7", "C7M", "Am7"), symbols(compose));
        });
    }

    @Test
    void editorBuildsReordersAndReportsWhatItDidNotUnderstand() throws Exception {
        onEdt(() -> {
            ReharmPanel compose = open(ModeId.REHARM);
            click("Montar acordes");
            frame.validate();
            click("Mover para frente");
            click("Adicionar acorde");
            click("Eb");
            click("Ebm7(9)");
            assertEquals(List.of("G7(4/9)", "Dm11", "C7M(9)", "Am7(9)", "Ebm7(9)"), symbolsAfterDone(compose));
            type("C xyz G7");
            assertTrue(all(compose, JLabel.class).stream().anyMatch(l -> "Não entendi xyz.".equals(l.getText())));
            assertEquals(List.of("C", "G7"), symbolsAfterDone(compose));
        });
    }

    @Test
    void composeSendsItsChordsToRhythmWithItsTempo() throws Exception {
        controller.setReharmBpm(110);
        controller.setReharmBeats(3);
        onEdt(() -> {
            open(ModeId.REHARM);
            click("Treinar no ritmo");
            assertEquals(ModeId.METRONOME, controller.getCurrentMode());
            RhythmPanel rhythm = (RhythmPanel) frame.getView(ModeId.METRONOME);
            assertEquals("Dm11", title(rhythm));
            assertEquals(110, rhythm.bpm());
            assertEquals(4, controller.getCustomMetroChords().size());
        });
    }

    // --- Grade and Jam ---

    @Test
    void gridBuildsASequenceAndSendsIt() throws Exception {
        onEdt(() -> {
            GridPanel grid = open(ModeId.GRID);
            click("Juntar I à sequência");
            click("Juntar V à sequência");
            assertEquals(2, controller.getPanelBuilder().size());
            click("2, G7(13)");
            assertFalse(frame.getPianoDock().getMarks().isEmpty());
            click("Esconder os nomes e tocar de ouvido");
            assertTrue(frame.getPianoDock().getMarks().isEmpty());
            assertTrue(cards(grid).stream().allMatch(c -> "?".equals(c.symbol())));
            click("Remover acorde 2");
            assertEquals(1, controller.getPanelBuilder().size());
            click("Treinar no ritmo");
            assertEquals(ModeId.METRONOME, controller.getCurrentMode());
            assertEquals("C7M(9)", title((Container) frame.getView(ModeId.METRONOME)));
        });
    }

    @Test
    void jamSpeedsUpInTheSecondPhaseAndCountsTheSession() throws Exception {
        onEdt(() -> {
            JamPanel jam = open(ModeId.JAM);
            int start = jam.bpm();
            for (int i = 0; i < 2 * 16; i++) {
                jam.nextBeat();
            }
            assertEquals(start, jam.bpm(), "the warm-up keeps its tempo");
            click("Pular aquecimento");
            for (int i = 0; i < 2 * 16; i++) {
                jam.nextBeat();
            }
            assertEquals(start + 5, jam.bpm());
            for (int i = 0; i < JamPanel.PHASE_2_FROM; i++) {
                jam.nextSecond();
            }
            assertEquals(1, controller.getCompletedWorkouts());
        });
    }

    // --- Livre ---

    @Test
    void freePlayNamesWhatIsPlayedAndOffersThreeWaysOn() throws Exception {
        controller.setKeyPc(2, false);
        onEdt(() -> {
            FreePlayPanel free = open(ModeId.INPUT);
            for (int midi : new int[]{54, 57, 61, 64}) {
                controller.dispatchNoteOn(midi, 90);
                controller.dispatchNoteOff(midi);
            }
            assertEquals("F#m7", title(free));
            assertEquals(List.of("1", "b3", "5", "b7"), frame.getPianoDock().getMarks().stream().map(Mark::degree).toList());
            click("B7(13), prepara a resolução");
            assertEquals("B7(13)", title(free));
            click("Soltar todas as notas");
            assertTrue(frame.getPianoDock().getMarks().isEmpty());
        });
    }

    @Test
    void withoutSustainOnlyTheChordInTheHandCounts() throws Exception {
        onEdt(() -> {
            FreePlayPanel free = open(ModeId.INPUT);
            click("Sustain");
            for (int midi : new int[]{48, 52, 55}) {
                controller.dispatchNoteOn(midi, 90);
            }
            for (int midi : new int[]{48, 52, 55}) {
                controller.dispatchNoteOff(midi);
            }
            assertEquals("C", title(free), "the name stays to be read");
            controller.dispatchNoteOn(50, 90);
            controller.dispatchNoteOn(53, 90);
            controller.dispatchNoteOn(57, 90);
            assertEquals("Dm", title(free), "the old chord is gone");
        });
    }

    // --- Helpers ---

    @SuppressWarnings("unchecked")
    private <T> T open(ModeId mode) {
        controller.switchMode(mode);
        frame.validate();
        return (T) frame.getView(mode);
    }

    private void click(String name) {
        AbstractButton b = ShellHarness.findButton(frame.getRootPane(), name);
        assertNotNull(b, "no button " + name);
        b.doClick(0);
        frame.validate();
    }

    /** Opens the editor of the current screen, types chord symbols and confirms them. */
    private void type(String cifra) {
        click("Montar acordes");
        JTextField field = all(frame.getContentPane(), JTextField.class).stream().filter(Component::isShowing).findFirst().orElseThrow();
        field.setText(cifra);
        click("Usar cifra");
    }

    private List<String> symbolsAfterDone(ReharmPanel compose) {
        click("Pronto");
        StudioPopover.closeAll(frame.getRootPane());
        return symbols(compose);
    }

    private static List<ChordCard> cards(Container view) {
        return all(view, ChordCard.class).stream().filter(Component::isVisible).toList();
    }

    private static List<String> symbols(Container view) {
        return cards(view).stream().map(ChordCard::symbol).toList();
    }

    private static String title(Container view) {
        return all(view, ChordTitle.class).get(0).getText();
    }

    private static List<AbstractButton> buttons(Container view) {
        return all(view, AbstractButton.class);
    }

    private static <T> List<T> all(Container root, Class<T> type) {
        List<T> out = new ArrayList<>();
        for (Component c : root.getComponents()) {
            if (type.isInstance(c)) {
                out.add(type.cast(c));
            }
            if (c instanceof Container inner) {
                out.addAll(all(inner, type));
            }
        }
        return out;
    }

    private static void onEdt(Runnable task) throws Exception {
        try {
            SwingUtilities.invokeAndWait(task);
        } catch (java.lang.reflect.InvocationTargetException ex) {
            if (ex.getCause() instanceof Error error) {
                throw error;
            }
            throw ex;
        }
    }
}
