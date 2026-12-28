package com.ericlopes.voicinglab.ui;

import com.ericlopes.voicinglab.theory.Area;
import com.ericlopes.voicinglab.theory.ModeId;

import javax.swing.Icon;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Crisp Java2D vector icons (1.6px round caps/joins, flat matte colors, cached singletons).
 */
public final class StudioIcons {

    private static final int DEFAULT_SIZE = 16;
    private static final int LG_SIZE = 20;

    private static final int MAX_CACHE_SIZE = 512;

    private record IconKey(Glyph glyph, int size, int rgb) {
    }

    private static final Map<IconKey, Icon> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Path2D.Double> SHAPES = new ConcurrentHashMap<>();
    private static final Pattern PATH_TOKEN = Pattern.compile("[A-Za-z]|-?(?:\\d+\\.?\\d*|\\.\\d+)");
    private static final int HEADER_SIZE = 18;

    // Outline paths on a 20-unit grid
    private static final String P_HOME = "M4 5h12v11H4z M4 8.5h12 M7 3v3 M13 3v3";
    private static final String P_THEORY = "M3 4.5h5a2 2 0 0 1 2 2V16a2 2 0 0 0-2-1.5H3z M17 4.5h-5a2 2 0 0 0-2 2V16a2 2 0 0 1 2-1.5h5z";
    private static final String P_EXERCISES = "M4 4h12v12H4z M7 10l2.2 2.2L13.5 8";
    private static final String P_KEYS = "M3 4h14v12H3z M7.7 4v12 M12.3 4v12";
    private static final String P_TRAILS = "M3 3h5v5H3z M12 3h5v5h-5z M3 12h5v5H3z M12 12h5v5h-5z";
    private static final String P_TARGET = "M10 3a7 7 0 1 0 0 14a7 7 0 1 0 0-14 M10 7a3 3 0 1 0 0 6a3 3 0 1 0 0-6";
    private static final String P_EAR = "M4 12v-2a6 6 0 0 1 12 0v2 M4 12h3v4H5a1 1 0 0 1-1-1z M16 12h-3v4h2a1 1 0 0 0 1-1z";
    private static final String P_LEADING = "M3 6c6 0 8 8 14 8 M3 14c6 0 8-8 14-8";
    private static final String P_ARPEGGIO = "M4 16v-3 M8 16v-6 M12 16V7 M16 16V4";
    private static final String P_RHYTHM = "M7 3h6l3 14H4z M10 13l5-7";
    private static final String P_COMPOSE = "M4 16l1-4L13.5 3.5l3 3L8 15z M11.5 5.5l3 3";
    private static final String P_GRID = "M3 4h14v12H3z M3 8h14 M3 12h14 M10 4v12";
    private static final String P_LOOP = "M4 9V8a2 2 0 0 1 2-2h10 M13 3l3 3-3 3 M16 11v1a2 2 0 0 1-2 2H4 M7 17l-3-3 3-3";
    private static final String P_FREE = "M3 10h2l2-5 3 10 3-8 2 3h2";
    private static final String P_PLUG = "M7 3v4 M13 3v4 M5 7h10v3a5 5 0 0 1-10 0z M10 15v3";
    private static final String P_SOUND = "M3 8v4h3l4 3V5L6 8z M13 7.5a4 4 0 0 1 0 5 M15.5 5a7.5 7.5 0 0 1 0 10";
    private static final String P_DROP = "M10 3c0 0 5 5 5 8.5a5 5 0 0 1-10 0C5 8 10 3 10 3z";
    private static final String P_INFO = "M10 3a7 7 0 1 0 0 14a7 7 0 1 0 0-14 M10 9.5v4 M10 6.4v.1";

    private static final String P_COMPARE = "M4 7h12l-3-3 M16 13H4l3 3";
    private static final String P_VARY = "M3 6h7 M15 6h2 M10 4h5v4h-5z M3 14h2 M10 14h7 M5 12h5v4H5z";
    private static final String P_IDEA = "M7.5 14h5 M8.2 17h3.6 M10 3a5 5 0 0 0-3 9c.4.4.5 1 .5 2h5c0-1 .1-1.6.5-2a5 5 0 0 0-3-9";
    private static final String P_MORE = "M4 6h12 M4 10h12 M4 14h7";
    private static final String P_LOCK = "M5 9h10v8H5z M7 9V6.5a3 3 0 0 1 6 0V9";
    private static final String P_SKIP = "M5 4l7 6-7 6z M15 4v12";

