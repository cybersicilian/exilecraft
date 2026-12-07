package com.cybersicilian.exile_core.multiblock.upgrade;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch.Pos;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch.Result;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Reads the upgrades on any machine, whatever its shape (docs/plans/multiblock-upgrades.md): a pattern's controller,
 * a kiln's chamber, a bloomery's shaft, a workshop's room or another mod's machine through an adapter. The caller
 * gives the blocks the machine occupies; upgrades from {@link UpgradeTable} standing against them count, as far as
 * the machine's core quality reaches ({@link UpgradeSearch}). An upgrade block with Oritech's {@code addon_used} property
 * lights while it counts, as it does on Oritech's own machines.
 */
public final class MachineUpgrades {
    /** Base slots a machine has when its data names none. */
    public static final int DEFAULT_SLOTS = 4;

    private MachineUpgrades() {}

    /**
     * The upgrades on the machine occupying {@code footprint}, with {@code slots} base slots, its quality the average of
     * the core blocks in the footprint (or that of {@code fallbackAct} when it has none).
     */
    public static Result read(ServerLevel level, Collection<BlockPos> footprint, int slots, int fallbackAct) {
        if (footprint.isEmpty()) return Result.NONE;
        Set<Pos> cells = new HashSet<>(footprint.size() * 2);
        List<Integer> cores = new ArrayList<>();
        for (BlockPos p : footprint) {
            cells.add(new Pos(p.getX(), p.getY(), p.getZ()));
            OptionalInt core = UpgradeTable.INSTANCE.coreQuality(level.getBlockState(p));
            if (core.isPresent()) cores.add(core.getAsInt());
        }
        int quality = UpgradeSearch.coreQuality(cores, UpgradeSearch.quality(fallbackAct));
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        return UpgradeSearch.search(cells, slots, quality, pos -> {
            m.set(pos.x(), pos.y(), pos.z());
            if (!level.isLoaded(m)) return null;
            return UpgradeTable.INSTANCE.upgrade(level.getBlockState(m)).orElse(null);
        });
    }

    /**
     * The cells of a box from (x0, y0, z0) to (x1, y1, z1) grown by one on every side: a chamber machine's inside and
     * its walls (a built kiln, a bloomery's shaft), so an upgrade stands against the walls.
     */
    public static List<BlockPos> shell(int x0, int y0, int z0, int x1, int y1, int z1) {
        List<BlockPos> out = new ArrayList<>();
        for (int x = x0 - 1; x <= x1 + 1; x++) for (int y = y0 - 1; y <= y1 + 1; y++) for (int z = z0 - 1; z <= z1 + 1; z++) out.add(new BlockPos(x, y, z));
        return out;
    }

    /** Lights the upgrades that count and dims the ones that stopped counting (Oritech's {@code addon_used}). */
    public static void mark(ServerLevel level, Result before, Result now) {
        Set<Pos> on = new HashSet<>();
        for (UpgradeSearch.Found f : now.found()) on.add(f.pos());
        for (UpgradeSearch.Found f : before.found()) if (!on.contains(f.pos())) setUsed(level, f.pos(), false);
        for (Pos p : on) setUsed(level, p, true);
    }

    private static void setUsed(ServerLevel level, Pos p, boolean used) {
        BlockPos at = new BlockPos(p.x(), p.y(), p.z());
        if (!level.isLoaded(at)) return;
        BlockState s = level.getBlockState(at);
        for (Property<?> prop : s.getProperties()) {
            if (prop instanceof BooleanProperty b && b.getName().equals("addon_used")) {
                if (s.getValue(b) != used) level.setBlock(at, s.setValue(b, used), Block.UPDATE_CLIENTS);
                return;
            }
        }
    }
}
