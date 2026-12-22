package com.ericlopes.voicinglab.ui;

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
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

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
    private static final Map<Integer, Icon> LOGO_CACHE = new ConcurrentHashMap<>();

    private StudioIcons() {
    }

    public enum Glyph {
        MODE_LESSONS,
        MODE_GRID,
        MODE_METRONOME,
        MODE_INPUT,
        MODE_EAR,
        MODE_ARPEGGIO,
        MODE_VOICE_LEADING,
        MODE_REHARM,
        MODE_JAM,
        MODE_WORKOUT,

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
        Glyph glyph = switch (Objects.requireNonNull(mode, "mode")) {
            case LESSONS -> Glyph.MODE_LESSONS;
            case GRID -> Glyph.MODE_GRID;
            case METRONOME -> Glyph.MODE_METRONOME;
            case INPUT -> Glyph.MODE_INPUT;
            case EAR -> Glyph.MODE_EAR;
            case ARPEGGIO -> Glyph.MODE_ARPEGGIO;
            case VOICE_LEADING -> Glyph.MODE_VOICE_LEADING;
            case REHARM -> Glyph.MODE_REHARM;
            case JAM -> Glyph.MODE_JAM;
            case WORKOUT -> Glyph.MODE_WORKOUT;
        };
        return get(glyph, size, color);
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

    public static void clearThemeCaches() {
        LOGO_CACHE.clear();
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
        return icon;
    }

    /**
     * Brand mark for the IconRail: crisp geometric piano voicing bars (zero glow, flat studio colors).
     */
    public static Icon logoBars(int size) {
        Icon cached = LOGO_CACHE.get(size);
        if (cached != null) {
            return cached;
        }
        if (LOGO_CACHE.size() >= MAX_CACHE_SIZE) {
            LOGO_CACHE.clear();
        }
        return LOGO_CACHE.computeIfAbsent(size, LogoBarsIcon::new);
    }

    private static final class LogoBarsIcon implements Icon {
        private final int size;

        private LogoBarsIcon(int size) {
            this.size = size;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                StudioTheme.applyHints(g2);
                g2.translate(x, y);
                double s = size / 24.0;
                g2.scale(s, s);

                g2.setColor(StudioTheme.ACCENT);
                g2.fill(new RoundRectangle2D.Double(1, 1, 22, 22, 6, 6));
                g2.setColor(StudioTheme.BORDER_STRONG);
                g2.setStroke(StudioTheme.STROKE_1);
                g2.draw(new RoundRectangle2D.Double(1, 1, 22, 22, 6, 6));

                // Five voicing bars representing 2 LH + 3 RH open voicing
                g2.setColor(StudioTheme.PRIMARY);
                g2.fill(new RoundRectangle2D.Double(5, 11, 2.2, 8, 1.1, 1.1));
                g2.setColor(StudioTheme.SUCCESS);
                g2.fill(new RoundRectangle2D.Double(8.4, 8, 2.2, 11, 1.1, 1.1));

                g2.setColor(StudioTheme.CHART3);
                g2.fill(new RoundRectangle2D.Double(12.6, 5.5, 2.2, 13.5, 1.1, 1.1));
                g2.setColor(StudioTheme.WARNING);
                g2.fill(new RoundRectangle2D.Double(16.0, 9.0, 2.2, 10, 1.1, 1.1));
                g2.setColor(StudioTheme.FG);
                g2.fill(new RoundRectangle2D.Double(19.4, 12.5, 1.6, 6.5, 0.8, 0.8));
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
            case MODE_LESSONS -> {
                // Open book
                Path2D.Double p = new Path2D.Double();
                p.moveTo(12, 6);
                p.quadTo(8, 4.5, 3.5, 5.5);
                p.lineTo(3.5, 18.5);
                p.quadTo(8, 17.5, 12, 19);
                p.quadTo(16, 17.5, 20.5, 18.5);
                p.lineTo(20.5, 5.5);
                p.quadTo(16, 4.5, 12, 6);
                p.moveTo(12, 6);
                p.lineTo(12, 19);
                g2.draw(p);
            }
            case MODE_GRID -> {
                g2.draw(new RoundRectangle2D.Double(3.5, 3.5, 7, 7, 2, 2));
                g2.draw(new RoundRectangle2D.Double(13.5, 3.5, 7, 7, 2, 2));
                g2.draw(new RoundRectangle2D.Double(3.5, 13.5, 7, 7, 2, 2));
                g2.draw(new RoundRectangle2D.Double(13.5, 13.5, 7, 7, 2, 2));
            }
            case MODE_METRONOME -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(7, 20);
                p.lineTo(10, 4);
                p.lineTo(14, 4);
                p.lineTo(17, 20);
                p.closePath();
                g2.draw(p);
                g2.draw(new Line2D.Double(12, 16, 17.5, 7));
                g2.fill(new Ellipse2D.Double(15.2, 8.2, 2.8, 2.8));
            }
            case MODE_INPUT -> {
                // Piano keys mini icon
                g2.draw(new RoundRectangle2D.Double(3, 5, 18, 14, 2.5, 2.5));
                g2.draw(new Line2D.Double(9, 5, 9, 19));
                g2.draw(new Line2D.Double(15, 5, 15, 19));
                fillRectCompat(g2, 7.4, 5, 3.2, 8);
                fillRectCompat(g2, 13.4, 5, 3.2, 8);
            }
            case MODE_EAR -> {
                // Clean headphones
                g2.draw(new Arc2D.Double(4.5, 4.5, 15, 15, 0, 180, Arc2D.OPEN));
                g2.draw(new RoundRectangle2D.Double(3.5, 12, 4, 7, 2, 2));
                g2.draw(new RoundRectangle2D.Double(16.5, 12, 4, 7, 2, 2));
            }
            case MODE_ARPEGGIO -> {
                // Ascending connected steps
                g2.draw(new Line2D.Double(4, 18, 9, 13));
                g2.draw(new Line2D.Double(9, 13, 14, 10));
                g2.draw(new Line2D.Double(14, 10, 20, 5));
                g2.fill(new Ellipse2D.Double(2.5, 16.5, 3.4, 3.4));
                g2.fill(new Ellipse2D.Double(7.5, 11.5, 3.4, 3.4));
                g2.fill(new Ellipse2D.Double(12.5, 8.5, 3.4, 3.4));
                g2.fill(new Ellipse2D.Double(18.0, 3.5, 3.4, 3.4));
            }
            case MODE_VOICE_LEADING -> {
                // Two columns linked by smooth voice lines
                g2.fill(new Ellipse2D.Double(3.5, 5.5, 3.2, 3.2));
                g2.fill(new Ellipse2D.Double(3.5, 10.5, 3.2, 3.2));
                g2.fill(new Ellipse2D.Double(3.5, 15.5, 3.2, 3.2));
                g2.fill(new Ellipse2D.Double(17.3, 5.5, 3.2, 3.2));
                g2.fill(new Ellipse2D.Double(17.3, 12.0, 3.2, 3.2));
                g2.fill(new Ellipse2D.Double(17.3, 16.0, 3.2, 3.2));
                g2.draw(new Line2D.Double(6.7, 7.1, 17.3, 7.1));
                g2.draw(new Line2D.Double(6.7, 12.1, 17.3, 13.6));
                g2.draw(new Line2D.Double(6.7, 17.1, 17.3, 17.6));
            }
            case MODE_REHARM -> {
                // Sliders / harmonic swap
                g2.draw(new Line2D.Double(4, 7, 20, 7));
                g2.draw(new Line2D.Double(4, 12, 20, 12));
                g2.draw(new Line2D.Double(4, 17, 20, 17));
                g2.fill(new Ellipse2D.Double(7, 4.8, 4.4, 4.4));
                g2.fill(new Ellipse2D.Double(13.5, 9.8, 4.4, 4.4));
                g2.fill(new Ellipse2D.Double(9.5, 14.8, 4.4, 4.4));
            }
            case MODE_JAM -> {
                // Loop / cycle arrows
                g2.draw(new Arc2D.Double(4.5, 5.5, 15, 13, 15, 150, Arc2D.OPEN));
                g2.draw(new Arc2D.Double(4.5, 5.5, 15, 13, 195, 150, Arc2D.OPEN));
                Path2D.Double topArr = new Path2D.Double();
                topArr.moveTo(16.5, 5.5);
                topArr.lineTo(19.6, 8.2);
                topArr.lineTo(16.0, 9.6);
                g2.draw(topArr);
                Path2D.Double botArr = new Path2D.Double();
                botArr.moveTo(7.5, 18.5);
                botArr.lineTo(4.4, 15.8);
                botArr.lineTo(8.0, 14.4);
                g2.draw(botArr);
            }
            case MODE_WORKOUT -> {
                // Three-bar progress / target trail
                g2.draw(new Ellipse2D.Double(4, 4, 16, 16));
                g2.draw(new Ellipse2D.Double(8.2, 8.2, 7.6, 7.6));
                g2.fill(new Ellipse2D.Double(10.6, 10.6, 2.8, 2.8));
            }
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
