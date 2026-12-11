package com.cybersicilian.exile_commons.town;

import java.util.List;

/** The trades townsfolk talk is keyed by (dialogue tags' {@code who}, tools/skills/check_traits.py). No Minecraft types. */
public final class TopicLines {
    public static final List<String> TRADES = List.of("farmer", "shepherd", "fisher", "butcher", "mason", "toolsmith",
            "armorer", "weaponsmith", "tailor", "fletcher", "scribe", "cartographer", "cleric", "miner", "smith", "cook",
            "mechanic", "builder", "guard", "woodcutter", "gardener", "hunter", "salter", "dyer", "glassblower", "brewer",
            "peddler", "realtor", "gunsmith", "angler", "sapper", "arcanist", "zoologist", "herbalist", "mender", "hexer",
            "wayfinder", "archivist", "mechanist", "preserver", "collier", "bookbinder");

    private TopicLines() {}
}
