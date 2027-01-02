package com.ericlopes.voicinglab.ui;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;

/**
 * The typefaces shipped inside the jar, so every choice looks the same on every machine. They are
 * registered once with the graphics environment and then found by family name like installed ones.
 */
final class BundledFonts {

    private static final String[] FILES = {
            "InstrumentSans-Regular", "InstrumentSans-Bold",
            "BricolageGrotesque-Regular", "BricolageGrotesque-Bold",
            "Manrope-Regular", "Manrope-Bold",
            "AtkinsonHyperlegible-Regular", "AtkinsonHyperlegible-Bold"
    };

    private static boolean registered;

    private BundledFonts() {
    }

    /** Registers every bundled cut; safe to call again and never fails the app if one is missing. */
    static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        GraphicsEnvironment environment = GraphicsEnvironment.getLocalGraphicsEnvironment();
        for (String file : FILES) {
            try (InputStream in = BundledFonts.class.getResourceAsStream("/fonts/" + file + ".ttf")) {
                if (in != null) {
                    environment.registerFont(Font.createFont(Font.TRUETYPE_FONT, in));
                }
            } catch (IOException | FontFormatException | RuntimeException ignored) {
                // The choice then falls back to a close system family, as before.
            }
        }
    }
}
