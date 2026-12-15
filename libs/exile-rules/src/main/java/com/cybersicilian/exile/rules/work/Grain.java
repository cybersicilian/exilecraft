package com.cybersicilian.exile.rules.work;

/**
 * The grain ladder's crank rung (docs/progression/processing-ladders.md, grain; #2331). The hand rung is the mortar and
 * pestle on the prep table (six strokes a wheat, Exile Core's {@code food/kitchen/Handwork}); the rotation rung is
 * Create's millstone. Between them:
 * <ul>
 *   <li>{@link #QUERN} (Act 1): a stack of grain in the eye of a rotary quern, two turns of the handle a grain, the
 *       meal run out into the tray; no tool, and a townsperson or a Create deployer can turn it.</li>
 * </ul>
 * Its yield is measured against the recipe Create's millstone runs for the same grain, its guaranteed result, and
 * adds nothing to it: the rung differs by setup (a batch, a crank, no pestle in the hand), and the millstone keeps its
 * chance extras as the rotation rung's gain.
 */
public final class Grain {
    public static final Rung QUERN = new Rung("quern", 2, 1, 1, 0, 64);

    private Grain() {}
}
