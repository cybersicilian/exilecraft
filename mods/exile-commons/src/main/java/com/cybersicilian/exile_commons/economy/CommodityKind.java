package com.cybersicilian.exile_commons.economy;

/**
 * The four kinds of trade good (docs/realms.md R3, #1422). The kind says where a good comes from, which decides
 * whether a town can make it at all: staples anywhere, regional goods only where the land gives them, crafted wares
 * where the trades are, and peoples' goods only by trade with the people who make them.
 */
public enum CommodityKind {
    /** Bulk goods every town eats or uses: grain, timber, salt, cloth, fuel. Made everywhere, at different costs. */
    STAPLE,
    /** What a region's land makes best: a coast's fish, a mountain's ore and gems, a steppe's wool. */
    REGIONAL,
    /** Goods a town's trades and skill make: ingots, glass, tools, books, Create parts. */
    CRAFTED,
    /** What only another people trades: the Deep Ones' abyssal goods, the Umvuthana's grove goods. */
    PEOPLES;

    /** Can any town make this kind without trade? Regional goods depend on the land, peoples' goods on a people. */
    public boolean madeByAnyTown() {
        return this == STAPLE || this == CRAFTED;
    }
}
