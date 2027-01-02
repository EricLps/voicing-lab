package com.ericlopes.voicinglab.ui;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Interface typefaces. The four intended families are bundled in the jar and registered on first
 * use; nothing is downloaded. Each choice still lists close system equivalents after its own
 * family, used only if a bundled file cannot be loaded.
 */
public enum FontChoice {
    INSTRUMENT("Neutra e firme", "Instrument Sans", "Inter", "Segoe UI", "SF Pro Text", "Helvetica Neue", "Ubuntu"),
    BRICOLAGE("Com personalidade", "Bricolage Grotesque", "Trebuchet MS", "Fira Sans"),
    MANROPE("Redonda e aberta", "Manrope", "Nunito Sans", "Poppins", "Century Gothic", "Avenir Next"),
    ATKINSON("Fácil de ler", "Atkinson Hyperlegible", "Atkinson Hyperlegible Next", "Verdana", "DejaVu Sans");

    private final String description;
    private final List<String> families;

    FontChoice(String description, String... families) {
        this.description = description;
        this.families = List.of(families);
    }

    public String description() {
        return description;
    }

    List<String> families() {
        return families;
    }

    /** First installed family of this choice, or {@code null} when none is installed. */
    String resolve(Set<String> installed) {
        for (String family : families) {
            if (installed.contains(family)) {
                return family;
            }
        }
        return null;
    }

    /** Family actually used for drawing; the logical sans-serif when no candidate is installed. */
    public String family() {
        String resolved = resolve(Installed.FAMILIES);
        return resolved == null ? Font.SANS_SERIF : resolved;
    }

    /** Name shown to the user: always the family that is really on screen. */
    public String label() {
        String resolved = resolve(Installed.FAMILIES);
        return resolved == null ? "Fonte do sistema" : resolved;
    }

    /** Choices this machine can really show. The default one is always present. */
    public static List<FontChoice> available() {
        return available(Installed.FAMILIES);
    }

    static List<FontChoice> available(Set<String> installed) {
        List<FontChoice> out = new ArrayList<>();
        for (FontChoice choice : values()) {
            if (choice == INSTRUMENT || choice.resolve(installed) != null) {
                out.add(choice);
            }
        }
        return List.copyOf(out);
    }

    /** Resolves a saved name; unknown or unavailable choices fall back to the default. */
    public static FontChoice fromName(String raw) {
        if (raw != null) {
            for (FontChoice choice : available()) {
                if (choice.name().equals(raw.trim().toUpperCase(Locale.ROOT))) {
                    return choice;
                }
            }
        }
        return INSTRUMENT;
    }

    /** Lazy holder: the font list is only read once and only when needed. */
    private static final class Installed {
        private static final Set<String> FAMILIES = read();

        private static Set<String> read() {
            BundledFonts.register();
            try {
                return new HashSet<>(List.of(GraphicsEnvironment.getLocalGraphicsEnvironment()
                        .getAvailableFontFamilyNames(Locale.ROOT)));
            } catch (RuntimeException ignored) {
                return Set.of();
            }
        }
    }
}
