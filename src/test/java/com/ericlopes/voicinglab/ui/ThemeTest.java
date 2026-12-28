package com.ericlopes.voicinglab.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThemeTest {

    @AfterEach
    void restoreDefaults() {
        StudioTheme.setButtonShape(ButtonShape.SUAVE);
        StudioTheme.setFontChoice(FontChoice.INSTRUMENT);
        StudioTheme.apply(ThemePreset.DEFAULT);
    }

    @Test
    void everyTextColourReadsOnTheSurfacesItIsUsedOn() {
        for (ThemePreset t : ThemePreset.values()) {
            for (Color surface : List.of(t.bg(), t.sidebar(), t.content(), t.card(), t.accent())) {
                check(t, "fg", t.fg(), surface);
                check(t, "muted", t.muted(), surface);
            }
            for (Color surface : List.of(t.bg(), t.card())) {
                check(t, "left hand", t.leftHand(), surface);
                check(t, "right hand", t.rightHand(), surface);
                check(t, "primary", t.primary(), surface);
            }
            check(t, "segment", t.muted(), t.segmentTrack());
            check(t, "active segment", t.fg(), t.segmentActive());
            check(t, "primary button", t.primaryFg(), t.primary());
            check(t, "hovered primary button", t.primaryFg(), t.primaryHover());
        }
        for (Color key : List.of(StudioTheme.KEY_LEFT, StudioTheme.KEY_RIGHT, StudioTheme.KEY_NEUTRAL)) {
            assertTrue(contrast(Color.WHITE, key) >= 4.5, "white text on a lit key");
        }
    }

    private static void check(ThemePreset theme, String what, Color text, Color surface) {
        double ratio = contrast(text, surface);
        assertTrue(ratio >= 4.5, theme + ": " + what + " on " + StudioTheme.hex(surface) + " is " + ratio);
    }

    @Test
    void savedNamesOfTheOldPalettesMapToTheNearestTheme() {
        Map<String, ThemePreset> expected = Map.of(
                "OBSIDIAN", ThemePreset.NOITE, "MIDNIGHT", ThemePreset.NOITE, "NORD", ThemePreset.NOITE,
                "ROSEWOOD", ThemePreset.NOGUEIRA, "PAPER", ThemePreset.ESTUDIO,
                " feltro ", ThemePreset.FELTRO, "<x>", ThemePreset.ESTUDIO, "", ThemePreset.ESTUDIO);
        expected.forEach((name, theme) -> assertEquals(theme, ThemePreset.fromName(name), name));
        assertEquals(ThemePreset.ESTUDIO, ThemePreset.fromName(null));
    }

    @Test
    void handColoursFollowTheTheme() {
        for (ThemePreset t : ThemePreset.values()) {
            StudioTheme.apply(t);
            assertEquals(t.leftHand(), StudioTheme.LEFT_HAND);
            assertEquals(t.rightHand(), StudioTheme.RIGHT_HAND);
        }
    }

    @Test
    void onlyInstalledFontsAreOffered() {
        assertEquals(List.of(FontChoice.INSTRUMENT), FontChoice.available(Set.of()));
        assertEquals(List.of(FontChoice.INSTRUMENT, FontChoice.MANROPE), FontChoice.available(Set.of("Manrope")));
        assertEquals("Manrope", FontChoice.MANROPE.resolve(Set.of("Manrope", "Poppins")));
        assertEquals("Verdana", FontChoice.ATKINSON.resolve(Set.of("Verdana")));
        for (FontChoice choice : FontChoice.available()) {
            StudioTheme.setFontChoice(choice);
            assertEquals(choice, StudioTheme.fontChoice());
            assertEquals(choice.family(), StudioTheme.FONT_UI.getName());
        }
        assertEquals(FontChoice.INSTRUMENT, FontChoice.fromName("nope"));
    }

    @Test
    void buttonShapeChangesTheArcsOfNewComponents() {
        for (ButtonShape shape : ButtonShape.values()) {
            StudioTheme.setButtonShape(shape);
            assertEquals(shape.controlArc(), new StudioComponents.RoundedButton("x").getArc());
            assertEquals(shape.cardArc(), new StudioComponents.RoundedPanel().getArc());
            assertEquals(shape, ButtonShape.fromName(shape.name().toLowerCase(java.util.Locale.ROOT)));
        }
        assertEquals(ButtonShape.SUAVE, ButtonShape.fromName(null));
        assertFalse(ButtonShape.RETA.controlArc() == ButtonShape.PILULA.controlArc());
    }

    private static double contrast(Color a, Color b) {
        double l1 = luminance(a);
        double l2 = luminance(b);
        return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
    }

    private static double luminance(Color c) {
        return 0.2126 * channel(c.getRed()) + 0.7152 * channel(c.getGreen()) + 0.0722 * channel(c.getBlue());
    }

    private static double channel(int value) {
        double v = value / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }
}
