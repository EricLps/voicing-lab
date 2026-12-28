package com.ericlopes.voicinglab.ui.views;

import com.ericlopes.voicinglab.ShellHarness;
import com.ericlopes.voicinglab.persistence.StateRepository;
import com.ericlopes.voicinglab.theory.ArpeggioCatalog;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.MainFrame;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Aulas, Ouvido, Condução and Arpejos inside the real shell. Notes enter through the controller. */
class StudyViewsTest {

    @TempDir
    Path tempDir;

    private final ShellHarness.SilentAudio audio = new ShellHarness.SilentAudio();
    private AppController controller;
    private MainFrame frame;

    @BeforeEach
    void build() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");
        controller = new AppController(new StateRepository(tempDir.resolve("state.json")), audio);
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

    // --- Aulas ---

    @Test
    void lessonIsPlayedFromMemoryAndMistakesDoNotCount() throws Exception {
        open(ModeId.LESSONS);
        onEdt(() -> {
            click("Tocar de memória (Shift + R)");
            assertTrue(dock().getMarks().isEmpty());
            play(48, 50, 52);
            assertEquals(2, dock().getMarks().size(), "D is not in C major");
            assertNotNull(button("Mostrar as notas (Shift + R)"));
            play(55);
            assertEquals(5, dock().getMarks().size(), "the whole voicing comes back");
            assertNotNull(button("Tocar de memória (Shift + R)"));
        });
    }

    @Test
    void finishedLessonIsSaved() throws Exception {
        open(ModeId.LESSONS);
        onEdt(() -> click("Marcar a aula como concluída"));
        assertEquals(List.of("m1-space"), new StateRepository(tempDir.resolve("state.json")).load().getCompletedLessons());
        onEdt(() -> {
            click("Aula concluída. Clique para reabrir");
            assertTrue(controller.getCompletedLessons().isEmpty());
        });
    }

    @Test
    void comparingShowsTheTriadAndLeavingBringsTheChordBack() throws Exception {
        open(ModeId.LESSONS);
        onEdt(() -> {
            key(KeyEvent.VK_RIGHT);
            int chordNotes = dock().getMarks().size();
            click("Comparar com a tríade simples");
            assertTrue(dock().getMarks().stream().noneMatch(m -> "9".equals(m.degree())));
            frame.getView(ModeId.LESSONS).onModeHidden();
            assertEquals(chordNotes, dock().getMarks().size());
            assertTrue(dock().getMarks().stream().anyMatch(m -> "9".equals(m.degree())));
        });
    }

    // --- Ouvido ---

    @Test
    void answeringRevealsTheChordAndLetsTheOthersBeCompared() throws Exception {
        open(ModeId.EAR);
        onEdt(() -> {
            assertTrue(dock().getMarks().isEmpty());
            click("Ver a resposta");
            List<AbstractButton> options = optionsWithCaption();
            assertEquals(4, options.size());
            String shown = dock().getReadout();
            AbstractButton other = options.stream()
                    .filter(b -> !name(b).contains("Resposta certa")).findFirst().orElseThrow();
            other.doClick();
            assertNotEquals(shown, dock().getReadout());
            assertTrue(name(other).startsWith(dock().getReadout()));
            click("Próxima pergunta");
            assertTrue(dock().getMarks().isEmpty());
        });
    }

    @Test
    void anAnswerMovesNoControl() throws Exception {
        open(ModeId.EAR);
        onEdt(() -> {
            frame.validate();
            Rectangle listen = onScreen(button("Ouvir acorde"));
            Rectangle key = onScreen(button("Trocar o tom"));
            click("Ver a resposta");
            frame.validate();
            assertEquals(listen, onScreen(button("Ouvir acorde")));
            assertEquals(key, onScreen(button("Trocar o tom")));
        });
    }

    @Test
    void theSoundCanBeBuiltOnTheKeyboard() throws Exception {
        open(ModeId.EAR);
        onEdt(() -> {
            EarPanel ear = (EarPanel) frame.getView(ModeId.EAR);
            ear.configure(EarPanel.Level.NOTES, EarPanel.AnswerMode.BUILD);
            audio.notes.clear();
            key(KeyEvent.VK_SPACE);
            int asked = audio.notes.getFirst();
            play(asked + 1);
            click("Verificar");
            assertNotNull(button("Ver a resposta"), "a wrong attempt keeps the question open");
            play(asked + 1);
            play(asked);
            click("Verificar");
            assertNotNull(button("Próxima pergunta"));
        });
    }

    // --- Condução ---

    @Test
    void passageGoesToTheSecondChordAndStopsWhenHidden() throws Exception {
        open(ModeId.VOICE_LEADING);
        VoiceLeadingPanel view = (VoiceLeadingPanel) frame.getView(ModeId.VOICE_LEADING);
        onEdt(() -> {
            assertFalse(dock().isStageVisible());
            assertFalse(dock().getGhosts().isEmpty());
            List<PianoDockPanel.Mark> first = dock().getMarks();
            click("Segundo");
            assertNotEquals(first, dock().getMarks());
            key(KeyEvent.VK_SPACE);
            assertEquals(first, dock().getMarks());
            assertTrue(view.isPlaying());
            frame.selectMode(ModeId.EAR);
            assertFalse(view.isPlaying());
            assertTrue(dock().isStageVisible());
        });
    }

