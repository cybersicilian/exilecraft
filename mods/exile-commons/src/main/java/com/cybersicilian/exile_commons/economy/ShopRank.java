package com.cybersicilian.exile_commons.economy;

/**
 * How grand a trader's shop is (Ian, 2026-12-17: "anyone who is selling things should have a shop block ... from trading
 * in the basement of their house to having a dedicated market building"). Pure rules: a shop's rank follows its
 * trader's {@code turnover}, what their trade has brought in of late, so it grows as they prosper and shrinks, slowly,
 * as they don't. A bigger shop has more blocks, more trays, and more kinds of goods on them.
 */
public enum ShopRank {
    /** Boards over two barrels, in the lowest room of the trader's own house. */
    CELLAR(1, 3, 0, 0),
    /** A stall with an awning, out in the open. */
    STALL(1, 6, 1, 50),
    /** A panelled counter under a tiled roof, two blocks wide. */
    SHOP(2, 6, 4, 300),
    /** A stone and brass counter three blocks wide, in the town's market building. */
    EMPORIUM(3, 6, 8, 1000);

    /** The share of a trader's turnover that still counts a day later: about the last ten days' trade. */
    public static final double KEEP = 0.9;
    /** What keeping one of the town's named shops, or a calling of one's own, is worth a day, at a price level of 1. */
    public static final double CALLING = 20;
    /** A shop steps down only once its turnover falls under this share of what it took to open it. */
    public static final double SLACK = 0.6;

    /** Blocks wide, and the trays on each block. */
    public final int width, trays;
    /** Kinds of goods it carries beyond its trader's own line, out of what the town has to spare. */
    public final int extras;
    /** The turnover that opens it, in copper at a price level of 1. */
    public final double opens;

    ShopRank(int width, int trays, int extras, double opens) {
        this.width = width;
        this.trays = trays;
        this.extras = extras;
        this.opens = opens;
    }

    /** Every tray of the shop. */
    public int goods() { return width * trays; }

    /**
     * The rank a trader of this turnover keeps, who keeps {@code now} (null for none yet). An emporium needs a market
     * building to stand in ({@code market}); without one its trader keeps the next size down.
     */
    public static ShopRank of(double turnover, ShopRank now, boolean market) {
        ShopRank out = CELLAR;
        for (ShopRank r : values()) {
            double needs = now != null && r.ordinal() <= now.ordinal() ? r.opens * SLACK : r.opens;
            if (turnover >= needs) out = r;
        }
        return out == EMPORIUM && !market ? SHOP : out;
    }

    /** A day on: what is left of the old turnover, and what the day brought in. */
    public static double day(double turnover, double earned) {
        return Math.max(0, turnover * KEEP + Math.max(0, earned));
    }
}
