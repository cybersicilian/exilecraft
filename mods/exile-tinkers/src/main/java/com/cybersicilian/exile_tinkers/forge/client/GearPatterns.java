package com.cybersicilian.exile_tinkers.forge.client;

import com.cybersicilian.exile.rules.artifact.HeirloomStyle;

/** Inventory-resolution intaglio. Each crest has its own narrow version for rods, bow limbs and blades.
 * Five rows per cut, most significant bit on the left. The centre is reserved for the inherited stone. */
enum GearPatterns {
    ANTLER("10101 10101 01110 00100 01110", "101 101 111 010 010"),
    OWL("10001 01110 10101 01010 00100", "101 111 010 101 010"),
    OAK("00100 01110 11111 00100 01010", "010 111 111 010 101"),
    ROSE("01100 01011 11101 11010 00110", "110 011 111 110 011"),
    MOTH("10001 11011 01110 11011 10001", "101 111 010 111 101"),
    THORN("00010 10100 01111 00100 01000", "001 110 011 010 100"),
    SNAKE("01111 10000 01110 00001 11110", "111 100 111 001 110"),
    COMET("00111 00101 01110 11000 10000", "011 001 011 110 100"),
    SUN("10101 01110 11011 01110 10101", "010 111 101 111 010"),
    MOON("01110 11000 10000 11000 01110", "011 110 100 110 011"),
    EYE("00000 01110 10101 01110 00000", "000 010 101 010 000"),
    SPARK("00100 00100 11111 00100 00100", "010 010 111 010 010"),
    SCALE("00100 01010 10101 10001 01110", "010 101 101 101 010"),
    WAVE("00110 01001 10100 10011 01110", "011 101 110 100 011"),
    TRIDENT("10101 10101 11111 00100 00100", "101 101 111 010 110"),
    ANCHOR("01110 00100 10101 10101 01110", "111 010 010 101 010"),
    SHELL("01110 10001 10101 01010 01110", "111 101 101 010 111"),
    LIGHTNING("00011 00110 01110 01100 11000", "001 011 111 110 100"),
    FLAME("00100 01101 11101 10001 01110", "010 011 111 101 010"),
    MOUNTAIN("00100 01010 11011 10001 11111", "010 101 111 101 111"),
    CROWN("10101 11111 01010 01110 00000", "101 111 101 111 000"),
    TOWER("10101 11111 01110 01010 11011", "101 111 111 101 101"),
    KEY("01110 01010 00100 00110 00111", "111 101 010 011 010"),
    HOURGLASS("11111 01010 00100 01010 11111", "111 101 010 101 111"),
    WINGS("11011 01010 10101 01010 00100", "101 101 010 111 010"),
    ANVIL("11111 01110 00100 01110 11111", "111 110 010 010 111"),
    GEAR("01010 01110 11011 01110 01010", "101 111 101 111 101"),
    ARROW("00100 01110 10101 00100 01110", "010 111 010 010 111"),
    LYRE("10001 10101 10101 01110 01110", "101 101 101 111 111"),
    FANG("11111 11011 10001 10001 00001", "111 101 101 001 001"),
    SWORDS("10001 01010 00100 01010 10001", "101 101 010 101 101"),
    KNOT("01100 10010 01110 01001 00110", "110 101 010 101 011");

    private final int[] wide, slim;

    GearPatterns(String broad, String narrow) {
        wide = rows(broad);
        slim = rows(narrow);
    }

    private static int[] rows(String drawing) {
        return java.util.Arrays.stream(drawing.split(" ")).mapToInt(s -> Integer.parseInt(s, 2)).toArray();
    }

    boolean lit(int x, int y, int radius) {
        return ((radius == 2 ? wide : slim)[y + 2] & (1 << (radius - x))) != 0;
    }

    private static final GearPatterns[] ALL = values();
    private static final GearPatterns[][] THEMES = {
        {OAK, ANTLER, ROSE, THORN, OWL, MOTH, SNAKE},
        {SUN, SPARK, MOON, COMET, EYE, HOURGLASS, WINGS},
        {WAVE, SHELL, TRIDENT, SCALE, ANCHOR, LIGHTNING, SNAKE},
        {ANVIL, GEAR, KEY, TOWER, FLAME, MOUNTAIN, HOURGLASS},
        {FANG, EYE, MOON, SWORDS, CROWN, KNOT, SNAKE},
        {LYRE, WINGS, KNOT, CROWN, ROSE, TOWER, ARROW},
    };

    // Each lineage has a vocabulary. The host decides the subject, the relic its setting and flourishes.
    static GearPatterns crest(String name, int signature, HeirloomStyle style) {
        int theme = vocabulary(name);
        GearPatterns[] choices = theme < 0 ? ALL : THEMES[theme];
        int variant = style.bearing() + 3 * style.cut() + 7 * style.band();
        return choices[Math.floorMod(signature + variant, choices.length)];
    }

    private static int vocabulary(String name) {
        if (name.matches(".*(thorn|bloom|root|oak|moss|witch|briar|weave|leaf|beast|bee|herder).*")) return 0;
        if (name.matches(".*(star|sun|moon|slime|sky|solar|celest|light|prism|glass|chord).*")) return 1;
        if (name.matches(".*(tide|frost|sea|river|beach|wave|shell|conch|fish|turtle|ice|storm|eel).*")) return 2;
        if (name.matches(".*(furnace|forge|plate|brass|iron|steel|clock|gear|fire|cinder|smith|hammer).*")) return 3;
        if (name.matches(".*(bone|soul|dread|death|grave|blood|ghost|scythe|vampir|shadow|ender|night).*")) return 4;
        if (name.matches(".*(crown|lyre|lute|horn|whistle|bell|choir|court|knight|king|queen|song).*")) return 5;
        return -1;
    }

    // Recess, raised edge, sunward face. Gilt, moon silver, coral, jade, enamel,
    // mother of pearl, hot copper, violet, electrum, glacier, rose and spring bronze.
    private static final int[][] METALS = {
        {0x321b0a,0xe2a538,0xfff2b0}, {0x182032,0x96abc3,0xf2f8ff},
        {0x420f22,0xe65752,0xffcc94}, {0x092c30,0x28b691,0xc9ffe1},
        {0x171744,0x557ad6,0xc6eeff}, {0x312445,0xcea5b8,0xfff9e9},
        {0x351715,0xce6236,0xffcd87}, {0x271537,0xa46ada,0xfce0ff},
        {0x4c3012,0xd1b260,0xfff9da}, {0x0c3049,0x46bccc,0xedffff},
        {0x472338,0xe780a3,0xffe4d6}, {0x263317,0x98b94f,0xf4ffae}
    };

    static int metal(HeirloomStyle style, int signature, int tone) {
        int finish = style.metal() + 4 * Math.floorMod((signature >>> 8) + style.band(), 3);
        return 0xff000000 | METALS[finish][tone];
    }

    /** Local engraving around a stone. Sparse where a filled backing would hide the original metal. */
    int pixel(int x, int y, int radius, HeirloomStyle style, int signature) {
        if (lit(x, y, radius)) return metal(style, signature, x + y <= 0 ? 2 : 1);
        if ((y > -2 && lit(x, y - 1, radius)) || (x > -radius && lit(x - 1, y, radius)))
            return metal(style, signature, 0);
        return 0;
    }
}
