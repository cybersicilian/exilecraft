package com.cybersicilian.exile.rules.crime;

/**
 * What a fence pays for marked (stolen) goods, what it asks to wash a mark off, and when one moves into a town
 * (docs/crime/stores.md, docs/realms.md § R10). A fence prices from what an honest shop would pay for the same goods
 * where the seller stands, less its cut; Fencing (#1501) shrinks the cut and Pickpocketing's lifted-goods bonus (#1447)
 * raises the price, and the fence never pays more than an honest shop. Pure.
 */
public final class FenceRules {
    /** The fence's cut of the honest price before skill: half. */
    public static final double CUT = 0.5;
    /** Fencing level of Regular: the cut drops by half. */
    public static final int REGULAR = 20;
    /** Fencing level of Wash: a fence scrubs an owner's mark off for a fee. */
    public static final int WASH = 45;
    /** A wash's fee as a share of the goods' honest price. */
    public static final double WASH_SHARE = 0.25;
    /** The least a wash costs, in copper. */
    public static final long WASH_LEAST = 10;
    /** Crimes carried to a town's law before a fence moves in. */
    public static final int CRIMES_TO_ARRIVE = 3;
    /** What a fence reckons one good with no market is worth, by rarity (common, uncommon, rare, epic), in copper. */
    static final long[] UNLISTED = {2, 10, 40, 150};
    /** Copper a sale's XP level counts (a topaz), and the highest level a sale reaches. */
    static final long SALE_STEP = 100;
    static final int SALE_LEVELS = 8;

    private FenceRules() {}

    /**
     * The share of the honest price the fence keeps.
     *
     * @param fencingLevel the seller's Fencing level, 0 to 99 (Regular halves the cut)
     * @param cutBonus     {@code fencing.fence_s_cut}: the share of the cut it takes off, 0 to 1
     */
    public static double cut(int fencingLevel, double cutBonus) {
        double cut = fencingLevel >= REGULAR ? CUT / 2 : CUT;
        return cut * (1 - clamp01(cutBonus));
    }

    /**
     * What a fence pays for goods an honest shop would pay {@code honestCopper} for: that less the cut, raised by the
     * seller's bonuses, at least 1 copper and never more than the honest price. 0 when an honest shop would pay nothing.
     *
     * @param markedBonus {@code fencing.price_marked_goods}, 0 to 1
     * @param liftedBonus {@code pickpocketing.lifted_items_sell}, 0 to 1: the mark shows the goods were lifted (#1447)
     */
    public static long pays(long honestCopper, int fencingLevel, double cutBonus, double markedBonus, double liftedBonus) {
        if (honestCopper <= 0) return 0;
        double p = honestCopper * (1 - cut(fencingLevel, cutBonus)) * (1 + clamp01(markedBonus)) * (1 + clamp01(liftedBonus));
        return Math.max(1, Math.min(honestCopper, Math.round(p)));
    }

    /** Whether a fence will wash a mark off for this seller (Wash). */
    public static boolean washes(int fencingLevel) {
        return fencingLevel >= WASH;
    }

    /** The wash fee for goods an honest shop would pay {@code honestCopper} for, before the fence's mood. */
    public static long washFee(long honestCopper) {
        return Math.max(WASH_LEAST, Math.round(Math.max(0, honestCopper) * WASH_SHARE));
    }

    /**
     * The honest price a fence works from for one good no market buys: by its rarity, 0 (common) to 3 (epic). Only a
     * fence buys these when marked; honest shops price them by their own offers.
     */
    public static long unlisted(int rarity) {
        return UNLISTED[Math.max(0, Math.min(UNLISTED.length - 1, rarity))];
    }

    /** A sale's level for Fencing XP: the copper paid by hundreds, at most 8. */
    public static int saleLevel(long copper) {
        return (int) Math.min(SALE_LEVELS, Math.max(0, copper) / SALE_STEP);
    }

    /** Whether a fence moves into a settlement: it is a town or larger, and enough crimes were reported there. */
    public static boolean arrives(boolean townOrLarger, int crimesReported) {
        return townOrLarger && crimesReported >= CRIMES_TO_ARRIVE;
    }

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
