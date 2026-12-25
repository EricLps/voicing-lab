package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ModeId;
import com.ericlopes.voicinglab.theory.NoteName;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.VoicingStyle;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Primary desktop shell: 52px IconRail, 48px non-wrapping TopBar, CardLayout view stage,
 * and permanent bottom PianoDockPanel.
 */
@SuppressWarnings("serial")
public final class MainFrame extends JFrame {

    private final AppController controller;
    private final JPanel iconRail;
    private final JPanel topBar;
    private final JPanel stagePanel;
    private final CardLayout stageLayout;
    private final PianoDockPanel pianoDock;

    private final Map<ModeId, JButton> railButtons = new EnumMap<>(ModeId.class);
    private final Map<ModeId, JScrollPane> cardWrappers = new EnumMap<>(ModeId.class);
    private final Map<ModeId, ModeView> views = new EnumMap<>(ModeId.class);

    private final JLabel modeTitleLabel;
    private final JLabel slashSeparator;
    private final JPanel headerSubSlot;
    private final JButton keyCircleBtn;
    private final JButton audioBtn;
    private final JButton themeBtn;
    private final JButton midiBtn;
    private final MidiLedDot midiLed;
    private final JButton zenBtn;

    private final StudioComponents.CircleOfFifthsPopup cofPopup;
    private final StudioComponents.AudioNotationPopup audioPopup;
    private final StudioComponents.ThemePopup themePopup;
    private StudioComponents.GuideDialog guideDialog;

    private final JLabel toastLabel;
    private final Timer toastTimer;
    private final KeyEventDispatcher keyDispatcher;
    private final Set<Integer> pressedKeyCodes = new HashSet<>();

    private final Runnable stateListener;
    private final Runnable midiStatusListener;
    private Runnable onCleanDispose;
    private boolean disposedCleanly;

