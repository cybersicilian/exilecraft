package com.cybersicilian.exile.rules.survey;

/**
 * Map pixels and the work in them (#520): which of two drawings of one pixel is the finer, and two sheets of one square
 * merged at the survey desk into one keeping the finer of each pixel (#2973). A pixel is packed as vanilla packs it,
 * {@code colour << 2 | shade}, colour 0 being blank; the shade is vanilla's brightness ordinal (LOW, NORMAL, HIGH,
 * LOWEST). The outline drawer's two inks are its {@code outline} colour at NORMAL and at LOWEST. Pure, so the rule is
 * tested without the game, and Exile Core's desk and Exile Wilderness's ink share it.
 */
public final class MapSheets {
    /** Vanilla's NORMAL and LOWEST shades: the outline's plain land and its ink. */
    public static final int NORMAL = 1, LOWEST = 3;

    private MapSheets() {}

    /**
     * Whether a pixel already on the map is finer work than an outline-only drawer can do, so that drawer leaves it (a
     * less skilled drawer never overwrites better work; a more skilled one redraws the outline). Finer is any land pixel
     * the outline's own two inks can't have made: blank and water pixels are not finer, since the outline draws over
     * blank and vanilla keeps water.
     */
    public static boolean finerThanOutline(int colour, int shade, int outlineColour, int waterColour) {
        if (colour == 0 || colour == waterColour) return false;
        return colour != outlineColour || (shade != NORMAL && shade != LOWEST);
    }

    /** {@link #finerThanOutline} for a packed pixel. */
    public static boolean finer(byte packed, int outlineColour, int waterColour) {
        return finerThanOutline((packed & 0xFF) >> 2, packed & 3, outlineColour, waterColour);
    }

    /** Whether a packed pixel is drawn at all. */
    public static boolean drawn(byte packed) {
        return (packed & 0xFF) >> 2 != 0;
    }

    /**
     * The finer of two drawings of one pixel: the one finer than the outline, the first's when both are; else the one
     * drawn, the first's when both are; blank when neither is.
     */
    public static byte merge(byte a, byte b, int outlineColour, int waterColour) {
        if (finer(a, outlineColour, waterColour)) return a;
        if (finer(b, outlineColour, waterColour)) return b;
        return drawn(a) || !drawn(b) ? a : b;
    }

    /** Two sheets of one square merged pixel by pixel ({@link #merge}); a new array, the sheets untouched. */
    public static byte[] merge(byte[] a, byte[] b, int outlineColour, int waterColour) {
        if (a.length != b.length) throw new IllegalArgumentException("sheets of different sizes: " + a.length + ", " + b.length);
        byte[] out = new byte[a.length];
        for (int i = 0; i < a.length; i++) out[i] = merge(a[i], b[i], outlineColour, waterColour);
        return out;
    }
}
