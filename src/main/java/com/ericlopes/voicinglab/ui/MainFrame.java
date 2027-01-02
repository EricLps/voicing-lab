package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.midi.MidiNoteListener;
import com.ericlopes.voicinglab.theory.Area;
import com.ericlopes.voicinglab.theory.ModeId;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import javax.swing.text.JTextComponent;
import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Desktop shell: header with the six areas and the settings buttons, page bar with the sibling
 * screens, card stage with the active view, and the permanent piano at the bottom.
 */
@SuppressWarnings("serial")
public final class MainFrame extends JFrame {

    private static final int SIDE_PAD = 20;
    /** Below this content height the header and the piano switch to their low versions. */
    private static final int COMPACT_HEIGHT = 700;

    private final AppController controller;
    private final NavigationMemory navigation = new NavigationMemory();

    private final JPanel header;
    private final PageBar pageBar;
    private final JPanel barLeft = row(FlowLayout.LEFT, 6);
    private final JPanel barRight = row(FlowLayout.RIGHT, 8);
    private final JButton infoButton;
    private final JButton keyButton;
    private final JPanel stagePanel;
    private final CardLayout stageLayout;
    private final PianoDockPanel pianoDock;

    private final Map<Area, StudioComponents.RoundedButton> areaButtons = new EnumMap<>(Area.class);
    private final Map<ModeId, JScrollPane> cardWrappers = new EnumMap<>(ModeId.class);
    private final Map<ModeId, ModeView> views = new EnumMap<>(ModeId.class);

    private final JButton midiButton;
    private final JButton appearanceButton;

    private final JLabel toastLabel;
    private final Timer toastTimer;
    private final KeyEventDispatcher keyDispatcher;
    private final AWTEventListener mouseWatcher;
    private final Set<Integer> pressedKeyCodes = new HashSet<>();
    /** Notes held on the computer keyboard, by key code, so that each one is released once. */
    private final Map<Integer, Integer> heldKeyNotes = new HashMap<>();

    private final Runnable stateListener;
    private final Runnable midiStatusListener;
    private Runnable onCleanDispose;
    private boolean midiConnected;
    private boolean disposedCleanly;

