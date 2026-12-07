package com.cybersicilian.exile_core.multiblock.upgrade;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.api.MachineUpgradeHost;
import java.util.Collection;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The upgrades on another mod's machine, kept by an adapter (a mixin field) and re-read every few seconds
 * (docs/plans/multiblock-upgrades.md, #2407, #2408): the adapter gives the footprint when asked, and the watch lights
 * the upgrades that count ({@link MachineUpgrades#mark}). One per machine; not thread-safe, used on the server tick.
 * A Core machine that is its own {@link MachineUpgradeHost} keeps one too and reads it when it scans ({@link #read}).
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

    /** A watch for a {@link MachineUpgradeHost}, which names its own slots and act ({@link #read}). */
    public UpgradeWatch() { this(MachineUpgrades.DEFAULT_SLOTS, 1); }

    /** Reads {@code host}'s upgrades now (it scanned or starts a job), lights the ones that count; returns them. */
    public UpgradeStats read(ServerLevel level, MachineUpgradeHost host) {
        UpgradeSearch.Result read = host.readUpgrades(level);
        MachineUpgrades.mark(level, now, read);
        now = read;
        next = level.getGameTime() + PERIOD;
        return now.stats();
    }

    /** Re-reads {@code host}'s upgrades when due; returns the stats that hold now. */
    public UpgradeStats refresh(ServerLevel level, MachineUpgradeHost host) {
        return level.getGameTime() >= next ? read(level, host) : now.stats();
    }

    /** Re-reads the upgrades on {@code footprint} when due, at this watch's slots and act; returns the stats that hold now. */
    public UpgradeStats refresh(ServerLevel level, Supplier<Collection<BlockPos>> footprint) {
        return refresh(level, MachineUpgradeHost.of(footprint, act, slots));
    }

    /** The stats as last read, without reading. */
    public UpgradeStats stats() {
        return now.stats();
    }
}
