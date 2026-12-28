package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.audio.Timbre;
import com.ericlopes.voicinglab.persistence.AppState;
import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.NotationStyle;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.VoicingStyle;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Contents of the four header popovers: MIDI, sound, on-screen keyboard and appearance.
 */
final class SettingsPanels {

    private static final int WIDTH = 330;
    private static final List<String> PREFERRED_STYLES = List.of(
            "Nenhum", "Pop", "Worship", "Gospel", "Neo-Soul", "Lo-Fi",
            "Jazz", "Bossa", "MPB", "Blues", "Balada", "Trilha"
    );

    private SettingsPanels() {
    }

    // --- MIDI ---

    static JComponent midi(AppController controller) {
        JPanel body = body("Teclado MIDI");
        boolean connected = controller.isMidiConnected();
        body.add(StudioComponents.wrappedText(
                connected
                        ? "Conectado: " + String.join(", ", controller.getMidiDeviceNames())
                        : "Conecte um teclado pelo USB e toque as respostas nele.",
                StudioTheme.FONT_UI, StudioTheme.FG, WIDTH));
        body.add(StudioComponents.gap(12));

        JLabel status = StudioComponents.plainLabel(" ", StudioTheme.FONT_UI_SM, StudioTheme.MUTED);
        JButton action = connected
                ? StudioComponents.studioButton("Desconectar", null)
                : StudioComponents.primaryButton("Procurar teclado MIDI", null);
        action.addActionListener(e -> {
            // On success the MIDI status listener of the frame rebuilds this panel.
            if (controller.isMidiConnected()) {
                controller.disconnectMidi();
            } else if (controller.connectMidi().isEmpty()) {
                status.setText("Nenhum teclado encontrado. Ligue o cabo e tente de novo.");
            }
        });
        stretch(action);
        body.add(action);
        body.add(StudioComponents.gap(6));
        stretch(status);
        body.add(status);
        body.add(StudioComponents.gap(6));
        body.add(StudioComponents.wrappedText(
                "Sem MIDI, use as letras: Z até M tocam C3 a B3, Q até U tocam C4 a B4.",
                StudioTheme.FONT_UI_SM, StudioTheme.MUTED, WIDTH));
        return body;
    }

    // --- Sound and chord symbols ---

    static JComponent sound(AppController controller, Component dialogParent) {
        JPanel body = body("Som e cifra");

        choice(body, "Timbre", List.of("Piano", "Rhodes", "Felt", "Pad"), controller.getTimbre().ordinal(), idx -> {
            controller.setTimbre(Timbre.values()[idx]);
            playSample(controller);
        });

        JLabel reverbLabel = caption("Reverb " + controller.getReverbPercent() + "%");
        body.add(reverbLabel);
        JSlider reverb = new JSlider(AppState.MIN_REVERB_PERCENT, AppState.MAX_REVERB_PERCENT, controller.getReverbPercent());
        reverb.getAccessibleContext().setAccessibleName("Reverb");
        reverb.addChangeListener(e -> {
            reverbLabel.setText("Reverb " + reverb.getValue() + "%");
            if (reverb.getValueIsAdjusting()) {
                controller.setReverbPercentLive(reverb.getValue());
            } else {
                controller.setReverbPercent(reverb.getValue());
            }
        });
        stretch(reverb);
        body.add(reverb);
        body.add(StudioComponents.gap(12));

        body.add(soundFont(controller, dialogParent));
        body.add(StudioComponents.gap(12));

        choice(body, "Acordes", List.of("Juntos", "Arpejados"), controller.isArpeggio() ? 1 : 0, idx -> {
            controller.setArpeggio(idx == 1);
            playSample(controller);
        });
        choice(body, "Cifra", List.of("Brasil", "EUA", "Jazz"), controller.getNotationStyle().ordinal(),
                idx -> controller.setNotationStyle(NotationStyle.values()[idx]));
        choice(body, "Acidentes", List.of("Bemóis", "Sustenidos"),
                controller.getAccidentalMode() == AccidentalMode.SHARP ? 1 : 0,
                idx -> controller.setAccidentalMode(idx == 1 ? AccidentalMode.SHARP : AccidentalMode.FLAT));

        body.add(caption("Estilo preferido"));
        StudioComponents.Dropdown<String> style = StudioComponents.dropdown(
                PREFERRED_STYLES, PREFERRED_STYLES.indexOf(controller.getPreferredStyle()), s -> s,
                controller::setPreferredStyle);
        style.getAccessibleContext().setAccessibleName("Estilo preferido");
        style.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(style);
        return body;
    }

