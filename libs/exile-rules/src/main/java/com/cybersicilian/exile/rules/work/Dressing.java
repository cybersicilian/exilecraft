package com.cybersicilian.exile.rules.work;

/**
 * The ore ladder's dressing rungs below Create (docs/progression/processing-ladders.md, ore; #2336). Smelting is the
 * materials session's; these only break and wash ore. Each rung's yield is measured against the recipe Create's own
 * machine runs for the same step, its guaranteed result: the crushing wheels' for breaking raw ore, fan washing's for
 * washing crushed ore. Change that recipe and every rung moves with it.
 * <ul>
 *   <li>{@link #SPALLING} (Act 0): one raw ore laid on a stone anvil, struck with a hammer you hold until it breaks
 *       into crushed ore and gangue (gravel); the hammer wears.</li>
 *   <li>{@link #ROCKER_BOX} (Act 0): one crushed ore rocked with water in a cradle at a stream; the light rock washes
 *       out and the heavy fraction (the washing recipe's metal) stays. No tool, but it needs water beside it.</li>
 *   <li>{@link #CRANK_STAMP_MILL} (Act 1): a stack of raw ore under cam-lifted stamps, a few turns of the crank an
 *       ore, gravel besides; no tool wears, and a townsperson or a Create deployer can turn it.</li>
 * </ul>
 * None adds yield over Create's guaranteed result: the hand and crank rungs differ by setup (a tool, water, a batch),
 * and Create's machines keep their chance extras as the rotation rung's gain.
 */
public final class Dressing {
    public static final Rung SPALLING = new Rung("spalling", 4, 1, 1, 1, 1);
    public static final Rung ROCKER_BOX = new Rung("rocker_box", 6, 1, 1, 0, 1);
    /** One lap moves a drag stone through four sides. A banked channel holds the same batch for washing. */
    public static final Rung ARRASTRA = new Rung("arrastra", 4, 1, 1, 1, 4);
    public static final Rung BANKED_ROCKER = new Rung("banked_rocker", ROCKER_BOX.strokes(), 1, 1, 0, 4);
    public static final Rung CRANK_STAMP_MILL = new Rung("crank_stamp_mill", 3, 1, 1, 1, 64);

    private Dressing() {}
}
