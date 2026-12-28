package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.ShellHarness;
import com.ericlopes.voicinglab.persistence.StateRepository;
import com.ericlopes.voicinglab.theory.ModeId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/** Bugs found by driving the assembled shell. */
class ShellRegressionTest {

    @TempDir
    Path dir;

    @AfterEach
    void restoreFont() {
        StudioTheme.setFontChoice(FontChoice.INSTRUMENT);
    }

    @Test
    void theSourceOfAnArpeggioIsReadableInEveryFont() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        for (FontChoice font : FontChoice.available()) {
            onShell(frame -> {
                frame.selectMode(ModeId.ARPEGGIO);
                frame.validate();
                for (String name : new String[]{"Um acorde", "Progressão"}) {
                    AbstractButton chip = ShellHarness.findButton(frame.getRootPane(), name);
                    assertTrue(chip.getWidth() >= chip.getPreferredSize().width, font + " cuts " + name);
                }
            }, font);
        }
    }

    @Test
    void aReplacedShellNoLongerOpensTheAppearancePanel() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        onShell(frame -> {
            frame.detachForRebuild();
            frame.openAppearance();
            assertFalse(frame.isAppearanceOpen());
        }, FontChoice.INSTRUMENT);
    }

    private void onShell(java.util.function.Consumer<MainFrame> body, FontChoice font) throws Exception {
        AppController controller = new AppController(
                new StateRepository(dir.resolve("state.json")), new ShellHarness.SilentAudio());
        Throwable[] failure = new Throwable[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                StudioTheme.setFontChoice(font);
                MainFrame frame = ShellHarness.build(controller);
                try {
                    frame.setSize(980, 640);
                    frame.setVisible(true);
                    body.accept(frame);
                } catch (RuntimeException | AssertionError ex) {
                    failure[0] = ex;
                } finally {
                    frame.detachForRebuild();
                }
            });
        } finally {
            controller.close();
        }
        if (failure[0] != null) {
            throw new AssertionError(failure[0]);
        }
    }
}