    private static JComponent soundFont(AppController controller, Component dialogParent) {
        JPanel box = new JPanel(new BorderLayout(8, 6));
        box.setBackground(StudioTheme.CARD);
        box.add(caption("SoundFont (.sf2 ou .dls)"), BorderLayout.NORTH);
        JLabel name = StudioComponents.plainLabel(
                controller.getSoundFontDisplayName(), StudioTheme.FONT_UI, StudioTheme.FG);
        box.add(name, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        buttons.setBackground(StudioTheme.CARD);
        JButton load = StudioComponents.studioButton("Carregar", null);
        JButton clear = StudioComponents.studioButton("Remover", null);
        clear.setVisible(controller.isSoundFontLoaded());
        load.addActionListener(e -> chooseSoundFont(controller, dialogParent, name, clear));
        clear.addActionListener(e -> {
            controller.clearSoundFont();
            name.setText(controller.getSoundFontDisplayName());
            clear.setVisible(false);
        });
        buttons.add(load);
        buttons.add(clear);
        box.add(buttons, BorderLayout.EAST);
        stretch(box);
        return box;
    }

    private static void chooseSoundFont(AppController controller, Component parent, JLabel name, JButton clear) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Selecionar SoundFont (.sf2 ou .dls)");
        chooser.setFileFilter(new FileNameExtensionFilter("SoundFont (*.sf2, *.dls)", "sf2", "dls"));
        chooser.setAcceptAllFileFilterUsed(false);
        if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION || chooser.getSelectedFile() == null) {
            return;
        }
        Path path = chooser.getSelectedFile().toPath();
        name.setText("Carregando...");
        controller.loadSoundFontAsync(path, error -> {
            name.setText(controller.getSoundFontDisplayName());
            clear.setVisible(controller.isSoundFontLoaded());
            if (error == null) {
                controller.showToast("SoundFont carregado: " + controller.getSoundFontDisplayName());
            } else {
                // Plain label: the message can quote the file name.
                JOptionPane.showMessageDialog(
                        parent,
                        StudioComponents.wrappedText("Não foi possível carregar o SoundFont.\n" + error,
                                StudioTheme.FONT_UI, StudioTheme.FG, 360),
                        "SoundFont",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        });
    }

    private static void playSample(AppController controller) {
        controller.playChord(VoicingEngine.applyVoicing(
                controller.getKeyPc(), ChordQuality.MAJ9, VoicingStyle.ABERTO,
                controller.getAccidentalMode(), controller.getNotationStyle(), "I", null));
    }

    // --- On-screen keyboard ---

    static JComponent keyboard(AppController controller, PianoDockPanel dock) {
        JPanel body = body("Teclado na tela");
        choice(body, "Piano", List.of("Mostrar", "Esconder"), dock.isCollapsed() ? 1 : 0,
                idx -> dock.setCollapsed(idx == 1));
        choice(body, "Nomes nas teclas", List.of("Só as tocadas", "Todas"), controller.isShowPianoNotes() ? 1 : 0,
                idx -> controller.setShowPianoNotes(idx == 1));
        choice(body, "Letras do teclado do PC", List.of("Esconder", "Mostrar"), controller.isShowPianoQwerty() ? 1 : 0,
                idx -> controller.setShowPianoQwerty(idx == 1));

        body.add(caption("Atalhos"));
        String[][] rows = {
                {"Espaço", "Ouvir ou parar"},
                {"\u2191 \u2193", "Subir ou descer o tom"},
                {"\u2190 \u2192", "Acorde anterior ou próximo"},
                {"Shift+V", "Trocar a abertura nas Aulas"},
                {"Shift+R", "Esconder as notas nas Aulas"},
                {"Esc", "Fechar, sair do Zen ou parar"}
        };
        JPanel grid = new JPanel(new GridLayout(rows.length, 1, 0, 4));
        grid.setBackground(StudioTheme.CARD);
        for (String[] row : rows) {
            JPanel line = new JPanel(new BorderLayout(10, 0));
            line.setBackground(StudioTheme.CARD);
            JLabel key = StudioComponents.plainLabel(row[0], StudioTheme.FONT_MONO_BOLD, StudioTheme.FG);
            key.setPreferredSize(new Dimension(70, 20));
            line.add(key, BorderLayout.WEST);
            line.add(StudioComponents.plainLabel(row[1], StudioTheme.FONT_UI_SM, StudioTheme.MUTED), BorderLayout.CENTER);
            grid.add(line);
        }
        stretch(grid);
        body.add(grid);
        return body;
    }

    // --- Appearance ---

    static JComponent appearance(AppController controller) {
        JPanel body = body("Aparência");

        JPanel themes = new JPanel(new GridLayout(2, 3, 6, 6));
        themes.setBackground(StudioTheme.CARD);
        for (ThemePreset preset : ThemePreset.values()) {
            themes.add(new ThemeTile(preset, preset == controller.getThemePreset(),
                    () -> controller.setThemePreset(preset)));
        }
        stretch(themes);
        body.add(themes);
        body.add(StudioComponents.gap(12));

        List<FontChoice> fonts = FontChoice.available();
        JPanel fontList = new JPanel(new GridLayout(fonts.size(), 1, 0, 2));
        fontList.setBackground(StudioTheme.CARD);
        for (FontChoice choice : fonts) {
            fontList.add(new FontRow(choice, choice == StudioTheme.fontChoice(), () -> {
                StudioTheme.setFontChoice(choice);
                controller.setFontId(choice.name());
                controller.refreshAppearance();
            }));
        }
        stretch(fontList);
        body.add(fontList);
        body.add(StudioComponents.gap(12));

        List<ButtonShape> shapes = List.of(ButtonShape.values());
        choice(body, "Botões", shapes.stream().map(ButtonShape::label).toList(),
                shapes.indexOf(StudioTheme.buttonShape()), idx -> {
                    StudioTheme.setButtonShape(shapes.get(idx));
                    controller.setButtonShape(shapes.get(idx).id());
                    controller.refreshAppearance();
                });
        choice(body, "Modo Zen, sem cabeçalho (Esc para sair)", List.of("Desligado", "Ligado"),
                controller.isZenMode() ? 1 : 0, idx -> controller.setZenMode(idx == 1));
        return body;
    }

    @SuppressWarnings("serial")
    private static final class ThemeTile extends StudioComponents.RoundedButton {
        private final ThemePreset preset;

        private ThemeTile(ThemePreset preset, boolean active, Runnable onPick) {
            super(preset.label());
            this.preset = preset;
            setFont(StudioTheme.FONT_UI_SM);
            setForeground(StudioTheme.FG);
            setBackground(StudioTheme.CARD);
            setOutlineColor(active ? StudioTheme.FG : null);
            setBorder(BorderFactory.createEmptyBorder(48, 4, 7, 4));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName("Tema " + preset.label());
            StudioComponents.markSelected(this, active);
            hover(this);
            addActionListener(e -> onPick.run());
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int x = 6;
                int y = 6;
                int w = getWidth() - 12;
                int h = 38;
                int arc = Math.min(12, StudioTheme.CONTROL_ARC);
                g2.setColor(preset.bg());
                g2.fillRoundRect(x, y, w, h, arc, arc);
                g2.setColor(preset.border());
                g2.drawRoundRect(x, y, w - 1, h - 1, arc, arc);
                g2.setColor(preset.card());
                g2.fillRoundRect(x + 7, y + 7, w - 52, h - 14, 5, 5);
                bar(g2, x + w - 41, y + 7, h - 14, preset.primary());
                bar(g2, x + w - 29, y + 14, h - 21, preset.leftHand());
                bar(g2, x + w - 17, y + 20, h - 27, preset.rightHand());
            } finally {
                g2.dispose();
            }
        }

        private static void bar(Graphics2D g2, int x, int y, int h, Color color) {
            g2.setColor(color);
            g2.fillRoundRect(x, y, 9, h, 4, 4);
        }
    }

