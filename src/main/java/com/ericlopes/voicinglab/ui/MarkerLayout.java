package com.ericlopes.voicinglab.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Places the degree markers above the keyboard so that neither their texts nor their stems collide.
 * Levels are counted from the keyboard up; a marker goes to the lowest level where it is free.
 */
final class MarkerLayout {

    /** Free space kept between two texts of the same level and between a text and a stem. */
    static final int GAP = 4;

    private MarkerLayout() {
    }

    /**
     * Assigns a level to every marker.
     *
     * @param centers x of each marker, in ascending order
     * @param widths  text width of each marker
     * @param levels  number of levels that fit in the available height
     * @return level of each marker, or {@code null} when they do not all fit
     */
    static int[] assign(int[] centers, int[] widths, int levels) {
        int[] out = new int[centers.length];
        Arrays.fill(out, -1);
        return place(centers, widths, levels, out, 0) ? out : null;
    }

    private static boolean place(int[] centers, int[] widths, int levels, int[] out, int i) {
        if (i == centers.length) {
            return true;
        }
        for (int level = 0; level < levels; level++) {
            if (fits(centers, widths, out, i, level)) {
                out[i] = level;
                if (place(centers, widths, levels, out, i + 1)) {
                    return true;
                }
                out[i] = -1;
            }
        }
        return false;
    }

    private static boolean fits(int[] centers, int[] widths, int[] out, int i, int level) {
        for (int j = i - 1; j >= 0; j--) {
            int distance = Math.abs(centers[i] - centers[j]);
            if (out[j] == level) {
                if (distance < (widths[i] + widths[j]) / 2 + GAP) {
                    return false;
                }
            } else {
                // The stem of the higher marker runs beside the text of the lower one.
                int lower = out[j] < level ? j : i;
                if (distance < widths[lower] / 2 + GAP) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Last resort for clusters that do not fit even in the smallest text: the markers kept are the
     * ones that fit on one level, from left to right.
     */
    static List<Integer> keepOnOneLevel(int[] centers, int[] widths) {
        List<Integer> kept = new ArrayList<>();
        int edge = Integer.MIN_VALUE;
        for (int i = 0; i < centers.length; i++) {
            if (centers[i] - widths[i] / 2 >= edge) {
                kept.add(i);
                edge = centers[i] + (widths[i] + 1) / 2 + GAP;
            }
        }
        return kept;
    }
}
