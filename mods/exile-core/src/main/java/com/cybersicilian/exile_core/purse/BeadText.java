package com.cybersicilian.exile_core.purse;

import com.cybersicilian.exile.rules.Coins;

/** Inline amounts for both the purse and town economy. Commons supplies the four bitmap
 * glyphs in minecraft:default alongside the bead items, so plain strings work on boards too. */
public final class BeadText {
    private static final char GARNET = '\uEAB0', TOPAZ = '\uEAB1', SAPPHIRE = '\uEAB2', DIAMOND = '\uEAB3';

    private BeadText() {}

    public static String format(long copper) {
        Coins.Purse p = Coins.split(copper);
        StringBuilder out = new StringBuilder();
        if (p.diamond() > 0) append(out, p.diamond(), DIAMOND);
        if (p.sapphire() > 0) append(out, p.sapphire(), SAPPHIRE);
        if (p.topaz() > 0) append(out, p.topaz(), TOPAZ);
        if (p.garnet() > 0 || out.isEmpty()) append(out, p.garnet(), GARNET);
        return out.toString();
    }

    private static void append(StringBuilder out, long count, char icon) {
        if (!out.isEmpty()) out.append(' ');
        out.append(count).append(icon);
    }

    public static boolean isIcon(char c) {
        return c >= GARNET && c <= DIAMOND;
    }

    /** Speech and server logs have no bitmap font. Keep surrounding prose intact. */
    public static String readable(String text) {
        StringBuilder out = null;
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!isIcon(c)) continue;
            if (out == null) out = new StringBuilder();
            String gem = switch (c) {
                case GARNET -> "garnet";
                case TOPAZ -> "topaz";
                case SAPPHIRE -> "sapphire";
                case DIAMOND -> "diamond";
                default -> throw new IllegalArgumentException("Unknown bead");
            };
            boolean one = i > 0 && text.charAt(i - 1) == '1' && (i < 2 || !Character.isDigit(text.charAt(i - 2)));
            out.append(text, start, i).append(' ').append(gem).append(one ? " bead" : " beads");
            start = i + 1;
        }
        return out == null ? text : out.append(text, start, text.length()).toString();
    }
}
