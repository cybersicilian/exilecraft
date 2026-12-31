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

    /** What the Overclock perk does to a block (#1274): twice the draw for the same work, on top of any upgrades. */
    public static final double OVERCLOCK = 2;

    private MachineUpgrades() {}

    /**
     * The one upgrade reading for a single machine block (#2490 M2): what sits in its slot (a drive shard or echo core,
     * {@code boost/MachineBoosts}) and the Overclock perk's mark, summed as upgrade effects by the same rule Oritech's
     * addons and a multiblock's footprint use. Every consumer (Create's stress, Oritech's rate and output, pollution)
     * reads this, never the slot or the perk on its own.
     */
    public static com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats stats(net.minecraft.world.level.block.entity.BlockEntity be) {
        com.cybersicilian.exile.rules.factory.MachineBoost boost = com.cybersicilian.exile_core.boost.MachineBoosts.get(be);
        var stats = com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats.of(
                boost.empty() ? List.of() : List.of(boost.effect()));
        if (be.getLevel() == null || !com.cybersicilian.exile_core.compat.CreateBreaks.overclocked(be.getLevel(), be.getBlockPos())) {
            return stats;
        }
        return new com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats(stats.workTime(), stats.fuel() * OVERCLOCK,
                stats.capacity(), stats.jobs(), stats.yield(), stats.count() + 1);
    }

    /**
     * The upgrades on the machine occupying {@code footprint}, with {@code slots} base slots, its quality the average of
     * the core blocks in the footprint (or that of {@code fallbackAct} when it has none). Its grade is
     * {@code fallbackAct} lifted by its cores' acts ({@link UpgradeSearch#grade}, #2404): an upgrade of a later act
     * stands unlit and counts for nothing.
     */
    public static Result read(ServerLevel level, Collection<BlockPos> footprint, int slots, int fallbackAct) {
        return read(level, footprint, slots, fallbackAct, kind -> true);
    }

    public static Result read(ServerLevel level, Collection<BlockPos> footprint, int slots, int fallbackAct,
                              java.util.function.Predicate<String> accepts) {
        return read(level, footprint, slots, fallbackAct, accepts, accepts);
    }

    /** Determine attachment eligibility before spending slots, with the same grade and reach for both sources. */
    public static Result read(ServerLevel level, Collection<BlockPos> footprint, int slots, int fallbackAct,
                              java.util.function.Predicate<String> accepts,
                              java.util.function.Predicate<String> acceptsLoose) {
        if (footprint.isEmpty()) return Result.NONE;
        Set<Pos> cells = new HashSet<>(footprint.size() * 2);
        List<Integer> cores = new ArrayList<>();
        List<Integer> coreActs = new ArrayList<>();
        for (BlockPos p : footprint) {
            cells.add(new Pos(p.getX(), p.getY(), p.getZ()));
            if (!level.isLoaded(p)) continue;
            BlockState state = level.getBlockState(p);
            OptionalInt core = UpgradeTable.INSTANCE.coreQuality(state);
            if (core.isPresent()) cores.add(core.getAsInt());
            OptionalInt act = UpgradeTable.INSTANCE.coreAct(state);
            if (act.isPresent()) coreActs.add(act.getAsInt());
        }
        int quality = UpgradeSearch.coreQuality(cores, UpgradeSearch.quality(fallbackAct));
        int grade = UpgradeSearch.grade(fallbackAct, coreActs);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        return UpgradeSearch.search(cells, slots, quality, grade, pos -> {
            m.set(pos.x(), pos.y(), pos.z());
            if (!level.isLoaded(m)) return null;
            return candidate(level, m, cells, accepts, acceptsLoose).orElse(null);
        });
    }

    private static java.util.Optional<com.cybersicilian.exile.rules.multiblock.upgrade.Upgrade> candidate(
            ServerLevel level, BlockPos pos, Set<Pos> cells,
            java.util.function.Predicate<String> accepts, java.util.function.Predicate<String> acceptsLoose) {
        BlockState state = level.getBlockState(pos);
        if (com.cybersicilian.exile_core.multiblock.service.ServiceEye.isEye(state)) {
            var service = com.cybersicilian.exile_core.multiblock.service.ServiceLink.attachment(level, pos, state, cells);
            if (service != null) return java.util.Optional.of(service).filter(u -> accepts.test(u.kind()));
        }
        return UpgradeTable.INSTANCE.upgrade(state).filter(u -> acceptsLoose.test(u.kind()));
    }

    /**
     * The grade of the machine occupying {@code footprint}: {@code fallbackAct} lifted by its cores' acts, exactly as
     * {@link #read} searches with ({@link UpgradeSearch#grade}), so the panel and the search agree (#2602).
     */
    public static int grade(ServerLevel level, Collection<BlockPos> footprint, int fallbackAct) {
        List<Integer> coreActs = new ArrayList<>();
        for (BlockPos p : footprint) {
            if (!level.isLoaded(p)) continue;
            OptionalInt act = UpgradeTable.INSTANCE.coreAct(level.getBlockState(p));
            if (act.isPresent()) coreActs.add(act.getAsInt());
        }
        return UpgradeSearch.grade(fallbackAct, coreActs);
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

    /**
     * Lights the upgrades that count and dims the ones that stopped counting (Oritech's {@code addon_used}); the ones over
     * the machine's grade are kept for their why-mark ({@link UpgradeGrades}, #2602).
     */
    public static void mark(ServerLevel level, Result before, Result now) {
        UpgradeGrades.mark(level, before, now);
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
