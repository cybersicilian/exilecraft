package com.cybersicilian.exile.rules.multiblock.upgrade;

/**
 * What one upgrade block adds to the machine it touches (Oritech's addon settings, made pack-wide; docs/plans/
 * multiblock-upgrades.md). Every figure is a fraction added to the machine's own, so effects sum (Oritech's
 * "additive addons"):
 * <ul>
 *   <li>{@code speed}: work rate; +0.5 finishes a job in 1/1.5 of the time.</li>
 *   <li>{@code efficiency}: fuel or energy saved; +0.5 burns 1/1.5 as much. Negative costs more (a speed addon's
 *   price): -0.5 burns 1.5 times as much, -3 (an echo core) four times.</li>
 *   <li>{@code capacity}: storage, charge or batch size; +0.5 holds half again as much.</li>
 *   <li>{@code chambers}: extra jobs at once (Oritech's processing addon).</li>
 *   <li>{@code yield}: chance of one extra output per job, summed and capped at 1.</li>
 *   <li>{@code extender}: opens the blocks around it for more upgrades (Oritech's addon extender), as far as the
 *   machine's core grade lets a chain reach.</li>
 * </ul>
 * The pack's one machine-upgrade effect (#2490 M2): Oritech's addons, a drive shard or echo core in a machine's slot
 * ({@code factory.MachineBoost#effect}), CelesTech's chips and the Overclock perk are all these figures, summed by
 * {@link UpgradeStats}. A consumer reads only the figures that mean something to it: a storehouse reads capacity, a kiln speed, efficiency
 * and capacity.
 */
public record UpgradeEffect(double speed, double efficiency, double capacity, int chambers, double yield, boolean extender) {
    public static final UpgradeEffect NONE = new UpgradeEffect(0, 0, 0, 0, 0, false);

    public UpgradeEffect {
        if (speed < 0) throw new IllegalArgumentException("speed must not be negative");
        if (capacity < 0) throw new IllegalArgumentException("capacity must not be negative");
        if (chambers < 0) throw new IllegalArgumentException("chambers must not be negative");
        if (yield < 0 || yield > 1) throw new IllegalArgumentException("yield must be within 0 and 1");
        if (!Double.isFinite(efficiency)) throw new IllegalArgumentException("efficiency must be finite");
    }

    public UpgradeEffect plus(UpgradeEffect o) {
        return new UpgradeEffect(speed + o.speed, efficiency + o.efficiency, capacity + o.capacity, chambers + o.chambers,
                Math.min(1, yield + o.yield), extender || o.extender);
    }
}