    private StudioIcons() {
    }

    public enum Glyph {
        PLAY,
        PLAY_LG,
        PAUSE,
        PLUS,
        MINUS,
        CHEV_L,
        CHEV_R,
        CHEV_D,
        CHEV_U,
        VOL,
        EYE,
        EYE_OFF,
        SHUFFLE,
        ZEN,
        HELP,
        GUIDE_BOOK,
        CHECK,
        CLOSE,
        EDIT,
        TRASH,
        ARROW_UR,
        MIDI_DIN,
        SPARK,
        RESET,
        PALETTE
    }

    public static Icon forMode(ModeId mode, Color color) {
        return forMode(mode, 18, color);
    }

    public static Icon forMode(ModeId mode, int size, Color color) {
        return new PathIcon(shape(switch (Objects.requireNonNull(mode, "mode")) {
            case HOME -> P_HOME;
            case THEORY -> P_THEORY;
            case EXERCISES -> P_EXERCISES;
            case LESSONS -> P_KEYS;
            case WORKOUT -> P_TRAILS;
            case EAR -> P_EAR;
            case VOICE_LEADING -> P_LEADING;
            case ARPEGGIO -> P_ARPEGGIO;
            case METRONOME -> P_RHYTHM;
            case REHARM -> P_COMPOSE;
            case GRID -> P_GRID;
            case JAM -> P_LOOP;
            case INPUT -> P_FREE;
        }), size, color);
    }

    public static Icon forArea(Area area, int size, Color color) {
        return new PathIcon(shape(switch (Objects.requireNonNull(area, "area")) {
            case HOJE -> P_HOME;
            case TEORIA -> P_THEORY;
            case VOICINGS -> P_KEYS;
            case PRATICAR -> P_TARGET;
            case COMPOR -> P_COMPOSE;
            case LIVRE -> P_FREE;
        }), size, color);
    }

    public static Icon midiPlug(Color color) {
        return new PathIcon(shape(P_PLUG), HEADER_SIZE, color);
    }

    public static Icon sound(Color color) {
        return new PathIcon(shape(P_SOUND), HEADER_SIZE, color);
    }

    public static Icon keyboard(Color color) {
        return new PathIcon(shape(P_KEYS), HEADER_SIZE, color);
    }

    public static Icon appearance(Color color) {
        return new PathIcon(shape(P_DROP), HEADER_SIZE, color);
    }

    public static Icon info(Color color) {
        return new PathIcon(shape(P_INFO), HEADER_SIZE, color);
    }

    /** Two opposite arrows: this one against that one. */
    public static Icon compare(Color color) {
        return new PathIcon(shape(P_COMPARE), HEADER_SIZE, color);
    }

    /** Two sliders: options of the current content. */
    public static Icon vary(Color color) {
        return new PathIcon(shape(P_VARY), HEADER_SIZE, color);
    }

    /** Light bulb. */
    public static Icon idea(Color color) {
        return new PathIcon(shape(P_IDEA), HEADER_SIZE, color);
    }

    /** Lines of text: details of the current content. */
    public static Icon details(Color color) {
        return new PathIcon(shape(P_MORE), HEADER_SIZE, color);
    }

    public static Icon target(Color color) {
        return new PathIcon(shape(P_TARGET), HEADER_SIZE, color);
    }

    public static Icon lock(Color color) {
        return new PathIcon(shape(P_LOCK), HEADER_SIZE, color);
    }

    public static Icon skip(Color color) {
        return new PathIcon(shape(P_SKIP), HEADER_SIZE, color);
    }

    public static Icon play(Color color) {
        return get(Glyph.PLAY, DEFAULT_SIZE, color);
    }

    public static Icon playLg(Color color) {
        return get(Glyph.PLAY_LG, LG_SIZE, color);
    }

    public static Icon pause(Color color) {
        return get(Glyph.PAUSE, DEFAULT_SIZE, color);
    }

    public static Icon plus(Color color) {
        return get(Glyph.PLUS, DEFAULT_SIZE, color);
    }