    @SuppressWarnings("serial")
    private static final class FontRow extends StudioComponents.RoundedButton {
        private FontRow(FontChoice choice, boolean active, Runnable onPick) {
            super(choice.label());
            setLayout(new BorderLayout());
            setFont(new Font(choice.family(), Font.BOLD, 14));
            setForeground(StudioTheme.FG);
            setHorizontalAlignment(SwingConstants.LEFT);
            setBackground(active ? StudioTheme.ACCENT : StudioTheme.CARD);
            setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName("Fonte " + choice.label());
            StudioComponents.markSelected(this, active);
            add(StudioComponents.plainLabel(choice.description(), StudioTheme.FONT_UI_SM, StudioTheme.MUTED), BorderLayout.EAST);
            if (!active) {
                hover(this);
            }
            addActionListener(e -> onPick.run());
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(WIDTH, StudioTheme.CONTROL_HEIGHT);
        }
    }

    // --- Shared pieces ---

    private static void hover(JButton b) {
        b.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                b.setBackground(StudioTheme.ACCENT);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                b.setBackground(StudioTheme.CARD);
            }
        });
    }

    private static JPanel body(String title) {
        JPanel body = StudioComponents.popoverBody();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        JLabel heading = StudioComponents.plainLabel(title, StudioTheme.FONT_TITLE, StudioTheme.FG);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(heading);
        JPanel ruler = new JPanel();
        ruler.setBackground(StudioTheme.CARD);
        ruler.setPreferredSize(new Dimension(WIDTH, 12));
        stretch(ruler);
        body.add(ruler);
        return body;
    }

    private static void choice(
            JPanel body, String label, List<String> options, int active, IntConsumer onSelect
    ) {
        body.add(caption(label));
        JComponent group = StudioComponents.segmentedGroup(options, active, onSelect);
        group.getAccessibleContext().setAccessibleName(label);
        stretch(group);
        body.add(group);
        body.add(StudioComponents.gap(12));
    }

    private static JLabel caption(String text) {
        JLabel l = StudioComponents.plainLabel(text, StudioTheme.FONT_UI_SM, StudioTheme.MUTED);
        l.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private static void stretch(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
    }
}
