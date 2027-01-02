package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** The rod above a formed cell belongs to that bank. A strike has one budget, including any spill. */
final class StormBank {
    static final int MAX_BANKS = 4;
    static final int CAPACITY = 10_000_000;
    static final int OUTPUT = 20_000;
    static final int PERIOD = 120;

    private StormBank() {}

    static int collect(ServerLevel level, BlockPos rod, int budget) {
        if (Reach.of(level).orElse(null) != Reach.STRIKEFIELDS || !LoadedBlockGrid.ready(level, rod)
                || !level.getBlockState(rod).is(Blocks.LIGHTNING_ROD) || !level.canSeeSky(rod.above())
                || !LoadedBlockGrid.ready(level, rod.below())) return 0;
        var master = FormedParts.loadedMaster(level, rod.below()).orElse(null);
        if (master == null || !ReachWorks.GROUND.matches(master) || !MachineSettings.running(master)) return 0;
        var data = ReachWorks.state(master);
        int taken = capture(data, level.getGameTime(), rod.asLong(), budget);
        if (taken > 0) master.setChanged();
        return taken;
    }

    static int capture(CompoundTag data, long now, long rod, int budget) {
        int banks = Math.clamp(data.getInt("tier"), 0, MAX_BANKS);
        if (banks == 0 || budget <= 0) return 0;
        long interval = Math.floorDiv(now, PERIOD);
        long[] used = data.getLong("interval") == interval ? data.getLongArray("rods") : new long[0];
        if (used.length >= banks) return 0;
        for (long previous : used) if (previous == rod) return 0;
        int taken = Math.min(budget, banks * CAPACITY - data.getInt("fe"));
        if (taken <= 0) return 0;
        long[] next = java.util.Arrays.copyOf(used, used.length + 1);
        next[used.length] = rod;
        data.putLong("interval", interval);
        data.putLongArray("rods", next);
        data.putInt("fe", data.getInt("fe") + taken);
        return taken;
    }

    /** Each tier protects one line. Ordinary lines can draw only above the emergency floor. */
    static int allowance(int stored, int tier, boolean critical) {
        int floor = critical ? 0 : tier * CAPACITY / 5;
        return Math.min(tier * OUTPUT, Math.max(0, stored - floor));
    }
}