    public static Icon minus(Color color) {
        return get(Glyph.MINUS, DEFAULT_SIZE, color);
    }

    public static Icon chevL(Color color) {
        return get(Glyph.CHEV_L, DEFAULT_SIZE, color);
    }

    public static Icon chevR(Color color) {
        return get(Glyph.CHEV_R, DEFAULT_SIZE, color);
    }

    public static Icon chevD(Color color) {
        return get(Glyph.CHEV_D, DEFAULT_SIZE, color);
    }

    public static Icon chevU(Color color) {
        return get(Glyph.CHEV_U, DEFAULT_SIZE, color);
    }

    public static Icon vol(Color color) {
        return get(Glyph.VOL, DEFAULT_SIZE, color);
    }

    public static Icon eye(Color color) {
        return get(Glyph.EYE, DEFAULT_SIZE, color);
    }

    public static Icon eyeOff(Color color) {
        return get(Glyph.EYE_OFF, DEFAULT_SIZE, color);
    }

    public static Icon shuffle(Color color) {
        return get(Glyph.SHUFFLE, DEFAULT_SIZE, color);
    }

    public static Icon zen(Color color) {
        return get(Glyph.ZEN, DEFAULT_SIZE, color);
    }

    public static Icon help(Color color) {
        return get(Glyph.HELP, DEFAULT_SIZE, color);
    }

    public static Icon guideBook(Color color) {
        return get(Glyph.GUIDE_BOOK, 18, color);
    }

    public static Icon check(Color color) {
        return get(Glyph.CHECK, DEFAULT_SIZE, color);
    }

    public static Icon close(Color color) {
        return get(Glyph.CLOSE, DEFAULT_SIZE, color);
    }

    public static Icon edit(Color color) {
        return get(Glyph.EDIT, DEFAULT_SIZE, color);
    }

    public static Icon trash(Color color) {
        return get(Glyph.TRASH, DEFAULT_SIZE, color);
    }

    public static Icon arrowUR(Color color) {
        return get(Glyph.ARROW_UR, DEFAULT_SIZE, color);
    }

    public static Icon midiDin(Color color) {
        return get(Glyph.MIDI_DIN, DEFAULT_SIZE, color);
    }

    public static Icon spark(Color color) {
        return get(Glyph.SPARK, DEFAULT_SIZE, color);
    }

    public static Icon reset(Color color) {
        return get(Glyph.RESET, DEFAULT_SIZE, color);
    }

    public static Icon palette(Color color) {
        return get(Glyph.PALETTE, DEFAULT_SIZE, color);
    }

    public static Icon get(Glyph glyph, int size, Color color) {
        Color safeColor = color == null ? StudioTheme.FG : color;
        IconKey key = new IconKey(glyph, size, safeColor.getRGB());
        Icon cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        if (CACHE.size() >= MAX_CACHE_SIZE) {
            CACHE.clear();
        }
        return CACHE.computeIfAbsent(key, k -> new VectorIcon(glyph, size, safeColor));
    }

    /**
     * Returns a tinted copy of {@code icon}. For {@link VectorIcon}, reuses the cached vector glyph.
     */
    public static Icon tinted(Icon icon, Color color) {
        if (icon instanceof VectorIcon v) {
            return get(v.glyph, v.size, color);
        }
        if (icon instanceof PathIcon p) {
            return new PathIcon(p.path, p.size, color);
        }
        return icon;
    }

    private static Path2D.Double shape(String svg) {
        return SHAPES.computeIfAbsent(svg, StudioIcons::parsePath);
    }