    public MainFrame(AppController controller) {
        super("Voicing Lab");
        this.controller = Objects.requireNonNull(controller, "controller");

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setSize(new Dimension(1280, 800));
        setMinimumSize(new Dimension(980, 640));
        getContentPane().setBackground(StudioTheme.BG);
        getRootPane().putClientProperty("JRootPane.titleBarBackground", StudioTheme.BG);
        getRootPane().putClientProperty("JRootPane.titleBarForeground", StudioTheme.FG);

        JPanel shell = new JPanel(new BorderLayout());
        shell.setBackground(StudioTheme.BG);

        // --- Header: name, areas, settings ---
        midiButton = headerButton(StudioIcons.midiPlug(StudioTheme.FG), "Teclado MIDI");
        midiButton.addActionListener(e -> openPanel(midiButton, () -> SettingsPanels.midi(controller)));
        JButton soundButton = headerButton(StudioIcons.sound(StudioTheme.FG), "Som e cifra");
        soundButton.addActionListener(e -> openPanel(soundButton, () -> SettingsPanels.sound(controller, this)));
        JButton keyboardButton = headerButton(StudioIcons.keyboard(StudioTheme.FG), "Teclado na tela");
        appearanceButton = headerButton(StudioIcons.appearance(StudioTheme.FG), "Aparência");
        appearanceButton.addActionListener(e -> openAppearance());
        header = buildHeader(soundButton, keyboardButton);

        // --- Page bar: sibling screens or title, help, view controls, key ---
        infoButton = StudioComponents.infoButton(controller::getCurrentMode);
        keyButton = StudioComponents.keyButton(controller);
        pageBar = new PageBar(barLeft, barRight);

        JPanel north = new JPanel(new BorderLayout());
        north.setBackground(StudioTheme.BG);
        north.add(header, BorderLayout.NORTH);
        north.add(pageBar, BorderLayout.CENTER);
        shell.add(north, BorderLayout.NORTH);

        // --- Stage ---
        stageLayout = new CardLayout();
        stagePanel = new JPanel(stageLayout);
        stagePanel.setBackground(StudioTheme.BG);
        for (ModeId mode : ModeId.values()) {
            PlaceholderView placeholder = new PlaceholderView(mode);
            JScrollPane scroll = wrapView(placeholder);
            cardWrappers.put(mode, scroll);
            views.put(mode, placeholder);
            stagePanel.add(scroll, mode.name());
        }
        shell.add(stagePanel, BorderLayout.CENTER);

        // --- Piano ---
        pianoDock = new PianoDockPanel();
        pianoDock.setAccidentalMode(controller.getAccidentalMode());
        pianoDock.setShowNotes(controller.isShowPianoNotes());
        pianoDock.setShowQwerty(controller.isShowPianoQwerty());
        pianoDock.setCallbacks(midi -> noteOn(midi, 100), this::noteOff);
        shell.add(pianoDock, BorderLayout.SOUTH);
        keyboardButton.addActionListener(e ->
                openPanel(keyboardButton, () -> SettingsPanels.keyboard(controller, pianoDock)));

        setContentPane(shell);
        shell.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                pianoDock.setCompact(shell.getHeight() < COMPACT_HEIGHT);
            }
        });

        // --- Toast ---
        toastLabel = new ToastLabel();
        getLayeredPane().add(toastLabel, JLayeredPane.POPUP_LAYER);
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

        // --- Controller wiring ---
        stateListener = this::syncFromController;
        midiStatusListener = this::syncMidiButton;
        controller.setModeNavigator(this::selectMode);
        controller.setToastHandler(this::showToast);
        controller.setActiveViewSupplier(this::activeView);
        controller.setNoteInputHandler(new MidiNoteListener() {
            @Override
            public void onNoteOn(int midi, int velocity) {
                lightAndForwardNoteOn(midi, velocity);
            }

            @Override
            public void onNoteOff(int midi) {
                noteOff(midi);
            }
        });
        for (Area area : Area.values()) {
            String saved = controller.getLastScreen(area.name(), "");
            area.modes().stream().filter(m -> m.name().equals(saved)).forEach(m -> navigation.restore(Map.of(area, m)));
        }
        navigation.setListener((area, mode) -> controller.setLastScreen(area.name(), mode.name()));
        controller.addStateListener(stateListener);
        controller.addMidiStatusListener(midiStatusListener);

        // --- Keyboard and mouse watchers ---
        keyDispatcher = this::dispatchGlobalKey;
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keyDispatcher);
        mouseWatcher = e -> {
            if (e.getID() == MouseEvent.MOUSE_PRESSED) {
                StudioComponents.setKeyboardNavigation(false);
            }
        };
        Toolkit.getDefaultToolkit().addAWTEventListener(mouseWatcher, AWTEvent.MOUSE_EVENT_MASK);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                shutdownAndDispose();
            }

            @Override
            public void windowDeactivated(WindowEvent e) {
                // Key releases go to the other window from now on.
                releaseAllNotes();
            }
        });

        selectMode(controller.getCurrentMode());
        syncFromController();
        syncMidiButton();
        setLocationRelativeTo(null);
    }

    // --- Views ---

    /**
     * Installs the real {@link ModeView} of a mode in place of the placeholder.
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
        wrapper.setViewportView(new ViewHolder(component));
        if (id == controller.getCurrentMode()) {
            rebuildPageBar(id, view);
            view.refresh();
            view.onModeShown();
        }
    }

    /** View registered for a mode; a placeholder until {@link #registerView} is called. */
    public ModeView getView(ModeId id) {
        return views.get(id);
    }

    private ModeView activeView() {
        return views.get(controller.getCurrentMode());
    }

    public PianoDockPanel getPianoDock() {
        return pianoDock;
    }

    /** Last screen of each area, restored from and saved to the controller. */
    public NavigationMemory getNavigation() {
        return navigation;
    }

    public void setOnCleanDispose(Runnable onCleanDispose) {
        this.onCleanDispose = onCleanDispose;
    }

    // --- Navigation ---

    /** Opens the last screen used in {@code area}. */
    public void selectArea(Area area) {
        controller.switchMode(navigation.screenFor(area));
    }

    public void selectMode(ModeId mode) {
        if (mode == null) {
            return;
        }
        ModeId prev = controller.getCurrentMode();
        if (prev != mode) {
            views.get(prev).onModeHidden();
            StudioPopover.closeAll(getRootPane());
            // What the previous screen lit does not belong to the next one.
            pianoDock.clearMarks();
            pianoDock.setStageVisible(true);
            pianoDock.setHandLabels(true);
        }

        controller.setCurrentModeInternal(mode);
        navigation.visit(mode);
        stageLayout.show(stagePanel, mode.name());

        areaButtons.forEach((area, b) -> {
            boolean active = area == mode.area();
            Color ink = active ? StudioTheme.PRIMARY_FG : StudioTheme.FG;
            b.setFilled(active);
            b.setBackground(active ? StudioTheme.PRIMARY : StudioTheme.SEGMENT_TRACK);
            b.setForeground(ink);
            b.setIcon(StudioIcons.forArea(area, 18, ink));
            StudioComponents.markSelected(b, active);
        });

        ModeView view = views.get(mode);
        rebuildPageBar(mode, view);
        view.refresh();
        view.onModeShown();
    }

    private void rebuildPageBar(ModeId mode, ModeView view) {
        Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        boolean focusInBar = owner != null && barLeft.isAncestorOf(owner);

        barLeft.removeAll();
        barRight.removeAll();
        // The home screen has its own headline.
        pageBar.setVisible(mode != ModeId.HOME);
        List<ModeId> siblings = mode.area().modes();
        if (siblings.size() > 1) {
            List<StudioComponents.Segment> segments = siblings.stream()
                    .map(m -> new StudioComponents.Segment(m.label(), StudioIcons.forMode(m, 18, StudioTheme.FG), null))
                    .toList();
            StudioComponents.SegmentedBar bar = StudioComponents.segmentedBar(
                    segments, siblings.indexOf(mode), idx -> controller.switchMode(siblings.get(idx)));
            bar.getAccessibleContext().setAccessibleName(mode.area().label());
            barLeft.add(bar);
            if (focusInBar) {
                bar.getComponent(siblings.indexOf(mode)).requestFocusInWindow();
            }
        } else {
            JLabel title = StudioComponents.plainLabel(mode.label(), StudioTheme.FONT_TITLE, StudioTheme.FG);
            barLeft.add(title);
        }
        barLeft.add(infoButton);

        JComponent sub = view.getHeaderSubComponent();
        if (sub != null) {
            barRight.add(sub);
        }
        if (!(view instanceof PlaceholderView) && !view.hasOwnKeyButton()) {
            barRight.add(keyButton);
        }
        pageBar.revalidate();
        pageBar.repaint();
    }

    // --- Header ---

    private JPanel buildHeader(JButton soundButton, JButton keyboardButton) {
        JPanel bar = new JPanel(new BorderLayout(24, 0));
        bar.setBackground(StudioTheme.BG);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, StudioTheme.BORDER),
                BorderFactory.createEmptyBorder(9, SIDE_PAD, 9, SIDE_PAD - 6)
        ));
        bar.add(StudioComponents.plainLabel("Voicing Lab", StudioTheme.FONT_TITLE, StudioTheme.FG), BorderLayout.WEST);

        AreaRow areas = new AreaRow();
        areas.getAccessibleContext().setAccessibleName("Áreas");
        for (Area area : Area.values()) {
            StudioComponents.RoundedButton b = new StudioComponents.RoundedButton(area.label());
            b.setFont(StudioTheme.FONT_UI_BOLD);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.addActionListener(e -> selectArea(area));
            b.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    b.setFilled(true);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    b.setFilled(area == controller.getCurrentMode().area());
                }
            });
            areaButtons.put(area, b);
            areas.add(b);
        }
        bar.add(areas, BorderLayout.CENTER);

        JPanel settings = row(FlowLayout.RIGHT, 6);
        settings.add(midiButton);
        settings.add(soundButton);
        settings.add(keyboardButton);
        settings.add(appearanceButton);
        bar.add(settings, BorderLayout.EAST);
        return bar;
    }

    private static JButton headerButton(Icon icon, String name) {
        JButton b = StudioComponents.iconButton(icon, name);
        b.setPreferredSize(new Dimension(40, 40));
        return b;
    }

    private void openPanel(JButton anchor, Supplier<JComponent> content) {
        StudioPopover.toggle(anchor, content.get(), StudioPopover.Align.RIGHT, null);
    }

    /** Opens the appearance panel; also used to reopen it after the shell was rebuilt by it. */
    public void openAppearance() {
        if (disposedCleanly) {
            // Another change already replaced this shell; a popover here would keep its listeners for ever.
            return;
        }
        openPanel(appearanceButton, () -> SettingsPanels.appearance(controller));
    }

    public boolean isAppearanceOpen() {
        return isOpenAt(appearanceButton);
    }

    private boolean isOpenAt(JButton anchor) {
        StudioPopover top = StudioPopover.topOf(getRootPane());
        return top != null && top.anchor() == anchor;
    }

    // --- Sync ---

    private void syncFromController() {
        pianoDock.setAccidentalMode(controller.getAccidentalMode());
        pianoDock.setShowNotes(controller.isShowPianoNotes());
        pianoDock.setShowQwerty(controller.isShowPianoQwerty());

        if (header.isVisible() == controller.isZenMode()) {
            StudioPopover.closeAll(getRootPane());
            header.setVisible(!controller.isZenMode());
        }
        activeView().refresh();
        revalidate();
        repaint();
    }

    private void syncMidiButton() {
        boolean connected = controller.isMidiConnected();
        midiButton.setToolTipText(connected
                ? "MIDI: " + String.join(", ", controller.getMidiDeviceNames())
                : "Teclado MIDI");
        StudioComponents.setToggleOn(midiButton, connected);
        if (connected != midiConnected) {
            midiConnected = connected;
            if (isOpenAt(midiButton)) {
                StudioPopover.closeTop(getRootPane());
                openPanel(midiButton, () -> SettingsPanels.midi(controller));
            }
        }
    }

    // --- Notes ---

    /**
     * Single path of every note played on this screen (mouse or computer keyboard): it sounds
     * first, then lights the key and reaches the active view. MIDI notes have already sounded.
     */
    private void noteOn(int midi, int velocity) {
        controller.playNote(midi, 1.1);
        lightAndForwardNoteOn(midi, velocity);
    }

    /** Same as {@link #noteOn} for a note that already sounded, as MIDI input does on its own thread. */
    private void lightAndForwardNoteOn(int midi, int velocity) {
        pianoDock.setPressedKey(midi, true);
        activeView().onMidiNoteOn(midi, velocity);
    }

    private void noteOff(int midi) {
        pianoDock.setPressedKey(midi, false);
        activeView().onMidiNoteOff(midi);
    }

    private void releaseAllNotes() {
        for (int midi : List.copyOf(heldKeyNotes.values())) {
            noteOff(midi);
        }
        heldKeyNotes.clear();
        pressedKeyCodes.clear();
        pianoDock.clearPressedKeys();
    }

    // --- Global keys ---

    private boolean dispatchGlobalKey(KeyEvent e) {
        if (disposedCleanly || !isActive()) {
            return false;
        }
        return handleKey(e, KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner());
    }

    /** Returns {@code true} when the event was used and must not reach {@code focusOwner}. */
    boolean handleKey(KeyEvent e, Component focusOwner) {
        int code = e.getKeyCode();
        if (e.getID() == KeyEvent.KEY_RELEASED) {
            pressedKeyCodes.remove(code);
            Integer midi = heldKeyNotes.remove(code);
            if (midi != null) {
                noteOff(midi);
            }
            return false;
        }
        if (e.getID() != KeyEvent.KEY_PRESSED) {
            return false;
        }
        if (code == KeyEvent.VK_TAB) {
            StudioComponents.setKeyboardNavigation(true);
            return false;
        }
        boolean repeat = !pressedKeyCodes.add(code);

        StudioPopover popover = StudioPopover.topOf(getRootPane());
        if (popover != null) {
            if (code == KeyEvent.VK_ESCAPE) {
                popover.close();
                return true;
            }
            // Arrows, letters and Enter belong to the open panel.
            return false;
        }
        if (focusOwner instanceof JTextComponent || isOpenCombo(focusOwner)) {
            return false;
        }
        if (code == KeyEvent.VK_ESCAPE) {
            if (controller.isZenMode()) {
                controller.setZenMode(false);
            } else {
                controller.stopAllTimers();
            }
            return true;
        }

        boolean plain = !e.isControlDown() && !e.isAltDown() && !e.isMetaDown() && !e.isAltGraphDown();
        // A letter that is also a piano key always plays; views get it only together with Shift.
        Integer midi = plain && !e.isShiftDown() ? AppController.QWERTY_KEY_TO_MIDI.get(code) : null;
        if (midi != null) {
            if (!repeat) {
                heldKeyNotes.put(code, midi);
                noteOn(midi, 100);
            }
            return true;
        }
        if (belongsToFocusedControl(code, focusOwner)) {
            return false;
        }
        if (activeView().onKeyAction(code, e.isShiftDown(), repeat)) {
            return true;
        }
        if (plain && (code == KeyEvent.VK_UP || code == KeyEvent.VK_DOWN)) {
            controller.transposeKey(code == KeyEvent.VK_UP ? 1 : -1);
            return true;
        }
        return false;
    }

    private static boolean isOpenCombo(Component c) {
        return c instanceof JComboBox<?> combo && combo.isPopupVisible();
    }

    /**
     * Someone moving with Tab expects Space, Enter and the arrows to act on the focused control. After
     * a mouse click the same keys keep their global meaning (listen, next chord, transpose).
     */
    private static boolean belongsToFocusedControl(int code, Component owner) {
        if (!StudioComponents.isKeyboardNavigation()) {
            return false;
        }
        boolean arrow = code == KeyEvent.VK_UP || code == KeyEvent.VK_DOWN
                || code == KeyEvent.VK_LEFT || code == KeyEvent.VK_RIGHT;
        if (owner instanceof JSlider || owner instanceof JComboBox<?>) {
            return arrow || code == KeyEvent.VK_SPACE;
        }
        if (owner instanceof StudioComponents.Dropdown<?> && code == KeyEvent.VK_DOWN) {
            return true;
        }
        return owner instanceof AbstractButton && code == KeyEvent.VK_SPACE;
    }

    // --- Toast ---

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
        toastLabel.setBounds(Math.max(12, x), StudioTheme.TOPBAR_HEIGHT + 14, pref.width, pref.height);
    }

    private static final class ToastLabel extends JLabel {
        private ToastLabel() {
            super("", SwingConstants.CENTER);
            putClientProperty("html.disable", Boolean.TRUE);
            setFont(StudioTheme.FONT_UI_BOLD);
            setForeground(StudioTheme.BG);
            setOpaque(false);
            setVisible(false);
            setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                int arc = Math.min(getHeight(), StudioTheme.CONTROL_ARC);
                g2.setColor(StudioTheme.FG);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    // --- Lifecycle ---

    /**
     * Releases UI listeners and disposes this frame for live theme reconstruction
     * without closing {@link AppController} or stopping audio/MIDI engines.
     */
    public void detachForRebuild() {
        if (disposedCleanly) {
            return;
        }
        disposedCleanly = true;
        activeView().onModeHidden();
        StudioPopover.closeAll(getRootPane());
        controller.removeStateListener(stateListener);
        controller.removeMidiStatusListener(midiStatusListener);
        controller.clearShellBindings();
        toastTimer.stop();
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keyDispatcher);
        Toolkit.getDefaultToolkit().removeAWTEventListener(mouseWatcher);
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

    // --- Pieces ---

    private static JPanel row(int align, int gap) {
        JPanel p = new JPanel(new FlowLayout(align, gap, 0));
        ((FlowLayout) p.getLayout()).setAlignOnBaseline(false);
        p.setBackground(StudioTheme.BG);
        return p;
    }

    /** Six equal-height buttons that tighten, and finally drop their icons, instead of being cut. */
    private static final class AreaRow extends JPanel {
        private static final int HEIGHT = 40;
        private static final int[][] TIERS = {{13, 8, 2}, {8, 6, 0}};

        private AreaRow() {
            super(null);
            setBackground(StudioTheme.BG);
        }

        @Override
        public void doLayout() {
            for (int[] tier : TIERS) {
                if (apply(tier[0], tier[1], tier[2], true)) {
                    return;
                }
            }
            apply(8, 0, 0, false);
        }

        private boolean apply(int pad, int iconGap, int gap, boolean icons) {
            int x = 0;
            for (Component c : getComponents()) {
                StudioComponents.RoundedButton b = (StudioComponents.RoundedButton) c;
                b.setIconTextGap(iconGap);
                b.setBorder(BorderFactory.createEmptyBorder(0, pad, 0, pad));
                int text = b.getFontMetrics(b.getFont()).stringWidth(b.getText());
                int icon = icons ? 18 + iconGap : 0;
                b.setIconVisible(icons);
                int w = text + icon + 2 * pad + 2;
                b.setBounds(x, (getHeight() - HEIGHT) / 2, w, HEIGHT);
                x += w + gap;
            }
            return x - gap <= getWidth();
        }
    }

    /** Keeps a view exactly as wide as the viewport, so nothing is cut at the right edge. */
    private static final class ViewHolder extends JPanel implements Scrollable {
        private ViewHolder(JComponent view) {
            super(new BorderLayout());
            setBackground(StudioTheme.BG);
            add(view, BorderLayout.CENTER);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return Math.max(18, visible.height - 36);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getParent().getHeight() > getPreferredSize().height;
        }
    }

    private static JScrollPane wrapView(JComponent view) {
        JScrollPane sp = new JScrollPane(new ViewHolder(view));
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(StudioTheme.BG);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        return sp;
    }

    /** Left group and right group on one line; the right one drops to a second line when it must. */
    private static final class PageBar extends JPanel implements LayoutManager {
        private static final int GAP = 12;
        private final JComponent left;
        private final JComponent right;

        private PageBar(JComponent left, JComponent right) {
            this.left = left;
            this.right = right;
            setLayout(this);
            setBackground(StudioTheme.BG);
            // The rows already carry their own horizontal gap.
            setBorder(BorderFactory.createEmptyBorder(9, SIDE_PAD - 6, 4, SIDE_PAD - 8));
            add(left);
            add(right);
        }

        private boolean wraps(int width) {
            Insets in = getInsets();
            return right.getComponentCount() > 0 && width > 0
                    && left.getPreferredSize().width + GAP + right.getPreferredSize().width > width - in.left - in.right;
        }

        @Override
        public Dimension preferredLayoutSize(Container c) {
            Insets in = getInsets();
            Container parent = getParent();
            int l = left.getPreferredSize().height;
            int r = right.getPreferredSize().height;
            int h = wraps(parent == null ? 0 : parent.getWidth()) ? l + 6 + r : Math.max(l, r);
            return new Dimension(0, h + in.top + in.bottom);
        }

        @Override
        public Dimension minimumLayoutSize(Container c) {
            return preferredLayoutSize(c);
        }

        @Override
        public void layoutContainer(Container c) {
            Insets in = getInsets();
            int w = getWidth() - in.left - in.right;
            Dimension l = left.getPreferredSize();
            Dimension r = right.getPreferredSize();
            if (wraps(getWidth())) {
                left.setBounds(in.left, in.top, Math.min(w, l.width), l.height);
                right.setBounds(in.left, in.top + l.height + 6, Math.min(w, r.width), r.height);
            } else {
                int line = Math.max(l.height, r.height);
                left.setBounds(in.left, in.top + (line - l.height) / 2, l.width, l.height);
                right.setBounds(in.left + w - r.width, in.top + (line - r.height) / 2, r.width, r.height);
            }
        }

        @Override
        public void addLayoutComponent(String name, Component comp) {
            // Both children are fixed.
        }

        @Override
        public void removeLayoutComponent(Component comp) {
            // Both children are fixed.
        }
    }

    /** Neutral screen shown while a mode has no registered view. */
    private static final class PlaceholderView extends JPanel implements ModeView {
        private PlaceholderView(ModeId mode) {
            super(new BorderLayout(0, 10));
            setBackground(StudioTheme.BG);
            setBorder(BorderFactory.createEmptyBorder(24, SIDE_PAD, 24, SIDE_PAD));
            add(StudioComponents.plainLabel(mode.label(), StudioTheme.FONT_DISPLAY, StudioTheme.FG), BorderLayout.NORTH);
            JPanel text = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            text.setBackground(StudioTheme.BG);
            text.add(StudioComponents.wrappedText(mode.guideGoal(), StudioTheme.FONT_UI, StudioTheme.MUTED, 480));
            add(text, BorderLayout.CENTER);
        }

        @Override
        public JComponent getHeaderSubComponent() {
            return null;
        }

        @Override
        public void refresh() {
            // Static content.
        }

        @Override
        public void onModeHidden() {
            // Nothing to stop.
        }

        @Override
        public void onModeShown() {
            // Static content.
        }
    }
}
