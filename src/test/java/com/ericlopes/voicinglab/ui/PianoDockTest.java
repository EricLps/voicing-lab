package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.theory.AccidentalMode;
import com.ericlopes.voicinglab.theory.ChordQuality;
import com.ericlopes.voicinglab.theory.ChordTone;
import com.ericlopes.voicinglab.theory.Hand;
import com.ericlopes.voicinglab.theory.NotationStyle;
import com.ericlopes.voicinglab.theory.VoicedChord;
import com.ericlopes.voicinglab.theory.VoicingEngine;
import com.ericlopes.voicinglab.theory.VoicingStyle;
import com.ericlopes.voicinglab.ui.PianoDockPanel.KeyColor;
import com.ericlopes.voicinglab.ui.PianoDockPanel.Mark;
import com.ericlopes.voicinglab.ui.PianoDockPanel.MarkState;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PianoDockTest {

    @Test
    void chordTonesAreColouredByHandWhateverColourTheViewAsksFor() {
        PianoDockPanel dock = new PianoDockPanel();
        VoicedChord chord = chord(0, ChordQuality.MAJ9);
        Map<Integer, KeyColor> anyColour = new java.util.HashMap<>();
        for (ChordTone tone : chord.tones()) {
            anyColour.put(tone.midi(), new KeyColor(StudioTheme.WARNING));
        }
        dock.setState(chord, null, "vl", anyColour, Set.of(41), Set.of(), true);

        assertEquals(chord.tones().size(), dock.getMarks().size());
        for (ChordTone tone : chord.tones()) {
            Mark mark = dock.getMarks().stream().filter(m -> m.midi() == tone.midi()).findFirst().orElseThrow();
            assertEquals(tone.hand() == Hand.LH ? MarkState.LEFT : MarkState.RIGHT, mark.state());
            assertEquals(tone.label(), mark.degree());
        }
        assertEquals(Set.of(41), dock.getGhosts());
    }

    @Test
    void looseNotesTakeTheHandOfTheirSideAndErrorsAreMarked() {
        PianoDockPanel dock = new PianoDockPanel();
        dock.setState(null, "", "input", Map.of(
                48, new KeyColor(StudioTheme.SUCCESS),
                64, new KeyColor(StudioTheme.PRIMARY),
                66, new KeyColor(StudioTheme.ERROR),
                72, new KeyColor(StudioTheme.LEFT_HAND)
        ), Set.of(), Set.of(), true);
        assertEquals(List.of(MarkState.LEFT, MarkState.RIGHT, MarkState.WRONG, MarkState.LEFT),
                dock.getMarks().stream().map(Mark::state).toList());
    }

    @Test
    void markersNeverCollideForAnyChordAtTheSmallestWidth() {
        double white = 980.0 / PianoDockPanel.WHITE_KEY_COUNT;
        PianoDockPanel dock = new PianoDockPanel();
        dock.setSize(980, dock.getPreferredSize().height);
        dock.doLayout();
        assertEquals(white / 2, dock.keyCenterX(41), 1.0);
        for (int root = 0; root < 12; root++) {
            for (ChordQuality quality : ChordQuality.values()) {
                for (VoicingStyle style : VoicingStyle.values()) {
                    VoicedChord chord = VoicingEngine.applyVoicing(
                            root, quality, style, AccidentalMode.FLAT, NotationStyle.BR, "", null);
                    int[] centers = chord.tones().stream().mapToInt(ChordTone::midi).sorted()
                            .map(dock::keyCenterX).toArray();
                    int[] widths = new int[centers.length];
                    java.util.Arrays.fill(widths, 32);
                    int[] levels = MarkerLayout.assign(centers, widths, 2);
                    assertNotNull(levels, chord.symbol() + " " + style);
                    assertFree(centers, widths, levels);
                }
            }
        }
    }

    private static void assertFree(int[] centers, int[] widths, int[] levels) {
        for (int i = 0; i < centers.length; i++) {
            for (int j = i + 1; j < centers.length; j++) {
                int distance = centers[j] - centers[i];
                if (levels[i] == levels[j]) {
                    assertTrue(distance >= (widths[i] + widths[j]) / 2);
                } else {
                    int lower = levels[i] < levels[j] ? i : j;
                    assertTrue(distance >= widths[lower] / 2, "stem crosses a text");
                }
            }
        }
    }

    @Test
    void closeMarkersUseTwoLevelsAndImpossibleClustersAreReported() {
        assertArrayEquals(new int[]{0, 1, 0}, MarkerLayout.assign(new int[]{0, 24, 48}, new int[]{30, 30, 30}, 2));
        assertNull(MarkerLayout.assign(new int[]{0, 24}, new int[]{30, 30}, 1));
        assertEquals(List.of(0, 2), MarkerLayout.keepOnOneLevel(new int[]{0, 24, 48}, new int[]{30, 30, 30}));
    }

    @Test
    void paintsEveryKeyLitAtAnyWidth() {
        PianoDockPanel dock = new PianoDockPanel();
        List<Mark> all = new java.util.ArrayList<>();
        for (int m = PianoDockPanel.MIN_MIDI; m <= PianoDockPanel.MAX_MIDI; m++) {
            all.add(new Mark(m, "b13", "Gb", MarkState.values()[m % 4]));
        }
        dock.showMarks(all, Set.of());
        for (int width : new int[]{320, 980, 1280, 2560}) {
            dock.setSize(width, dock.getPreferredSize().height);
            dock.doLayout();
            BufferedImage image = new BufferedImage(width, dock.getHeight(), BufferedImage.TYPE_INT_RGB);
            dock.printAll(image.createGraphics());
        }
        dock.clearMarks();
        assertTrue(dock.getMarks().isEmpty());
    }

    private static VoicedChord chord(int root, ChordQuality quality) {
        return VoicingEngine.applyVoicing(
                root, quality, VoicingStyle.ABERTO, AccidentalMode.FLAT, NotationStyle.BR, "", null);
    }
}