    /**
     * Parses the small SVG path subset used by the icon set: {@code M L H V C A Z}, absolute and
     * relative, with circular unrotated arcs.
     */
    static Path2D.Double parsePath(String svg) {
        Path2D.Double path = new Path2D.Double();
        Matcher m = PATH_TOKEN.matcher(svg);
        List<String> tokens = new ArrayList<>();
        while (m.find()) {
            tokens.add(m.group());
        }
        double x = 0;
        double y = 0;
        double startX = 0;
        double startY = 0;
        char cmd = 'M';
        int i = 0;
        while (i < tokens.size()) {
            String t = tokens.get(i);
            if (Character.isLetter(t.charAt(0))) {
                cmd = t.charAt(0);
                i++;
                if (cmd == 'Z' || cmd == 'z') {
                    path.closePath();
                    x = startX;
                    y = startY;
                    continue;
                }
            }
            boolean rel = Character.isLowerCase(cmd);
            double ox = rel ? x : 0;
            double oy = rel ? y : 0;
            switch (Character.toUpperCase(cmd)) {
                case 'M' -> {
                    x = ox + num(tokens, i);
                    y = oy + num(tokens, i + 1);
                    i += 2;
                    path.moveTo(x, y);
                    startX = x;
                    startY = y;
                    cmd = rel ? 'l' : 'L';
                }
                case 'L' -> {
                    x = ox + num(tokens, i);
                    y = oy + num(tokens, i + 1);
                    i += 2;
                    path.lineTo(x, y);
                }
                case 'H' -> {
                    x = ox + num(tokens, i++);
                    path.lineTo(x, y);
                }
                case 'V' -> {
                    y = oy + num(tokens, i++);
                    path.lineTo(x, y);
                }
                case 'C' -> {
                    path.curveTo(ox + num(tokens, i), oy + num(tokens, i + 1),
                            ox + num(tokens, i + 2), oy + num(tokens, i + 3),
                            ox + num(tokens, i + 4), oy + num(tokens, i + 5));
                    x = ox + num(tokens, i + 4);
                    y = oy + num(tokens, i + 5);
                    i += 6;
                }
                case 'A' -> {
                    double r = num(tokens, i);
                    boolean large = num(tokens, i + 3) != 0;
                    boolean sweep = num(tokens, i + 4) != 0;
                    double ex = ox + num(tokens, i + 5);
                    double ey = oy + num(tokens, i + 6);
                    appendArc(path, x, y, ex, ey, r, large, sweep);
                    x = ex;
                    y = ey;
                    i += 7;
                }
                default -> throw new IllegalArgumentException("Unsupported path command: " + cmd);
            }
        }
        return path;
    }

    private static double num(List<String> tokens, int index) {
        return Double.parseDouble(tokens.get(index));
    }

