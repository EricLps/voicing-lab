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

    /**
     * {@code true} when the view shows its own "Tom de" button next to the content it changes, so the
     * page bar leaves its button out.
     */
    default boolean hasOwnKeyButton() {
        return false;
    }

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