    // --- Arpejos ---

    @Test
    void changingTheSourceMovesNoControl() throws Exception {
        for (int[] size : new int[][]{{980, 640}, {1280, 800}}) {
            onEdt(() -> {
                frame.setSize(size[0], size[1]);
                frame.selectMode(ModeId.ARPEGGIO);
                frame.validate();
                click("Um acorde");
                frame.validate();
                Map<String, Rectangle> single = places("Um acorde", "Montar", "Adicionar acorde", "Trocar o acorde");
                click("Progressão");
                frame.validate();
                Map<String, Rectangle> progression = places("Um acorde", "Montar", "Adicionar acorde", "Trocar o acorde");
                single.keySet().retainAll(progression.keySet());
                assertTrue(single.size() > 12, single.keySet().toString());
                single.forEach((name, at) -> assertEquals(at, progression.get(name), name + " at " + size[0]));
            });
        }
    }

    @Test
    void progressionGrowsToEightWithoutMovingTheSlots() throws Exception {
        open(ModeId.ARPEGGIO);
        onEdt(() -> {
            click("Progressão");
            frame.validate();
            List<Rectangle> before = slots();
            for (int n = 5; n <= 8; n++) {
                click("Adicionar acorde");
                click("Pronto");
                frame.validate();
                assertEquals(n, controller.getCustomMetroChords().size());
                assertEquals(before, slots());
            }
            assertEquals(null, button("Adicionar acorde"));
        });
    }

    @Test
    void pickerEditsMovesAndRemovesChords() throws Exception {
        open(ModeId.ARPEGGIO);
        onEdt(() -> {
            click("Progressão");
            click("Montar");
            assertTrue(dock().isStageVisible());
            click("Eb");
            assertEquals(3, controller.getCustomMetroChords().getFirst().getOffset());
            click("Eb7(13)");
            assertEquals(ChordQuality.DOM13.key(), controller.getCustomMetroChords().getFirst().getQualityKey());
            click("Mover para frente");
            assertEquals(3, controller.getCustomMetroChords().get(1).getOffset());
            click("Remover");
            assertEquals(3, controller.getCustomMetroChords().size());
            Rectangle g = onScreen(button("G"));
            click("Ordenar por quintas");
            frame.validate();
            assertTrue(onScreen(button("G")).x < g.x, "G comes right after C in fifths");
            controller.stopAllTimers();
            assertFalse(dock().isStageVisible(), "Esc closes the picker");
        });
    }

