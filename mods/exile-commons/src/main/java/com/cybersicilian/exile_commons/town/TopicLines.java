package com.cybersicilian.exile_commons.town;

import java.util.List;

/** How many lines each topic of a townsperson's talk has, and the trades with lines of their own. No Minecraft types. */
public final class TopicLines {
    /** Lines for each thing said; a unit test finds every one in the lang file. */
    public static final int WORK_LINES = 4, ADVICE_LINES = 16, WEATHER_LINES = 4;
    public static final List<String> TRADES = List.of("farmer", "shepherd", "fisher", "butcher", "mason", "toolsmith",
            "armorer", "weaponsmith", "tailor", "fletcher", "scribe", "cartographer", "cleric", "miner", "smith", "cook",
            "mechanic", "builder", "guard", "woodcutter", "gardener", "hunter", "salter", "dyer", "glassblower", "brewer",
            "peddler", "realtor", "gunsmith", "angler", "sapper", "arcanist", "zoologist", "herbalist", "mender", "hexer",
            "wayfinder", "archivist", "mechanist", "preserver", "collier", "bookbinder");

    private TopicLines() {}
}