    private static void appendArc(Path2D.Double path, double x0, double y0, double x1, double y1,
                                  double radius, boolean large, boolean sweep) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double d = Math.hypot(dx, dy);
        double r = Math.max(radius, d / 2);
        double h = Math.sqrt(Math.max(0, r * r - d * d / 4));
        double side = large == sweep ? -1 : 1;
        double cx = (x0 + x1) / 2 - side * h * dy / d;
        double cy = (y0 + y1) / 2 + side * h * dx / d;
        double a0 = Math.toDegrees(Math.atan2(-(y0 - cy), x0 - cx));
        double a1 = Math.toDegrees(Math.atan2(-(y1 - cy), x1 - cx));
        double extent = a1 - a0;
        if (sweep && extent > 0) {
            extent -= 360;
        } else if (!sweep && extent < 0) {
            extent += 360;
        }
        path.append(new Arc2D.Double(cx - r, cy - r, 2 * r, 2 * r, a0, extent, Arc2D.OPEN), true);
    }

    /** Stroked outline icon drawn on a 20-unit grid. */
    private record PathIcon(Path2D.Double path, int size, Color color) implements Icon {
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                g2.translate(x, y);
                g2.scale(size / 20.0, size / 20.0);
                g2.setColor(color == null ? StudioTheme.FG : color);
                g2.setStroke(StudioTheme.STROKE_1_6_ROUND);
                g2.draw(path);
            } finally {
                g2.dispose();
            }
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }

    private static final class VectorIcon implements Icon {
        private final Glyph glyph;
        private final int size;
        private final Color color;

        private VectorIcon(Glyph glyph, int size, Color color) {
            this.glyph = glyph;
            this.size = size;
            this.color = color;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                g2.translate(x, y);
                double scale = size / 24.0;
                g2.scale(scale, scale);
                g2.setColor(color);
                g2.setStroke(StudioTheme.STROKE_1_6_ROUND);
                drawGlyph(g2, glyph);
            } finally {
                g2.dispose();
            }
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }

    private static void drawGlyph(Graphics2D g2, Glyph glyph) {
        switch (glyph) {
            case PLAY, PLAY_LG -> {
                Path2D.Double tri = new Path2D.Double();
                tri.moveTo(7, 5);
                tri.lineTo(19, 12);
                tri.lineTo(7, 19);
                tri.closePath();
                g2.fill(tri);
            }
            case PAUSE -> {
                g2.fill(new RoundRectangle2D.Double(6, 5, 4.2, 14, 1.4, 1.4));
                g2.fill(new RoundRectangle2D.Double(13.8, 5, 4.2, 14, 1.4, 1.4));
            }
            case PLUS -> {
                g2.draw(new Line2D.Double(12, 5.5, 12, 18.5));
                g2.draw(new Line2D.Double(5.5, 12, 18.5, 12));
            }
            case MINUS -> g2.draw(new Line2D.Double(5.5, 12, 18.5, 12));
            case CHEV_L -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(15, 6);
                p.lineTo(9, 12);
                p.lineTo(15, 18);
                g2.draw(p);
            }
            case CHEV_R -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(9, 6);
                p.lineTo(15, 12);
                p.lineTo(9, 18);
                g2.draw(p);
            }
            case CHEV_D -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(6, 9);
                p.lineTo(12, 15);
                p.lineTo(18, 9);
                g2.draw(p);
            }
            case CHEV_U -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(6, 15);
                p.lineTo(12, 9);
                p.lineTo(18, 15);
                g2.draw(p);
            }
            case VOL -> {
                Path2D.Double speaker = new Path2D.Double();
                speaker.moveTo(4, 9.5);
                speaker.lineTo(8, 9.5);
                speaker.lineTo(12.5, 5.5);
                speaker.lineTo(12.5, 18.5);
                speaker.lineTo(8, 14.5);
                speaker.lineTo(4, 14.5);
                speaker.closePath();
                g2.draw(speaker);
                g2.draw(new Arc2D.Double(12, 8.2, 5.2, 7.6, -55, 110, Arc2D.OPEN));
                g2.draw(new Arc2D.Double(13.5, 5.8, 7.2, 12.4, -55, 110, Arc2D.OPEN));
            }
            case EYE -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(2.5, 12);
                p.quadTo(12, 4.5, 21.5, 12);
                p.quadTo(12, 19.5, 2.5, 12);
                g2.draw(p);
                g2.draw(new Ellipse2D.Double(9.2, 9.2, 5.6, 5.6));
            }
            case EYE_OFF -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(2.5, 12);
                p.quadTo(12, 4.5, 21.5, 12);
                p.quadTo(12, 19.5, 2.5, 12);
                g2.draw(p);
                g2.draw(new Line2D.Double(4, 4, 20, 20));
            }
            case SHUFFLE -> {
                g2.draw(new Line2D.Double(4, 7, 9, 7));
                g2.draw(new Line2D.Double(9, 7, 15, 17));
                g2.draw(new Line2D.Double(15, 17, 20, 17));
                g2.draw(new Line2D.Double(4, 17, 9, 17));
                g2.draw(new Line2D.Double(9, 17, 15, 7));
                g2.draw(new Line2D.Double(15, 7, 20, 7));
                Path2D.Double a1 = new Path2D.Double();
                a1.moveTo(17.5, 4.8);
                a1.lineTo(20, 7);
                a1.lineTo(17.5, 9.2);
                g2.draw(a1);
                Path2D.Double a2 = new Path2D.Double();
                a2.moveTo(17.5, 14.8);
                a2.lineTo(20, 17);
                a2.lineTo(17.5, 19.2);
                g2.draw(a2);
            }
            case ZEN -> {
                // Expand frame corners
                Path2D.Double p = new Path2D.Double();
                p.moveTo(4, 9); p.lineTo(4, 4); p.lineTo(9, 4);
                p.moveTo(15, 4); p.lineTo(20, 4); p.lineTo(20, 9);
                p.moveTo(20, 15); p.lineTo(20, 20); p.lineTo(15, 20);
                p.moveTo(9, 20); p.lineTo(4, 20); p.lineTo(4, 15);
                g2.draw(p);
            }
            case HELP -> {
                g2.draw(new Ellipse2D.Double(3.5, 3.5, 17, 17));
                Path2D.Double q = new Path2D.Double();
                q.moveTo(9.4, 9.2);
                q.curveTo(9.4, 7.3, 14.6, 7.3, 14.6, 9.5);
                q.curveTo(14.6, 11.1, 12, 11.3, 12, 13.4);
                g2.draw(q);
                g2.fill(new Ellipse2D.Double(11.0, 15.8, 2.0, 2.0));
            }
            case GUIDE_BOOK -> {
                g2.draw(new RoundRectangle2D.Double(4.5, 3.5, 15, 17, 2.5, 2.5));
                g2.draw(new Line2D.Double(8.5, 3.5, 8.5, 20.5));
                g2.draw(new Line2D.Double(11.5, 8.5, 16.5, 8.5));
                g2.draw(new Line2D.Double(11.5, 12.5, 16.5, 12.5));
            }
            case CHECK -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(5, 12.5);
                p.lineTo(10, 17.5);
                p.lineTo(19, 7);
                g2.draw(p);
            }
            case CLOSE -> {
                g2.draw(new Line2D.Double(6, 6, 18, 18));
                g2.draw(new Line2D.Double(18, 6, 6, 18));
            }
            case EDIT -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(4, 20);
                p.lineTo(8.5, 19);
                p.lineTo(19, 8.5);
                p.lineTo(15.5, 5);
                p.lineTo(5, 15.5);
                p.closePath();
                g2.draw(p);
            }
            case TRASH -> {
                g2.draw(new Line2D.Double(4.5, 6.5, 19.5, 6.5));
                g2.draw(new Line2D.Double(9.5, 4, 14.5, 4));
                g2.draw(new RoundRectangle2D.Double(6.5, 6.5, 11, 13.5, 2, 2));
                g2.draw(new Line2D.Double(10, 10, 10, 16.5));
                g2.draw(new Line2D.Double(14, 10, 14, 16.5));
            }
            case ARROW_UR -> {
                g2.draw(new Line2D.Double(6, 18, 18, 6));
                Path2D.Double a = new Path2D.Double();
                a.moveTo(9, 6);
                a.lineTo(18, 6);
                a.lineTo(18, 15);
                g2.draw(a);
            }
            case MIDI_DIN -> {
                g2.draw(new Ellipse2D.Double(3.5, 3.5, 17, 17));
                g2.fill(new Ellipse2D.Double(10.8, 6.8, 2.4, 2.4));
                g2.fill(new Ellipse2D.Double(6.6, 10.6, 2.4, 2.4));
                g2.fill(new Ellipse2D.Double(15.0, 10.6, 2.4, 2.4));
                g2.fill(new Ellipse2D.Double(8.2, 14.8, 2.4, 2.4));
                g2.fill(new Ellipse2D.Double(13.4, 14.8, 2.4, 2.4));
            }
            case SPARK -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(12, 3);
                p.lineTo(14.2, 9.8);
                p.lineTo(21, 12);
                p.lineTo(14.2, 14.2);
                p.lineTo(12, 21);
                p.lineTo(9.8, 14.2);
                p.lineTo(3, 12);
                p.lineTo(9.8, 9.8);
                p.closePath();
                g2.draw(p);
            }
            case RESET -> {
                g2.draw(new Arc2D.Double(4.5, 4.5, 15, 15, 50, 290, Arc2D.OPEN));
                Path2D.Double a = new Path2D.Double();
                a.moveTo(14.5, 4.2);
                a.lineTo(19.0, 6.5);
                a.lineTo(15.8, 9.8);
                g2.draw(a);
            }
            case PALETTE -> {
                g2.draw(new Ellipse2D.Double(3.5, 3.5, 17, 17));
                g2.fill(new Ellipse2D.Double(8.0, 7.6, 2.3, 2.3));
                g2.fill(new Ellipse2D.Double(13.0, 7.2, 2.3, 2.3));
                g2.fill(new Ellipse2D.Double(15.0, 11.4, 2.3, 2.3));
                g2.fill(new Ellipse2D.Double(7.2, 12.2, 2.3, 2.3));
                g2.draw(new Ellipse2D.Double(11.4, 14.2, 2.8, 2.8));
            }
        }
    }

    private static void fillRectCompat(Graphics2D g2, double x, double y, double w, double h) {
        g2.fill(new RoundRectangle2D.Double(x, y, w, h, 0.8, 0.8));
    }
}
