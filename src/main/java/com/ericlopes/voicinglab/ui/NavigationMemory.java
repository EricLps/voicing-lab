package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.theory.Area;
import com.ericlopes.voicinglab.theory.ModeId;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Remembers the last screen used in each {@link Area}. Kept in memory; {@link #restore(Map)} and
 * {@link #setListener(BiConsumer)} are the hooks for whoever wants to save it.
 */
public final class NavigationMemory {

    private final Map<Area, ModeId> last = new EnumMap<>(Area.class);
    private BiConsumer<Area, ModeId> listener;

    /** Screen to open when the area is clicked. */
    public ModeId screenFor(Area area) {
        return last.getOrDefault(area, area.firstMode());
    }

    public void visit(ModeId mode) {
        ModeId previous = last.put(mode.area(), mode);
        if (previous != mode && listener != null) {
            listener.accept(mode.area(), mode);
        }
    }

    /** Snapshot of the visited areas. */
    public Map<Area, ModeId> snapshot() {
        return Map.copyOf(last);
    }

    /** Loads a saved snapshot, ignoring screens that no longer belong to their area. */
    public void restore(Map<Area, ModeId> saved) {
        if (saved == null) {
            return;
        }
        saved.forEach((area, mode) -> {
            if (area != null && mode != null && mode.area() == area) {
                last.put(area, mode);
            }
        });
    }

    /** Called with the area and its new last screen whenever it changes. */
    public void setListener(BiConsumer<Area, ModeId> listener) {
        this.listener = listener;
    }
}
