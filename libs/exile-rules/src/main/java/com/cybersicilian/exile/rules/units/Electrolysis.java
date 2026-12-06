package com.cybersicilian.exile.rules.units;

/**
 * The electrolysis cell (#2294, docs/progression/ages.md, Act 3): the Electric Age's new process, current splitting
 * a compound into its elements at the Chemist's lab. The cell draws {@link #FE_PER_TICK} from the first FE wire only
 * while a batch runs, and a batch stops, not fails, while the wire can't cover a tick. A lab counts it as powered
 * when its buffer covers a tick, so a plan is refused, not left stalled, when no wire reaches it. Beside
 * {@link ElectricHeat}, the wire's other appliance. Balance numbers to tune in play.
 */
public final class Electrolysis {
    private Electrolysis() {}

    /** Watts the cell draws while it works: a fifth of a burner, a small bench cell, not a plant. */
    public static final long WATTS = EnergyUnits.BURNER_WATTS / 5;
    /** FE a tick it draws while a batch runs. */
    public static final int FE_PER_TICK = (int) Math.max(1, WATTS / EnergyUnits.WATTS_PER_FE_PER_TICK);
    /** Ticks of draw its buffer holds, so a wire that shares its turns among machines doesn't stall it. */
    public static final int BUFFER_TICKS = 20;
    /** FE the cell's buffer holds. */
    public static final int BUFFER_FE = FE_PER_TICK * BUFFER_TICKS;

    /** FE the buffer takes of {@code offered}, given what it holds. */
    public static int accept(int stored, int offered) {
        return Math.max(0, Math.min(offered, BUFFER_FE - Math.max(0, stored)));
    }

    /** Whether the buffer covers a tick of work. */
    public static boolean powered(int stored) {
        return stored >= FE_PER_TICK;
    }
}
