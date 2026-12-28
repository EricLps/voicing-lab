package com.ericlopes.voicinglab;

import com.ericlopes.voicinglab.audio.AudioEngine;
import com.ericlopes.voicinglab.audio.Timbre;
import com.ericlopes.voicinglab.persistence.StateRepository;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.ui.AppController;
import com.ericlopes.voicinglab.ui.ButtonShape;
import com.ericlopes.voicinglab.ui.FontChoice;
import com.ericlopes.voicinglab.ui.MainFrame;
import com.ericlopes.voicinglab.ui.ModeView;
import com.ericlopes.voicinglab.ui.PianoDockPanel;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.PianoDockPanel.MarkState;
import com.ericlopes.voicinglab.ui.StudioComponents;
import com.ericlopes.voicinglab.ui.StudioTheme;
import com.ericlopes.voicinglab.ui.ThemePreset;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Builds the real shell with a silent audio engine. The tests use it, and {@link #main} saves
 * screenshots into {@code target/shots}:
 *
 * <pre>
 * xvfb-run -a java -cp target/classes:target/test-classes:FLATLAF:GSON \
 *     com.ericlopes.voicinglab.ShellHarness [MODE:THEME:WxH[:button name[>button name]...]]...
 * </pre>
 *
 * Several actions are separated by {@code >}; {@code @60} plays a note. {@code -Dshots.state=FILE} starts from a
 * copy of a saved state.
 */
public final class ShellHarness {

    private static final String[] DEFAULT_SHOTS = {
            "LESSONS:ESTUDIO:1280x800", "LESSONS:NOGUEIRA:980x640", "WORKOUT:ESTUDIO:980x640",
            "EAR:AZULEJO:1280x800", "VOICE_LEADING:NOITE:1280x800", "ARPEGGIO:VINHO:980x640",
            "METRONOME:FELTRO:980x640", "REHARM:ESTUDIO:980x640", "GRID:NOITE:1280x800",
            "JAM:AZULEJO:980x640", "INPUT:ESTUDIO:1280x800", "HOME:FELTRO:980x640", "THEORY:VINHO:1280x800",
            "LESSONS:ESTUDIO:1280x800:Aparência", "LESSONS:NOITE:980x640:Som e cifra",
            "EAR:ESTUDIO:980x640:Teclado na tela", "INPUT:VINHO:980x640:Teclado MIDI",
            "GALLERY:ESTUDIO:980x640:Escolher o módulo", "GALLERY:NOITE:1280x800",
            "LESSONS:FELTRO:980x640:Trocar o tom", "EAR:ESTUDIO:1280x800:Como usar esta tela"
    };

    private ShellHarness() {
    }

    /** Records what was played instead of making a sound. */
    public static final class SilentAudio implements AudioEngine {
        public final List<Integer> notes = new ArrayList<>();

        @Override
        public void start() {
        }

        @Override
        public void setTimbre(Timbre timbre) {
        }

        @Override
        public Timbre getTimbre() {
            return Timbre.PIANO;
        }

        @Override
        public void setReverbPercent(int percent) {
        }

        @Override
        public int getReverbPercent() {
            return 20;
        }

        @Override
        public void playNote(int midi, double durationSeconds) {
            notes.add(midi);
        }

        @Override
        public void playChord(int[] midiNotes, double durationSeconds, boolean arpeggio) {
        }

        @Override
        public void playSuccessChime() {
        }

        @Override
        public void playClick(boolean accent) {
        }

        @Override
        public boolean isHardwareAvailable() {
            return false;
        }

        @Override
        public void close() {
        }
    }

    /** Must run on the event dispatch thread. */
    public static MainFrame build(AppController controller) {
        StudioTheme.apply(controller.getThemePreset());
        MainFrame frame = new MainFrame(controller);
        VoicingLabApp.registerAllViews(frame, controller);
        frame.selectMode(controller.getCurrentMode());
        return frame;
    }

    /** Depth-first search of the button whose accessible name or text is {@code name}. */
    public static AbstractButton findButton(Container root, String name) {
        for (Component c : root.getComponents()) {
            if (c instanceof AbstractButton b && c.isVisible()
                    && (name.equals(b.getAccessibleContext().getAccessibleName()) || name.equals(b.getToolTipText()))) {
                return b;
            }
            if (c instanceof Container inner) {
                AbstractButton found = findButton(inner, name);
                if (found != null && found.isShowing()) {
                    return found;
                }
            }
        }
        return null;
    }

    public static void main(String[] args) throws Exception {
        Path out = Path.of("target", "shots");
        Files.createDirectories(out);
        int status = 0;
        try {
            for (String spec : args.length == 0 ? DEFAULT_SHOTS : args) {
                shoot(spec, out);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            status = 1;
        }
        // The event dispatch thread would keep the JVM alive.
        System.exit(status);
    }

    /** Every shared component and marker state on one screen, shown in place of a mode. */
    @SuppressWarnings("serial")
    private static final class Gallery extends JPanel implements ModeView {
        private final PianoDockPanel dock;
        private final StudioComponents.Dropdown<String> dropdown;

        private Gallery(PianoDockPanel dock) {
            super(new GridLayout(1, 2, 24, 0));
            this.dock = dock;
            setBackground(StudioTheme.BG);
            setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));
            List<String> modules = new ArrayList<>();
            for (int i = 1; i <= 14; i++) {
                modules.add(i + ". Módulo de exemplo");
            }
            dropdown = StudioComponents.dropdown(modules, 2, m -> m, m -> {
            }).setDetail(m -> "4 acordes").setMaxVisibleRows(6);
            dropdown.setToolTipText("Escolher o módulo");

            Box left = Box.createVerticalBox();
            JPanel line = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            line.setBackground(StudioTheme.BG);
            line.add(dropdown);
            line.add(StudioComponents.progressDashes(3, 10));
            line.add(StudioComponents.progressDots(1, 3));
            left.add(line);
            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 10));
            buttons.setBackground(StudioTheme.BG);
            buttons.add(StudioComponents.primaryButton("Ouvir", null));
            buttons.add(StudioComponents.studioButton("Nota por nota", null));
            buttons.add(StudioComponents.ghostButton("Pular", null));
            left.add(buttons);
            add(left);

            Box right = Box.createVerticalBox();
            StudioComponents.RequirementRow memory = StudioComponents.requirementRow("De memória", 3, 3, "Monte sem ver as notas", null);
            memory.setRowSelected(true);
            right.add(memory);
            right.add(Box.createVerticalStrut(6));
            right.add(StudioComponents.requirementRow("Numa progressão", 1, 2, "Toque três acordes em sequência", null));
            right.add(Box.createVerticalStrut(6));
            right.add(StudioComponents.exampleRow("A 2 de C", "D ao lado da tônica", null));
            right.add(Box.createVerticalStrut(6));
            right.add(StudioComponents.exampleRow("A 9 de C", "D depois da oitava", null));
            right.add(Box.createVerticalGlue());
            add(right);
        }

        @Override
        public JComponent getHeaderSubComponent() {
            return null;
        }

        @Override
        public void refresh() {
        }

        @Override
        public void onModeHidden() {
        }

        @Override
        public void onModeShown() {
            dock.showMarks(List.of(
                    new Mark(41, "b13", "F", MarkState.LEFT), new Mark(48, "1", "C", MarkState.LEFT),
                    new Mark(49, "b9", "Db", MarkState.LEFT), new Mark(50, "9", "D", MarkState.LEFT),
                    new Mark(51, "#9", "D#", MarkState.LEFT), new Mark(59, null, "fora", MarkState.WRONG),
                    new Mark(64, "3", "E", MarkState.RIGHT), new Mark(66, "#11", "F#", MarkState.RIGHT),
                    new Mark(67, null, "G", MarkState.NEUTRAL), new Mark(76, "7M", "E", MarkState.RIGHT)
            ), Set.of(55, 61, 71));
        }
    }

    private static void shoot(String spec, Path out) throws Exception {
        String[] parts = spec.split(":");
        String[] size = parts[2].split("x");
        if (parts.length > 4) {
            StudioTheme.setButtonShape(ButtonShape.fromName(parts[4]));
        }
        if (parts.length > 5) {
            StudioTheme.setFontChoice(FontChoice.fromName(parts[5]));
        }
        Path state = Files.createTempDirectory("shots").resolve("state.json");
        String saved = System.getProperty("shots.state");
        if (saved != null) {
            Files.copy(Path.of(saved), state);
        }
        AppController controller = new AppController(new StateRepository(state), new SilentAudio());
        MainFrame[] frame = new MainFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            controller.setThemePreset(ThemePreset.valueOf(parts[1]));
            frame[0] = build(controller);
            frame[0].setSize(Integer.parseInt(size[0]), Integer.parseInt(size[1]));
            frame[0].setVisible(true);
            if ("GALLERY".equals(parts[0])) {
                frame[0].registerView(ModeId.THEORY, new Gallery(frame[0].getPianoDock()));
                frame[0].selectMode(ModeId.THEORY);
            } else {
                frame[0].selectMode(ModeId.valueOf(parts[0]));
            }
        });
        Thread.sleep(500);
        if (parts.length > 3 && !parts[3].isEmpty()) {
            for (String action : parts[3].split(">")) {
                SwingUtilities.invokeAndWait(() -> {
                    if (action.startsWith("@")) {
                        controller.dispatchNoteOn(Integer.parseInt(action.substring(1)), 100);
                    } else {
                        findButton(frame[0].getRootPane(), action).doClick();
                    }
                });
                Thread.sleep(300);
            }
        }
        SwingUtilities.invokeAndWait(() -> {
            Component root = frame[0].getRootPane();
            BufferedImage image = new BufferedImage(root.getWidth(), root.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            root.printAll(g);
            g.dispose();
            try {
                String file = spec.replaceAll("[^A-Za-z0-9]+", "-") + ".png";
                ImageIO.write(image, "png", out.resolve(file).toFile());
            } catch (java.io.IOException ex) {
                throw new java.io.UncheckedIOException(ex);
            }
            frame[0].detachForRebuild();
        });
        controller.close();
    }
}