    public MainFrame(AppController controller) {
        super("Voicing Lab");
        this.controller = Objects.requireNonNull(controller, "controller");

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setSize(new Dimension(1280, 800));
        setMinimumSize(new Dimension(980, 680));
        getContentPane().setBackground(StudioTheme.BG);
        getRootPane().putClientProperty("JRootPane.titleBarBackground", StudioTheme.SIDEBAR);
        getRootPane().putClientProperty("JRootPane.titleBarForeground", StudioTheme.FG);

        JPanel shell = new JPanel(new BorderLayout());
        shell.setBackground(StudioTheme.BG);

        // --- West: 52px IconRail ---
        iconRail = buildIconRail();
        shell.add(iconRail, BorderLayout.WEST);

        // --- Center area: TopBar + CardLayout stage ---
        JPanel mainColumn = new JPanel(new BorderLayout());
        mainColumn.setBackground(StudioTheme.CONTENT);

        cofPopup = new StudioComponents.CircleOfFifthsPopup(controller);
        audioPopup = new StudioComponents.AudioNotationPopup(controller, this);
        themePopup = new StudioComponents.ThemePopup(controller);

        topBar = new JPanel(new BorderLayout(12, 0));
        topBar.setBackground(StudioTheme.SIDEBAR);
        topBar.setPreferredSize(new Dimension(0, StudioTheme.TOPBAR_HEIGHT));
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, StudioTheme.BORDER),
                BorderFactory.createEmptyBorder(0, 14, 0, 12)
        ));

        // TopBar left
        JPanel topLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 10));
        topLeft.setBackground(StudioTheme.SIDEBAR);

        modeTitleLabel = new JLabel(controller.getCurrentMode().label());
        modeTitleLabel.setFont(StudioTheme.FONT_TITLE);
        modeTitleLabel.setForeground(StudioTheme.FG);
        topLeft.add(modeTitleLabel);

        JButton helpBtn = StudioComponents.iconButton(
                StudioIcons.help(StudioTheme.MUTED),
                "Guia do modo atual"
        );
        helpBtn.setPreferredSize(new Dimension(26, 26));
        helpBtn.addActionListener(e -> openGuide(0));
        topLeft.add(helpBtn);

        slashSeparator = new JLabel("/");
        slashSeparator.setFont(StudioTheme.FONT_TITLE);
        slashSeparator.setForeground(StudioTheme.BORDER_STRONG);
        slashSeparator.setVisible(false);
        topLeft.add(slashSeparator);

        headerSubSlot = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        headerSubSlot.setBackground(StudioTheme.SIDEBAR);
        topLeft.add(headerSubSlot);
        topBar.add(topLeft, BorderLayout.WEST);

        // TopBar right (non-wrapping controls)
        JPanel topRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 10));
        topRight.setBackground(StudioTheme.SIDEBAR);

        // Key stepper (- | C | +)
        StudioComponents.RoundedPanel keyStepper = new StudioComponents.RoundedPanel(new FlowLayout(FlowLayout.LEFT, 0, 0), StudioTheme.CONTROL_ARC);
        keyStepper.setBackground(StudioTheme.CARD);
        keyStepper.setBorderColor(StudioTheme.BORDER);
        keyStepper.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));

        JButton keyDownBtn = stepperButton(StudioIcons.minus(StudioTheme.MUTED), "Transpor -1 semitom");
        keyDownBtn.addActionListener(e -> controller.transposeKey(-1));

        keyCircleBtn = new StudioComponents.RoundedButton(NoteName.format(controller.getKeyPc(), controller.getAccidentalMode()));
        keyCircleBtn.setFont(StudioTheme.FONT_UI_BOLD);
        keyCircleBtn.setForeground(StudioTheme.FG);
        keyCircleBtn.setBackground(StudioTheme.CARD);
        if (keyCircleBtn instanceof StudioComponents.RoundedButton krb) {
            krb.setFilled(false);
            krb.setOutlineColor(null);
        }
        keyCircleBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        keyCircleBtn.setPreferredSize(new Dimension(44, 28));
        keyCircleBtn.setToolTipText("Abrir Ciclo de Quintas");
        keyCircleBtn.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 1, StudioTheme.BORDER));
        keyCircleBtn.addActionListener(e -> {
            cofPopup.refreshFromController();
            cofPopup.show(keyCircleBtn, keyCircleBtn.getWidth() - cofPopup.getPreferredSize().width + 44, keyCircleBtn.getHeight() + 4);
        });

        JButton keyUpBtn = stepperButton(StudioIcons.plus(StudioTheme.MUTED), "Transpor +1 semitom");
        keyUpBtn.addActionListener(e -> controller.transposeKey(1));

        keyStepper.add(keyDownBtn);
        keyStepper.add(keyCircleBtn);
        keyStepper.add(keyUpBtn);
        topRight.add(keyStepper);

        // Audio & Notation button
        audioBtn = StudioComponents.studioButton(
                controller.getTimbre().getLabel(),
                StudioIcons.chevD(StudioTheme.MUTED)
        );
        audioBtn.setHorizontalTextPosition(SwingConstants.LEFT);
        audioBtn.setPreferredSize(new Dimension(96, 32));
        audioBtn.setToolTipText("Áudio, timbre, reverb, SoundFont e cifragem");
        audioBtn.addActionListener(e -> {
            audioPopup.refreshFromController();
            int popupW = audioPopup.getPreferredSize().width;
            audioPopup.show(audioBtn, audioBtn.getWidth() - popupW, audioBtn.getHeight() + 4);
        });
        topRight.add(audioBtn);

        // Theme switcher button (friendly labeled pill)
        themeBtn = StudioComponents.studioButton("Tema", StudioIcons.palette(StudioTheme.PRIMARY));
        themeBtn.setPreferredSize(new Dimension(88, 34));
        themeBtn.setToolTipText("Trocar tema e cores");
        themeBtn.addActionListener(e -> {
            themePopup.refreshFromController();
            int popupW = themePopup.getPreferredSize().width;
            themePopup.show(themeBtn, themeBtn.getWidth() - popupW, themeBtn.getHeight() + 6);
        });
        topRight.add(themeBtn);

        // MIDI button with flat status LED
        midiLed = new MidiLedDot();
        midiBtn = StudioComponents.studioButton("MIDI", midiLed);
        midiBtn.setPreferredSize(new Dimension(82, 32));
        midiBtn.setToolTipText("Conectar ou desconectar teclado MIDI");
        midiBtn.addActionListener(e -> toggleMidi());
        topRight.add(midiBtn);

        // Zen toggle button
        zenBtn = StudioComponents.iconButton(StudioIcons.zen(StudioTheme.MUTED), "Modo Zen (Esc para sair)");
        zenBtn.setPreferredSize(new Dimension(32, 32));
        zenBtn.addActionListener(e -> controller.setZenMode(!controller.isZenMode()));
        topRight.add(zenBtn);

        topBar.add(topRight, BorderLayout.EAST);
        mainColumn.add(topBar, BorderLayout.NORTH);

        // CardLayout stage with placeholders for all 10 modes
        stageLayout = new CardLayout();
        stagePanel = new JPanel(stageLayout);
        stagePanel.setBackground(StudioTheme.CONTENT);
        for (ModeId mode : ModeId.values()) {
            PlaceholderView placeholder = new PlaceholderView(mode, controller);
            JScrollPane scroll = wrapView(placeholder);
            cardWrappers.put(mode, scroll);
            views.put(mode, placeholder);
            stagePanel.add(scroll, mode.name());
        }
        mainColumn.add(stagePanel, BorderLayout.CENTER);
        shell.add(mainColumn, BorderLayout.CENTER);

        // --- South: Permanent PianoDockPanel ---
        pianoDock = new PianoDockPanel();
        pianoDock.setAccidentalMode(controller.getAccidentalMode());
        pianoDock.setShowNotes(controller.isShowPianoNotes());
        pianoDock.setShowQwerty(controller.isShowPianoQwerty());
        pianoDock.setCallbacks(
                midi -> {
                    pianoDock.setPressedKey(midi, true);
                    controller.playNote(midi, 1.1);
                    ModeView active = views.get(controller.getCurrentMode());
                    if (active != null) {
                        active.onMidiNoteOn(midi, 100);
                    }
                },
                midi -> {
                    pianoDock.setPressedKey(midi, false);
                    ModeView active = views.get(controller.getCurrentMode());
                    if (active != null) {
                        active.onMidiNoteOff(midi);
                    }
                },
                controller::setShowPianoNotes,
                controller::setShowPianoQwerty
        );
        shell.add(pianoDock, BorderLayout.SOUTH);

        setContentPane(shell);

        // --- Lightweight non-blocking toast pill overlay on layered pane ---
        toastLabel = new JLabel("", SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    StudioTheme.applyHints(g2);
                    int arc = getHeight();
                    g2.setColor(StudioTheme.CARD);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
                    g2.setColor(StudioTheme.PRIMARY);
                    g2.setStroke(StudioTheme.STROKE_1);
                    g2.drawRoundRect(0, 0, Math.max(1, getWidth() - 1), Math.max(1, getHeight() - 1), arc, arc);
                } finally {
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        toastLabel.putClientProperty("html.disable", Boolean.TRUE);
        toastLabel.setFont(StudioTheme.FONT_UI_BOLD);
        toastLabel.setForeground(StudioTheme.FG);
        toastLabel.setBackground(StudioTheme.CARD);
        toastLabel.setOpaque(false);
        toastLabel.setVisible(false);
        toastLabel.setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 18));
        JLayeredPane layered = getLayeredPane();
        layered.add(toastLabel, JLayeredPane.POPUP_LAYER);

        toastTimer = new Timer(2200, e -> toastLabel.setVisible(false));
        toastTimer.setRepeats(false);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (toastLabel.isVisible()) {
                    positionToast();
                }
            }
        });

        // --- Wire AppController callbacks ---
        stateListener = this::syncFromController;
        midiStatusListener = this::syncMidiButton;
        controller.setModeNavigator(this::selectMode);
        controller.setToastHandler(this::showToast);
        controller.setActiveViewSupplier(() -> views.get(controller.getCurrentMode()));
        controller.addStateListener(stateListener);
        controller.addMidiStatusListener(midiStatusListener);

        // --- Global KeyEventDispatcher ---
        keyDispatcher = this::dispatchGlobalKey;
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keyDispatcher);

        // --- Clean shutdown ---
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                shutdownAndDispose();
            }
        });

        // Activate initial mode and show sample voicing on the dock
        selectMode(controller.getCurrentMode());
        syncFromController();
        syncMidiButton();

        VoicedChord welcome = VoicingEngine.applyVoicing(
                controller.getKeyPc(),
                ChordQuality.MAJ9,
                VoicingStyle.ABERTO,
                controller.getAccidentalMode(),
                controller.getNotationStyle(),
                "I",
                null
        );
        pianoDock.setActiveChord(welcome, welcome.symbol() + "  ·  " + welcome.formula());

        setLocationRelativeTo(null);
    }

    /**
     * Replaces the panel for {@code id} with a real Stage 4 {@link ModeView}.
     * If {@code view} is a {@link JComponent}, it is placed directly into the mode's scroll pane.
     */
    public void registerView(ModeId id, ModeView view) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(view, "view");
        if (!(view instanceof JComponent component)) {
            throw new IllegalArgumentException("ModeView must extend JComponent: " + view.getClass().getName());
        }
        ModeView old = views.get(id);
        if (old != null && id == controller.getCurrentMode()) {
            old.onModeHidden();
        }
        views.put(id, view);
        JScrollPane wrapper = cardWrappers.get(id);
        if (wrapper != null) {
            wrapper.setViewportView(component);
            wrapper.revalidate();
            wrapper.repaint();
        }
        if (id == controller.getCurrentMode()) {
            updateHeaderSubSlot(view);
            view.refresh();
            view.onModeShown();
        }
    }

    public PianoDockPanel getPianoDock() {
        return pianoDock;
    }

    public void setOnCleanDispose(Runnable onCleanDispose) {
        this.onCleanDispose = onCleanDispose;
    }

    public void selectMode(ModeId mode) {
        if (mode == null) {
            return;
        }
        ModeId prev = controller.getCurrentMode();
        ModeView prevView = views.get(prev);
        if (prevView != null && prev != mode) {
            prevView.onModeHidden();
        }

        controller.setCurrentModeInternal(mode);
        stageLayout.show(stagePanel, mode.name());
        modeTitleLabel.setText(mode.label());

        for (Map.Entry<ModeId, JButton> entry : railButtons.entrySet()) {
            boolean active = entry.getKey() == mode;
            JButton b = entry.getValue();
            b.putClientProperty("voicinglab.toggleOn", Boolean.valueOf(active));
            b.setIcon(StudioIcons.forMode(entry.getKey(), 18, active ? StudioTheme.PRIMARY : StudioTheme.MUTED));
            Color activeBg = StudioTheme.surfaceTint(StudioTheme.SIDEBAR, StudioTheme.PRIMARY, 0.18f);
            b.setBackground(active ? activeBg : StudioTheme.SIDEBAR);
            if (b instanceof StudioComponents.RoundedButton rb) {
                rb.setFilled(active);
                rb.setOutlineColor(null);
            }
        }

        ModeView activeView = views.get(mode);
        updateHeaderSubSlot(activeView);
        if (activeView != null) {
            activeView.refresh();
            activeView.onModeShown();
        }
        if (guideDialog != null && guideDialog.isVisible()) {
            guideDialog.refreshCurrentMode();
        }
    }

    public void showToast(String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        toastLabel.setText(message);
        toastLabel.setVisible(true);
        positionToast();
        toastTimer.restart();
    }

    private void positionToast() {
        Dimension pref = toastLabel.getPreferredSize();
        int x = (getLayeredPane().getWidth() - pref.width) / 2;
        int y = StudioTheme.TOPBAR_HEIGHT + 14;
        toastLabel.setBounds(Math.max(12, x), y, pref.width, pref.height);
    }

    private JPanel buildIconRail() {
        JPanel rail = new JPanel();
        rail.setLayout(new BoxLayout(rail, BoxLayout.Y_AXIS));
        rail.setBackground(StudioTheme.SIDEBAR);
        rail.setPreferredSize(new Dimension(StudioTheme.RAIL_WIDTH, 0));
        rail.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, StudioTheme.BORDER));

        rail.add(Box.createVerticalStrut(10));
        JLabel logo = new JLabel(StudioIcons.logoBars(28));
        logo.setAlignmentX(Component.CENTER_ALIGNMENT);
        logo.setToolTipText("Voicing Lab");
        rail.add(logo);
        rail.add(Box.createVerticalStrut(14));

        ModeId[] modes = ModeId.values();
        for (int i = 0; i < modes.length; i++) {
            ModeId mode = modes[i];
            if (i == 5) {
                rail.add(Box.createVerticalStrut(6));
                JPanel hairline = new JPanel();
                hairline.setBackground(StudioTheme.BORDER);
                hairline.setPreferredSize(new Dimension(28, 1));
                hairline.setMaximumSize(new Dimension(28, 1));
                hairline.setAlignmentX(Component.CENTER_ALIGNMENT);
                rail.add(hairline);
                rail.add(Box.createVerticalStrut(6));
            }
            StudioComponents.RoundedButton btn = new StudioComponents.RoundedButton(StudioIcons.forMode(mode, 18, StudioTheme.MUTED));
            btn.setToolTipText(mode.label());
            btn.setArc(20);
            btn.setFilled(false);
            btn.setOutlineColor(null);
            btn.setBackground(StudioTheme.SIDEBAR);
            btn.setBorder(BorderFactory.createEmptyBorder());
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btn.setPreferredSize(new Dimension(42, 38));
            btn.setMaximumSize(new Dimension(42, 38));
            btn.setAlignmentX(Component.CENTER_ALIGNMENT);
            btn.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseEntered(java.awt.event.MouseEvent e) {
                    if (!Boolean.TRUE.equals(btn.getClientProperty("voicinglab.toggleOn"))) {
                        btn.setFilled(true);
                        btn.setBackground(StudioTheme.ACCENT);
                    }
                }

                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    if (!Boolean.TRUE.equals(btn.getClientProperty("voicinglab.toggleOn"))) {
                        btn.setFilled(false);
                        btn.setBackground(StudioTheme.SIDEBAR);
                    }
                }
            });
            btn.addActionListener(e -> controller.switchMode(mode));
            railButtons.put(mode, btn);
            rail.add(btn);
            rail.add(Box.createVerticalStrut(4));
        }

        rail.add(Box.createVerticalGlue());

        StudioComponents.RoundedButton guideBtn = new StudioComponents.RoundedButton(StudioIcons.guideBook(StudioTheme.MUTED));
        guideBtn.setToolTipText("Guia de estudo");
        guideBtn.setArc(20);
        guideBtn.setFilled(false);
        guideBtn.setOutlineColor(null);
        guideBtn.setBackground(StudioTheme.SIDEBAR);
        guideBtn.setBorder(BorderFactory.createEmptyBorder());
        guideBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        guideBtn.setPreferredSize(new Dimension(42, 38));
        guideBtn.setMaximumSize(new Dimension(42, 38));
        guideBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        guideBtn.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                guideBtn.setFilled(true);
                guideBtn.setBackground(StudioTheme.ACCENT);
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                guideBtn.setFilled(false);
                guideBtn.setBackground(StudioTheme.SIDEBAR);
            }
        });
        guideBtn.addActionListener(e -> openGuide(1));
        rail.add(guideBtn);
        rail.add(Box.createVerticalStrut(12));

        return rail;
    }

    private void updateHeaderSubSlot(ModeView view) {
        headerSubSlot.removeAll();
        JComponent sub = view == null ? null : view.getHeaderSubComponent();
        if (sub != null) {
            slashSeparator.setVisible(true);
            headerSubSlot.add(sub);
        } else {
            slashSeparator.setVisible(false);
        }
        headerSubSlot.revalidate();
        headerSubSlot.repaint();
    }

    private void syncFromController() {
        keyCircleBtn.setText(NoteName.format(controller.getKeyPc(), controller.getAccidentalMode()));
        audioBtn.setText(controller.getTimbre().getLabel());
        pianoDock.setAccidentalMode(controller.getAccidentalMode());
        pianoDock.setShowNotes(controller.isShowPianoNotes());
        pianoDock.setShowQwerty(controller.isShowPianoQwerty());

        boolean zen = controller.isZenMode();
        iconRail.setVisible(!zen);
        StudioComponents.setToggleOn(zenBtn, zen);
        zenBtn.setIcon(StudioIcons.zen(zen ? StudioTheme.FG : StudioTheme.MUTED));

        ModeView active = views.get(controller.getCurrentMode());
        if (active != null) {
            active.refresh();
        }
        revalidate();
        repaint();
    }

    private void syncMidiButton() {
        boolean connected = controller.isMidiConnected();
        midiLed.setConnected(connected);
        if (connected) {
            List<String> names = controller.getMidiDeviceNames();
            midiBtn.setToolTipText("MIDI conectado: " + String.join(", ", names));
        } else {
            midiBtn.setToolTipText("Conectar teclado MIDI");
        }
        midiBtn.repaint();
    }

    private void toggleMidi() {
        if (controller.isMidiConnected()) {
            controller.disconnectMidi();
            controller.showToast("MIDI desconectado.");
        } else {
            List<String> connected = controller.connectMidi();
            if (connected.isEmpty()) {
                controller.showToast("Nenhum dispositivo MIDI encontrado.");
            } else {
                controller.showToast("MIDI conectado: " + connected.get(0));
            }
        }
    }

    private void openGuide(int tabIndex) {
        if (guideDialog == null) {
            guideDialog = new StudioComponents.GuideDialog(this, controller);
        }
        guideDialog.showForTab(tabIndex);
    }

    private boolean dispatchGlobalKey(KeyEvent e) {
        if (disposedCleanly || !isActive()) {
            return false;
        }
        Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (focusOwner instanceof JTextComponent) {
            return false;
        }

        int code = e.getKeyCode();
        if (e.getID() == KeyEvent.KEY_RELEASED) {
            pressedKeyCodes.remove(code);
            Integer midi = AppController.QWERTY_KEY_TO_MIDI.get(code);
            if (midi != null) {
                pianoDock.setPressedKey(midi, false);
                ModeView active = views.get(controller.getCurrentMode());
                if (active != null) {
                    active.onMidiNoteOff(midi);
                }
            }
            return false;
        }

        if (e.getID() != KeyEvent.KEY_PRESSED) {
            return false;
        }

        boolean repeat = !pressedKeyCodes.add(code);

        if (code == KeyEvent.VK_ESCAPE) {
            if (cofPopup.isVisible()) {
                cofPopup.setVisible(false);
                return true;
            }
            if (audioPopup.isVisible()) {
                audioPopup.setVisible(false);
                return true;
            }
            if (themePopup.isVisible()) {
                themePopup.setVisible(false);
                return true;
            }
            if (controller.isZenMode()) {
                controller.setZenMode(false);
                return true;
            }
            controller.stopAllTimers();
            return true;
        }

        ModeView active = views.get(controller.getCurrentMode());
        if (active != null && active.onKeyAction(code, e.isShiftDown(), repeat)) {
            return true;
        }

        if (code == KeyEvent.VK_UP && !e.isControlDown() && !e.isAltDown()) {
            controller.transposeKey(1);
            return true;
        }
        if (code == KeyEvent.VK_DOWN && !e.isControlDown() && !e.isAltDown()) {
            controller.transposeKey(-1);
            return true;
        }

        if (!e.isControlDown() && !e.isAltDown() && !e.isMetaDown() && !repeat) {
            Integer midi = AppController.QWERTY_KEY_TO_MIDI.get(code);
            if (midi != null) {
                pianoDock.setPressedKey(midi, true);
                controller.playNote(midi, 1.0);
                if (active != null) {
                    active.onMidiNoteOn(midi, 100);
                }
                return true;
            }
        }
        return false;
    }

    /**
     * Releases UI listeners and disposes this frame for live theme reconstruction
     * without closing {@link AppController} or stopping audio/MIDI engines.
     */
    public void detachForRebuild() {
        if (disposedCleanly) {
            return;
        }
        disposedCleanly = true;
        ModeView active = views.get(controller.getCurrentMode());
        if (active != null) {
            active.onModeHidden();
        }
        controller.removeStateListener(stateListener);
        controller.removeMidiStatusListener(midiStatusListener);
        controller.clearShellBindings();
        toastTimer.stop();
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keyDispatcher);
        if (guideDialog != null) {
            guideDialog.dispose();
            guideDialog = null;
        }
        dispose();
    }

    private void shutdownAndDispose() {
        if (disposedCleanly) {
            return;
        }
        detachForRebuild();
        controller.close();
        Runnable clean = onCleanDispose;
        onCleanDispose = null;
        if (clean != null) {
            clean.run();
        }
    }

    private static JButton stepperButton(Icon icon, String tooltip) {
        StudioComponents.RoundedButton b = new StudioComponents.RoundedButton(icon);
        b.setToolTipText(tooltip);
        b.setArc(6);
        b.setFilled(false);
        b.setOutlineColor(null);
        b.setBackground(StudioTheme.CARD);
        b.setBorder(BorderFactory.createEmptyBorder());
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(new Dimension(26, 28));
        b.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                b.setFilled(true);
                b.setBackground(StudioTheme.ACCENT);
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                b.setFilled(false);
            }
        });
        return b;
    }

    private static JScrollPane wrapView(JComponent view) {
        JScrollPane sp = new JScrollPane(view);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(StudioTheme.CONTENT);
        sp.setBackground(StudioTheme.CONTENT);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        return sp;
    }

    private static final class MidiLedDot implements Icon {
        private boolean connected;

        private void setConnected(boolean connected) {
            this.connected = connected;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                g2.setColor(connected ? StudioTheme.SUCCESS : StudioTheme.MUTED);
                g2.fillOval(x, y + 1, 8, 8);
            } finally {
                g2.dispose();
            }
        }

        @Override
        public int getIconWidth() {
            return 8;
        }

        @Override
        public int getIconHeight() {
            return 10;
        }
    }

    /**
     * Clean placeholder panel displayed until Stage 4 registers each full ModeView.
     */
    @SuppressWarnings("serial")
    private static final class PlaceholderView extends JPanel implements ModeView {
        private final ModeId mode;
        private final AppController controller;
        private final JLabel previewChordLabel;

        private PlaceholderView(ModeId mode, AppController controller) {
            this.mode = mode;
            this.controller = controller;
            setBackground(StudioTheme.CONTENT);
            setLayout(new BorderLayout());
            setBorder(BorderFactory.createEmptyBorder(32, 36, 32, 36));

            JPanel card = StudioComponents.sectionCard(mode.label().toUpperCase(java.util.Locale.ROOT), StudioTheme.PRIMARY);
            JPanel inner = new JPanel();
            inner.setBackground(StudioTheme.CARD);
            inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));

            previewChordLabel = new JLabel();
            previewChordLabel.setFont(StudioTheme.FONT_CHORD_LG);
            previewChordLabel.setForeground(StudioTheme.FG);
            previewChordLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            inner.add(previewChordLabel);
            inner.add(Box.createVerticalStrut(10));

            JLabel goal = new JLabel("<html><body style='width:580px'>" + StudioComponents.escapeHtml(mode.guideGoal()) + "</body></html>");
            goal.setFont(StudioTheme.FONT_UI);
            goal.setForeground(StudioTheme.MUTED);
            goal.setAlignmentX(Component.LEFT_ALIGNMENT);
            inner.add(goal);
            inner.add(Box.createVerticalStrut(16));

            JButton playDemo = StudioComponents.primaryButton("Ouvir acorde de referência", StudioIcons.play(StudioTheme.PRIMARY_FG));
            playDemo.setAlignmentX(Component.LEFT_ALIGNMENT);
            playDemo.addActionListener(e -> {
                VoicedChord chord = VoicingEngine.applyVoicing(
                        controller.getKeyPc(),
                        ChordQuality.MAJ9,
                        VoicingStyle.ABERTO,
                        controller.getAccidentalMode(),
                        controller.getNotationStyle(),
                        "I",
                        null
                );
                controller.playChord(chord);
            });
            inner.add(playDemo);

            card.add(inner, BorderLayout.CENTER);
            add(card, BorderLayout.NORTH);
            refresh();
        }

        @Override
        public JComponent getHeaderSubComponent() {
            return null;
        }

        @Override
        public void refresh() {
            VoicedChord chord = VoicingEngine.applyVoicing(
                    controller.getKeyPc(),
                    ChordQuality.MAJ9,
                    VoicingStyle.ABERTO,
                    controller.getAccidentalMode(),
                    controller.getNotationStyle(),
                    "I",
                    null
            );
            previewChordLabel.setText(StudioComponents.formatChordHtml(chord.symbol(), 28));
        }

        @Override
        public void onModeHidden() {
        }

        @Override
        public void onModeShown() {
        }
    }
}
