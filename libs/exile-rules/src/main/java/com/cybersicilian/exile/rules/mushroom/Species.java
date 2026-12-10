package com.cybersicilian.exile.rules.mushroom;

import com.cybersicilian.exile.rules.calendar.Season;
import java.util.Set;

/**
 * The woodland mushrooms (#1776): when each fruits and the colour its spores leave on paper. The death cap and the young
 * puffball are both white buttons in the grass: the print is what tells them apart.
 */
public enum Species {
    CHANTERELLE(0xE3C37A, "pale yellow", false, Season.SPRING, Season.AUTUMN),
    OYSTER(0xC9BBD0, "lilac white", false, Season.SPRING, Season.AUTUMN),
    PUFFBALL(0x6E6A34, "olive brown", false, Season.SPRING, Season.AUTUMN),
    INK_CAP(0x1E1A1C, "black", false, Season.SPRING, Season.AUTUMN),
    DEATH_CAP(0xF2F0E6, "white", true, Season.AUTUMN),
    TRUFFLE(0, null, false, Season.SPRING, Season.AUTUMN);

    private final int printColour;
    private final String print;
    private final boolean deadly;
    private final Set<Season> seasons;

    Species(int printColour, String print, boolean deadly, Season... seasons) {
        this.printColour = printColour;
        this.print = print;
        this.deadly = deadly;
        this.seasons = Set.of(seasons);
    }

    public boolean fruitsIn(Season s) { return seasons.contains(s); }

    public boolean deadly() { return deadly; }

    /** The spore print's colour, or 0: a truffle keeps its spores inside and leaves none. */
    public int printColour() { return printColour; }

    /** The colour in words, or null for none. */
    public String print() { return print; }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
}