    @Test
    void allPatternsAreReachableThroughThePages() throws Exception {
        open(ModeId.ARPEGGIO);
        onEdt(() -> {
            List<String> seen = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                for (ArpeggioCatalog.Pattern p : ArpeggioCatalog.patterns()) {
                    if (cardOf(p) != null) {
                        seen.add(p.id());
                    }
                }
                click("Próximos padrões");
            }
            assertEquals(ArpeggioCatalog.patterns().stream().map(ArpeggioCatalog.Pattern::id).toList(), seen);
        });
    }

    @Test
    void loopMovesThroughTheBarAndStopsWhenHidden() throws Exception {
        open(ModeId.ARPEGGIO);
        ArpeggioPanel view = (ArpeggioPanel) frame.getView(ModeId.ARPEGGIO);
        onEdt(() -> {
            audio.notes.clear();
            click("Começar");
            assertEquals(1, dock().getMarks().size(), "only the current step is lit");
        });
        for (int i = 0; i < 60 && audio.notes.size() < 3; i++) {
            Thread.sleep(50);
        }
        onEdt(() -> {
            assertTrue(audio.notes.size() >= 3);
            assertTrue(view.isPlaying());
            frame.selectMode(ModeId.LESSONS);
            assertFalse(view.isPlaying());
        });
    }

    @Test
    void practiceAdvancesOnlyWithTheRightNote() throws Exception {
        open(ModeId.ARPEGGIO);
        onEdt(() -> {
            click("Treinar no teclado, nota por nota");
            PianoDockPanel.Mark first = dock().getMarks().getFirst();
            assertEquals(48, first.midi());
            play(49);
            assertEquals(first, dock().getMarks().getFirst());
            play(60);
            assertEquals("5", dock().getMarks().getFirst().degree(), "any octave of the right note counts");
        });
    }

    @Test
    void everyNoteOfTheDrawingIsOverItsKey() throws Exception {
        open(ModeId.ARPEGGIO);
        onEdt(() -> {
            frame.validate();
            ArpeggioDrawing drawing = find(frame.getContentPane(), ArpeggioDrawing.class);
            Rectangle area = new Rectangle(drawing.getSize());
            var chord = com.ericlopes.voicinglab.theory.VoicingEngine.applyVoicing("C", ChordQuality.MAJ9,
                    com.ericlopes.voicinglab.theory.VoicingStyle.ABERTO,
                    com.ericlopes.voicinglab.theory.NotationStyle.BR, "", null);
            for (var note : ArpeggioCatalog.play(ArpeggioCatalog.patterns().getFirst(),
                    ArpeggioCatalog.Variation.ORIGINAL, chord)) {
                Rectangle r = drawing.boundsOf(note);
                assertTrue(area.contains(r), r + " leaves " + area);
                int x = SwingUtilities.convertPoint(drawing, (int) r.getCenterX(), 0, dock()).x;
                assertEquals(dock().keyCenterX(note.tone().midi()), x, 1);
            }
            Rectangle bottom = onScreen(drawing);
            assertEquals(bottom.y + bottom.height, onScreen(dock()).y, "nothing between the drawing and the piano");
        });
    }

    // --- All four ---

    @Test
    void theScreensFitTheSmallestWindow() throws Exception {
        for (ModeId mode : List.of(ModeId.LESSONS, ModeId.EAR, ModeId.VOICE_LEADING, ModeId.ARPEGGIO)) {
            open(mode);
            onEdt(() -> {
                frame.validate();
                JComponent view = (JComponent) frame.getView(mode);
                JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, view);
                assertFalse(scroll.getVerticalScrollBar().isShowing(), mode + " scrolls at 980x640");
                Rectangle area = onScreen(view);
                visit(view, b -> assertTrue(area.contains(onScreen(b)), mode + ": " + name(b) + " is cut"));
            });
        }
    }

    // --- Helpers ---

    private void open(ModeId mode) throws Exception {
        onEdt(() -> {
            frame.selectMode(mode);
            frame.validate();
        });
    }

    private PianoDockPanel dock() {
        return frame.getPianoDock();
    }

    private Container view() {
        return (Container) frame.getView(controller.getCurrentMode());
    }

    private AbstractButton button(String name) {
        AbstractButton[] found = new AbstractButton[1];
        visit(view(), b -> {
            if (found[0] == null && (name.equals(name(b)) || name.equals(b.getToolTipText()))) {
                found[0] = b;
            }
        });
        return found[0];
    }

    private void click(String name) {
        AbstractButton b = button(name);
        assertNotNull(b, "no button " + name);
        b.doClick(0);
    }

    private void play(int... midis) {
        for (int midi : midis) {
            controller.dispatchNoteOn(midi, 90);
            controller.dispatchNoteOff(midi);
        }
    }

    private void key(int code) {
        assertTrue(frame.getView(controller.getCurrentMode()).onKeyAction(code, false, false));
    }

    private List<AbstractButton> optionsWithCaption() {
        List<AbstractButton> out = new ArrayList<>();
        visit(view(), b -> {
            if (name(b).contains(", ")) {
                out.add(b);
            }
        });
        return out;
    }

    private AbstractButton cardOf(ArpeggioCatalog.Pattern p) {
        AbstractButton[] found = new AbstractButton[1];
        visit(view(), b -> {
            if (name(b).startsWith(p.name() + ", ")) {
                found[0] = b;
            }
        });
        return found[0];
    }

    private List<Rectangle> slots() {
        List<Rectangle> out = new ArrayList<>();
        ChordSlots slots = find(view(), ChordSlots.class);
        for (Component c : slots.getComponents()) {
            out.add(onScreen(c));
        }
        return out;
    }

    /** Places by name of every visible button outside the area that changes on purpose. */
    private Map<String, Rectangle> places(String... ignored) {
        Map<String, Rectangle> out = new LinkedHashMap<>();
        visit(view(), b -> {
            // The caption of a card says whether it suits the chord, so its first words identify it.
            String name = name(b).replaceAll(", .*", "");
            if (!List.of(ignored).subList(1, ignored.length).contains(name)) {
                out.put(name, onScreen(b));
            }
        });
        return out;
    }

    private static String name(AbstractButton b) {
        String name = b.getAccessibleContext().getAccessibleName();
        return name == null ? "" : name;
    }

    private static Rectangle onScreen(Component c) {
        return new Rectangle(c.getLocationOnScreen(), c.getSize());
    }

    private static void visit(Container root, java.util.function.Consumer<AbstractButton> action) {
        for (Component c : root.getComponents()) {
            if (c instanceof AbstractButton b && b.isShowing()) {
                action.accept(b);
            } else if (c instanceof Container inner) {
                visit(inner, action);
            }
        }
    }

    private static <T> T find(Container root, Class<T> type) {
        for (Component c : root.getComponents()) {
            if (type.isInstance(c) && c.isShowing()) {
                return type.cast(c);
            }
            if (c instanceof Container inner) {
                T found = find(inner, type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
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
