package com.ericlopes.voicinglab.ui;

import org.junit.jupiter.api.Test;

import java.awt.Font;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledFontsTest {

    @Test
    void everyChoiceIsOfferedWithItsOwnFamily() {
        assertEquals(List.of(FontChoice.values()), FontChoice.available());
        assertEquals("Instrument Sans", FontChoice.INSTRUMENT.label());
        assertEquals("Bricolage Grotesque", FontChoice.BRICOLAGE.label());
        assertEquals("Manrope", FontChoice.MANROPE.label());
        assertEquals("Atkinson Hyperlegible", FontChoice.ATKINSON.label());
    }

    @Test
    void boldIsTheRealBoldCutOfEachFamily() {
        for (FontChoice choice : FontChoice.values()) {
            Font plain = new Font(choice.family(), Font.PLAIN, 14);
            Font bold = new Font(choice.family(), Font.BOLD, 14);
            assertEquals(choice.label(), plain.getFamily());
            assertTrue(plain.getFontName().endsWith("Regular"), plain.getFontName());
            assertTrue(bold.getFontName().endsWith("Bold"), bold.getFontName());
        }
    }

    @Test
    void portugueseLettersHaveGlyphsInEveryFamily() {
        for (FontChoice choice : FontChoice.values()) {
            Font font = new Font(choice.family(), Font.PLAIN, 14);
            for (char c : "ÁÃÂÀÇÉÊÍÓÕÔÚáãâàçéêíóõôúü".toCharArray()) {
                assertTrue(font.canDisplay(c), choice.label() + " lacks " + c);
            }
        }
    }
}
