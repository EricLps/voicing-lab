package com.ericlopes.voicinglab.ui;

import javax.swing.JComponent;

/**
 * Contract implemented by every view panel hosted in {@link MainFrame}.
 */
public interface ModeView {

    /**
     * Optional compact control group shown at the right of the page bar.
     */
    JComponent getHeaderSubComponent();

    /**
     * Whether the page bar offers the "Tom de C" button. Views that place it next to their own content, or that
     * do not depend on the key, answer {@code false}.
     */
    default boolean showsKeyInPageBar() {
        return true;
    }

    /**
     * Re-renders view content whenever key, notation, accidental, style, or mode state changes.
     */
    void refresh();

    /**
     * Called when navigating away from this mode; must stop any mode-local Swing timers.
     */
    void onModeHidden();

    /**
     * Called when this mode becomes active.
     */
    void onModeShown();

    default void onMidiNoteOn(int midi, int velocity) {
    }

    default void onMidiNoteOff(int midi) {
    }

    /**
     * Handles mode-specific keyboard shortcuts. Return {@code true} if consumed.
     */
    default boolean onKeyAction(int keyCode, boolean shift, boolean repeat) {
        return false;
    }
}
