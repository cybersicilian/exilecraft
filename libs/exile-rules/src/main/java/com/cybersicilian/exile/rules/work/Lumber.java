package com.cybersicilian.exile.rules.work;

/**
 * The wood ladder's rungs (docs/progression/processing-ladders.md, wood). The grid splits a log into what its planks
 * recipe says (four in vanilla); each rung after it changes the setup, and the yield follows:
 * <ul>
 *   <li>{@link #SAWHORSE} (Act 0): one log laid on the horse, five strokes of a saw you hold, the saw wears.</li>
 *   <li>{@link #CRANK_SAWMILL} (Act 0): a stack loaded on the carriage, four turns of the crank a log, no tool,
 *       sawdust besides; a townsperson or a Create deployer can turn it.</li>
 * </ul>
 * After them, Create's mechanical saw on a belt (Act 1) runs Create's own cutting recipes, unattended. Then
 * {@link #LUMBER_MILL} (Act 4, #2332): a formed factory on electricity that saws a deck of logs to a {@link CutPlan}
 * (planks, slabs and sticks in one pass), sorted onto its table by species, sawdust besides. No strokes; it runs.
 */
public final class Lumber {
    public static final Rung SAWHORSE = new Rung("sawhorse", 5, 3, 2, 0, 1);
    public static final Rung CRANK_SAWMILL = new Rung("crank_sawmill", 4, 3, 2, 1, 64);
    public static final Rung LUMBER_MILL = new Rung("lumber_mill", 0, 3, 2, 1, 256);

    private Lumber() {}
}
