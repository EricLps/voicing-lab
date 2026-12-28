package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.theory.Area;
import com.ericlopes.voicinglab.theory.ModeId;
import org.junit.jupiter.api.Test;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComponentsTest {

    @Test
    void iconOnlyButtonsTakeTheirAccessibleNameFromTheTooltip() {
        assertEquals("Ouvir passagem", StudioComponents.iconButton(null, "Ouvir passagem")
                .getAccessibleContext().getAccessibleName());
    }

    @Test
    void controlsAreAtLeastThirtySixPixelsHigh() {
        List<Dimension> sizes = List.of(
                StudioComponents.primaryButton("a", null).getPreferredSize(),
                StudioComponents.studioButton("a", null).getPreferredSize(),
                StudioComponents.ghostButton("a", null).getPreferredSize(),
                StudioComponents.iconButton(null, "a").getPreferredSize(),
                StudioComponents.segmentedGroup(List.of("a", "b"), 0, null).getPreferredSize(),
                StudioComponents.segmentedBar(List.of(new StudioComponents.Segment("a", null)), 0, null).getPreferredSize(),
                StudioComponents.dropdown(List.of("a"), 0, s -> s, null).getPreferredSize(),
                StudioComponents.requirementRow("a", 0, 1, "t", null).getPreferredSize(),
                StudioComponents.exampleRow("a", "b", null).getPreferredSize());
        for (Dimension d : sizes) {
            assertTrue(d.height >= StudioTheme.CONTROL_HEIGHT, d.toString());
        }
    }

    @Test
    void dropdownKeepsSelectionAndPrefix() {
        StudioComponents.Dropdown<String> d = StudioComponents.dropdown(List.of("C", "D"), 1, s -> s, null);
        d.setPrefix("Tom de ");
        assertEquals("Tom de D", d.getText());
        d.setItems(List.of("G"), 5);
        assertEquals("G", d.getSelectedItem());
        d.setItems(List.of(), 0);
        assertEquals("Tom de", d.getText());
    }

    @Test
    void requirementRowDescribesItsProgress() {
        StudioComponents.RequirementRow row = StudioComponents.requirementRow("De memória", 1, 3, "t", null);
        assertEquals("De memória, 1 de 3", row.getAccessibleContext().getAccessibleName());
        row.setProgress(3, 3);
        assertEquals("Feito", row.statusText());
    }

    @Test
    void everyModeHasAreaIconAndCompleteGuide() {
        int total = 0;
        for (Area area : Area.values()) {
            total += area.modes().size();
            assertEquals(18, StudioIcons.forArea(area, 18, null).getIconWidth());
        }
        assertEquals(ModeId.values().length, total);
        assertEquals(List.of(ModeId.EAR, ModeId.VOICE_LEADING, ModeId.ARPEGGIO, ModeId.METRONOME), Area.PRATICAR.modes());
        assertEquals(List.of(ModeId.REHARM, ModeId.GRID, ModeId.JAM), Area.COMPOR.modes());
        for (ModeId mode : ModeId.values()) {
            assertEquals(18, StudioIcons.forMode(mode, 18, null).getIconWidth());
            assertEquals(3, mode.guideSteps().size());
            String text = mode.guideGoal() + mode.guideSteps() + mode.guideTip();
            assertTrue(text.indexOf('\u2014') < 0 && text.indexOf('\u2013') < 0, mode + " uses a dash");
        }
    }

    @Test
    void iconArcsStayInsideTheGrid() {
        java.awt.geom.Rectangle2D circle = StudioIcons.parsePath("M10 3a7 7 0 1 0 0 14a7 7 0 1 0 0-14").getBounds2D();
        assertEquals(3, circle.getX(), 0.05);
        assertEquals(14, circle.getWidth(), 0.05);
        assertEquals(14, circle.getHeight(), 0.05);
    }

    @Test
    void navigationRemembersTheLastScreenOfEachArea() {
        NavigationMemory memory = new NavigationMemory();
        List<String> saved = new ArrayList<>();
        memory.setListener((area, mode) -> saved.add(area + "=" + mode));
        assertEquals(ModeId.EAR, memory.screenFor(Area.PRATICAR));
        memory.visit(ModeId.ARPEGGIO);
        memory.visit(ModeId.GRID);
        memory.visit(ModeId.GRID);
        assertEquals(ModeId.ARPEGGIO, memory.screenFor(Area.PRATICAR));
        assertEquals(List.of("PRATICAR=ARPEGGIO", "COMPOR=GRID"), saved);

        NavigationMemory restored = new NavigationMemory();
        restored.restore(memory.snapshot());
        restored.restore(Map.of(Area.TEORIA, ModeId.JAM));
        assertEquals(ModeId.GRID, restored.screenFor(Area.COMPOR));
        assertEquals(ModeId.THEORY, restored.screenFor(Area.TEORIA));
    }
}
