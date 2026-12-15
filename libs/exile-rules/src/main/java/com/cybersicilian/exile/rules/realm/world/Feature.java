package com.cybersicilian.exile.rules.realm.world;

/**
 * Something on a land that the history reads (docs/lore-generation.md, rule 1): what it is, the name the world gave
 * it (a river's, a peak's; blank when it has none), a tag for what it holds (an ore's material, a structure's id;
 * blank otherwise) and where it lies, in block x and z on the map. Wilderness reads them from the world plan at seed
 * time, before any chunk generates.
 */
public record Feature(Kind kind, String name, String tag, int x, int z) {
    public enum Kind {
        /** A named river through the land. */
        RIVER,
        /** A shallow crossing of a river: where towns are founded and wars are fought. {@code tag} is the river's name. */
        FORD,
        /** Where two rivers meet; {@code tag} is the name of the river the other joins. */
        CONFLUENCE,
        /** The low way through a range between two lands. */
        PASS,
        /** The land's named high point. */
        PEAK,
        /** Open shore. */
        COAST,
        /** A sheltered landing on the shore. */
        HARBOUR,
        /** An ore body; {@code tag} is its material. */
        ORE,
        /** A cave mouth or hollow: dens, warrens, vaults. {@code tag} is the landform, when one makes it. */
        CAVE,
        /** Standing wet ground, where fevers start. */
        MARSH,
        /** Low ground a river floods. */
        FLOODPLAIN,
        /** A Starfall crater. */
        CRATER,
        /** Volcanic ground; {@code tag} is the landform or {@code vent}. */
        VOLCANIC,
        /** A structure start, another mod's or the pack's own; {@code tag} is its structure id. The history adopts it. */
        STRUCTURE,
        /** Where a river too wide to ford is crossed into a neighbouring land; {@code tag} is the river's name. */
        BRIDGE,
        /** A named lake. */
        LAKE
    }

    public Feature {
        name = name == null ? "" : name;
        tag = tag == null ? "" : tag;
    }

    public boolean is(Kind k) {
        return kind == k;
    }
}
