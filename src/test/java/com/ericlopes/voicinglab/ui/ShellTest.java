package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.ShellHarness;
import com.ericlopes.voicinglab.persistence.StateRepository;
import com.ericlopes.voicinglab.theory.Area;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.ui.views.FreePlayPanel;
import com.ericlopes.voicinglab.ui.views.TrailsPanel;
import com.ericlopes.voicinglab.ui.views.JamPanel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Behaviour of the assembled window. Needs a display (see the {@code display} profile in the pom). */
class ShellTest {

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
        StudioComponents.setKeyboardNavigation(false);
    }

    @Test
    void midiSoundsAndLightsTheKeyInEveryMode() throws Exception {
        onEdt(() -> {
            for (ModeId mode : ModeId.values()) {
                frame.selectMode(mode);
                audio.notes.clear();
                controller.dispatchNoteOn(53, 90);
                assertEquals(List.of(53), audio.notes, mode + " must sound the note exactly once");
                assertTrue(frame.getPianoDock().isPressed(53), mode + " must light the key");
                controller.dispatchNoteOff(53);
                assertFalse(frame.getPianoDock().isPressed(53), mode + " must release the key");
            }
        });
    }

    @Test
    void lettersOfThePianoAlwaysPlayAndNoViewTakesThem() throws Exception {
        onEdt(() -> {
            for (ModeId mode : ModeId.values()) {
                frame.selectMode(mode);
                AppController.QWERTY_KEY_TO_MIDI.forEach((code, midi) -> {
                    assertFalse(frame.getView(mode).onKeyAction(code, false, false),
                            mode + " takes " + KeyEvent.getKeyText(code));
                    audio.notes.clear();
                    assertTrue(frame.handleKey(key(KeyEvent.KEY_PRESSED, code, 0), null));
                    assertEquals(List.of(midi), audio.notes, mode + " " + KeyEvent.getKeyText(code));
                    // Auto-repeat must not retrigger the note.
                    frame.handleKey(key(KeyEvent.KEY_PRESSED, code, 0), null);
                    assertEquals(1, audio.notes.size());
                    frame.handleKey(key(KeyEvent.KEY_RELEASED, code, 0), null);
                    assertFalse(frame.getPianoDock().isPressed(midi));
                });
            }
        });
    }

    @Test
    void shiftedLettersKeepTheShortcutsOfAulas() throws Exception {
        onEdt(() -> {
            frame.selectMode(ModeId.LESSONS);
            assertFalse(frame.getPianoDock().getMarks().isEmpty());
            audio.notes.clear();
            assertTrue(frame.handleKey(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_R, InputEvent.SHIFT_DOWN_MASK), null));
            assertTrue(frame.getPianoDock().getMarks().isEmpty(), "Shift+R hides the notes");
            assertTrue(frame.handleKey(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_V, InputEvent.SHIFT_DOWN_MASK), null));
            assertTrue(audio.notes.isEmpty());
        });
    }

    @Test
    void typingInATextFieldDoesNotPlay() throws Exception {
        onEdt(() -> {
            audio.notes.clear();
            assertFalse(frame.handleKey(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_V, 0), new JTextField()));
            assertTrue(audio.notes.isEmpty());
        });
    }

    @Test
    void spaceReachesTheFocusedButtonOnlyDuringKeyboardNavigation() throws Exception {
        onEdt(() -> {
            JButton button = new JButton("x");
            assertTrue(frame.handleKey(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_SPACE, 0), button));
            frame.handleKey(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_SPACE, 0), button);
            frame.handleKey(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_TAB, 0), button);
            assertTrue(StudioComponents.isKeyboardNavigation());
            assertFalse(frame.handleKey(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_SPACE, 0), button));
        });
    }

    @Test
    void areasOpenTheirLastScreen() throws Exception {
        onEdt(() -> {
            frame.selectArea(Area.PRATICAR);
            assertEquals(ModeId.EAR, controller.getCurrentMode());
            frame.selectMode(ModeId.METRONOME);
            frame.selectArea(Area.COMPOR);
            assertEquals(ModeId.REHARM, controller.getCurrentMode());
            frame.selectArea(Area.PRATICAR);
            assertEquals(ModeId.METRONOME, controller.getCurrentMode());
        });
    }

    /** The guide text of each mode describes the panel that is really registered in it. */
    @Test
    void trailsDetectorAndJamShowTheScreenTheyAreNamedAfter() throws Exception {
        onEdt(() -> {
            assertInstanceOf(TrailsPanel.class, frame.getView(ModeId.WORKOUT));
            assertTrue(ModeId.WORKOUT.guideGoal().contains("18 acordes"));
            assertInstanceOf(FreePlayPanel.class, frame.getView(ModeId.INPUT));
            assertTrue(ModeId.INPUT.guideGoal().contains("descubra o acorde"));
            assertInstanceOf(JamPanel.class, frame.getView(ModeId.JAM));
            assertTrue(ModeId.JAM.guideGoal().contains("cinco minutos"));
        });
    }

    @Test
    void everyIconOnlyButtonHasAnAccessibleName() throws Exception {
        onEdt(() -> {
            for (ModeId mode : ModeId.values()) {
                frame.selectMode(mode);
                frame.validate();
                walk(frame.getContentPane(), b -> {
                    if (b.isShowing() && (b.getText() == null || b.getText().isBlank())) {
                        String name = b.getAccessibleContext().getAccessibleName();
                        assertTrue(name != null && !name.isBlank(), mode + ": nameless button " + b.getClass()
                                + " in " + b.getParent().getClass() + " at " + b.getBounds());
                    }
                });
            }
        });
    }

    @Test
    void headerAndPageBarAreNeverCutAtTheMinimumSize() throws Exception {
        for (FontChoice font : FontChoice.available()) {
            onEdt(() -> {
                frame.detachForRebuild();
                StudioTheme.setFontChoice(font);
                frame = ShellHarness.build(controller);
                frame.setSize(frame.getMinimumSize());
                frame.setVisible(true);
            });
            onEdt(() -> {
                for (Area area : Area.values()) {
                    for (ModeId mode : area.modes()) {
                        frame.selectMode(mode);
                        frame.validate();
                        AbstractButton b = ShellHarness.findButton(frame.getContentPane(), area.label());
                        assertNotNull(b, area + " is on screen");
                        assertInside(b, font + " " + mode);
                        if (mode != ModeId.HOME) {
                            assertInside(ShellHarness.findButton(frame.getContentPane(), "Como usar esta tela"), font + " " + mode);
                        }
                    }
                }
            });
        }
        onEdt(() -> StudioTheme.setFontChoice(FontChoice.INSTRUMENT));
    }

    private static void assertInside(Component c, String where) {
        for (Container p = c.getParent(); p != null && !(p instanceof java.awt.Window); p = p.getParent()) {
            java.awt.Rectangle r = SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), p);
            assertTrue(r.x >= 0 && r.y >= 0 && r.x + r.width <= p.getWidth() && r.y + r.height <= p.getHeight(),
                    where + ": " + r + " leaves " + p.getSize());
        }
    }

    @Test
    void popoversToggleAndCloseWithEscapeOrNavigation() throws Exception {
        onEdt(() -> {
            for (String name : List.of("Teclado MIDI", "Som e cifra", "Teclado na tela", "Aparência")) {
                AbstractButton b = ShellHarness.findButton(frame.getContentPane(), name);
                assertNotNull(b, name);
                b.doClick();
                assertNotNull(StudioPopover.topOf(frame.getRootPane()), name + " opens");
                assertTrue(frame.handleKey(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_ESCAPE, 0), b));
                frame.handleKey(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_ESCAPE, 0), b);
                assertNull(StudioPopover.topOf(frame.getRootPane()), name + " closes");
            }
            frame.openAppearance();
            assertTrue(frame.isAppearanceOpen());
            frame.openAppearance();
            assertFalse(frame.isAppearanceOpen());
            frame.openAppearance();
            frame.selectMode(ModeId.EAR);
            assertNull(StudioPopover.topOf(frame.getRootPane()));
        });
    }

    @Test
    void dropdownInsideAPopoverKeepsItsParentOpen() throws Exception {
        onEdt(() -> {
            JPanel content = new JPanel();
            StudioComponents.Dropdown<String> d = StudioComponents.dropdown(List.of("a", "b"), 0, s -> s, null);
            content.add(d);
            JButton anchor = (JButton) ShellHarness.findButton(frame.getContentPane(), "Som e cifra");
            StudioPopover parent = StudioPopover.show(anchor, content, StudioPopover.Align.RIGHT, null);
            d.doClick();
            StudioPopover child = StudioPopover.topOf(frame.getRootPane());
            assertTrue(child != parent && parent.isOpen());
            child.close();
            assertTrue(parent.isOpen());
            parent.close();
        });
    }

    private static void walk(Container root, Consumer<AbstractButton> visit) {
        for (Component c : root.getComponents()) {
            if (c instanceof AbstractButton b) {
                visit.accept(b);
            }
            // Arrows inside combo boxes and scroll bars belong to the look and feel and take no focus.
            if (c instanceof Container inner && !(c instanceof JComboBox<?>) && !(c instanceof JScrollBar)) {
                walk(inner, visit);
            }
        }
    }

    private KeyEvent key(int id, int code, int modifiers) {
        return new KeyEvent(frame, id, System.currentTimeMillis(), modifiers, code, KeyEvent.CHAR_UNDEFINED);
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
