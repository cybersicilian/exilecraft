package com.cybersicilian.exile_core.multiblock.upgrade;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import java.util.Collection;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The upgrades on another mod's machine, kept by an adapter (a mixin field) and re-read every few seconds
 * (docs/plans/multiblock-upgrades.md, #2407, #2408): the adapter gives the footprint when asked, and the watch lights
 * the upgrades that count ({@link MachineUpgrades#mark}). One per machine; not thread-safe, used on the server tick.
 */
public final class UpgradeWatch {
    /** Ticks between reads: upgrades are placed by hand, so a few seconds' lag is fine. */
    public static final int PERIOD = 100;

    private final int slots;
    private final int act;
    private UpgradeSearch.Result now = UpgradeSearch.Result.NONE;
    private long next = Long.MIN_VALUE;

    /** A watch for a machine with {@code slots} base slots whose core quality falls back to {@code act}'s grade. */
    public UpgradeWatch(int slots, int act) {
        this.slots = slots;
        this.act = act;
    }

    /** Re-reads the upgrades when due; returns the stats that hold now. */
    public UpgradeStats refresh(ServerLevel level, Supplier<Collection<BlockPos>> footprint) {
        long t = level.getGameTime();
        if (t >= next) {
            next = t + PERIOD;
            UpgradeSearch.Result read = MachineUpgrades.read(level, footprint.get(), slots, act);
            MachineUpgrades.mark(level, now, read);
            now = read;
        }
        return now.stats();
    }

    /** The stats as last read, without reading. */
    public UpgradeStats stats() {
        return now.stats();
    }
}
