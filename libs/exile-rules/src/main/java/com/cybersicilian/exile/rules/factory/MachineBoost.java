package com.cybersicilian.exile.rules.factory;

/**
 * A machine's one upgrade slot (#1116, after Satisfactory's power shards and somersloops;
 * docs/progression/design-calls-factory-games.md rows 6-7). The slot holds one kind at a time: up to
 * {@value #MAX_SHARDS} drive shards, or one echo core.
 * <ul>
 *   <li><b>Drive shard</b> (rush): each one adds half the machine's speed, so three run it at 2.5x. Its draw rises
 *       faster than its speed, as Satisfactory's clock does: power = speed^{@value #POWER_EXPONENT}, so a rushed machine
 *       spends more energy on each thing it makes.</li>
 *   <li><b>Echo core</b> (amplify): twice the output from the same inputs, at {@value #ECHO_POWER}x the draw.</li>
 * </ul>
 * Pollution follows power: a machine that draws more smokes more. Pure; the mods' machines read it through Exile Core.
 */
public record MachineBoost(int shards, boolean echo) {
    public static final int MAX_SHARDS = 3;
    public static final double SPEED_PER_SHARD = 0.5;
    /** Satisfactory's overclock exponent, log2(2.5): 2.5x the clock draws 2.5^1.32 = 3.36x the power. */
    public static final double POWER_EXPONENT = 1.321928;
    public static final double ECHO_OUTPUT = 2;
    public static final double ECHO_POWER = 4;
    public static final MachineBoost NONE = new MachineBoost(0, false);

    public MachineBoost {
        if (shards < 0 || shards > MAX_SHARDS) throw new IllegalArgumentException("shards must be 0 to " + MAX_SHARDS);
        if (echo && shards > 0) throw new IllegalArgumentException("one slot: shards or an echo core, not both");
    }

    public boolean empty() { return shards == 0 && !echo; }

    /** Work done per tick, against the machine's own (1 = unchanged). */
    public double speed() { return 1 + SPEED_PER_SHARD * shards; }

    /** Draw (stress, FE per tick) against the machine's own. */
    public double power() { return Math.pow(speed(), POWER_EXPONENT) * (echo ? ECHO_POWER : 1); }

    /** Output per craft against the recipe's. */
    public double output() { return echo ? ECHO_OUTPUT : 1; }

    /** Pollution against the machine's own; follows power. */
    public double pollution() { return power(); }

    /**
     * This slot as the pack's one upgrade effect (#2490 M2): shards add speed, an echo core a sure extra output, and
     * either costs energy per job of {@code power / speed}, so {@code UpgradeStats.of(List.of(effect())).draw()} is
     * {@link #power()}.
     */
    public com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect effect() {
        if (empty()) return com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect.NONE;
        return new com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect(SPEED_PER_SHARD * shards,
                1 - power() / speed(), 0, 0, echo ? ECHO_OUTPUT - 1 : 0, false);
    }

    /** The slot with one more shard, or null when it is full or holds an echo core. */
    public MachineBoost withShard() { return echo || shards >= MAX_SHARDS ? null : new MachineBoost(shards + 1, false); }

    /** The slot with an echo core, or null unless it is empty. */
    public MachineBoost withEcho() { return empty() ? new MachineBoost(0, true) : null; }
}
