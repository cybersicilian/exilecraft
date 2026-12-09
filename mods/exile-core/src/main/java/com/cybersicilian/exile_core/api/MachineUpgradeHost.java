package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile.rules.pottery.Chamber;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeWatch;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * A machine that reads the upgrades standing against it, whatever its shape (docs/plans/multiblock-upgrades.md, #2406):
 * the adapter names the blocks it occupies and the act its build stands at, and {@link MachineUpgrades} does the rest.
 * The adapters: a chamber machine over its box's {@link #shell} (the built kiln, the bloomery, #2405), a station or a
 * workshop table over its own block alone (#2406: a room is a flood fill that grows, so it is never the footprint; see
 * {@link #block}), and another mod's machine through a mixin or {@link #of} (#2408: TFMG, Tinkers' heaters, Manifold
 * and Satiscraftory, Create's boiler). Keep the reading in an {@link UpgradeWatch}: {@link UpgradeWatch#read} reads now,
 * {@link UpgradeWatch#refresh(ServerLevel, MachineUpgradeHost)} every few seconds, and both light the upgrades that
 * count. A formed pattern machine reads through {@link FormedMultiblock#upgrades()} instead.
 */
public interface MachineUpgradeHost {
    /** The blocks the machine occupies: upgrades touching them count. Empty while it isn't formed (none count). */
    Collection<BlockPos> upgradeFootprint();

    /** The act its build stands at: its core quality and grade when no core block stands in the footprint. */
    int upgradeAct();

    /** Its base upgrade slots. */
    default int upgradeSlots() { return MachineUpgrades.DEFAULT_SLOTS; }

    /** The upgrades standing against it now; {@link UpgradeSearch.Result#NONE} while it isn't formed. */
    default UpgradeSearch.Result readUpgrades(ServerLevel level) {
        Collection<BlockPos> footprint = upgradeFootprint();
        return footprint.isEmpty() ? UpgradeSearch.Result.NONE : MachineUpgrades.read(level, footprint, upgradeSlots(), upgradeAct());
    }

    /** A box from {@code min} to {@code max} grown by one on every side: a chamber's inside and its walls. */
    static List<BlockPos> shell(BlockPos min, BlockPos max) {
        return MachineUpgrades.shell(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
    }

    /** A chamber's shell (a kiln's, a bloomery shaft's). */
    static List<BlockPos> shell(Chamber.Box box) {
        return MachineUpgrades.shell(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    /** A machine on one block alone at {@code act} (a station whose tier is read without a block entity of its own). */
    static MachineUpgradeHost block(BlockPos pos, int act) { return new Single(pos.immutable(), act); }

    /** A machine whose footprint is asked for when read (another mod's, whose shape can change) at {@code act}. */
    static MachineUpgradeHost of(Supplier<? extends Collection<BlockPos>> footprint, int act) {
        return new Supplied(footprint, act, MachineUpgrades.DEFAULT_SLOTS);
    }

    /** {@link #of} with its own base slots. */
    static MachineUpgradeHost of(Supplier<? extends Collection<BlockPos>> footprint, int act, int slots) {
        return new Supplied(footprint, act, slots);
    }

    /** {@link #of}'s host. */
    record Supplied(Supplier<? extends Collection<BlockPos>> footprint, int act, int slots) implements MachineUpgradeHost {
        @Override
        public Collection<BlockPos> upgradeFootprint() { return footprint.get(); }

        @Override
        public int upgradeAct() { return act; }

        @Override
        public int upgradeSlots() { return slots; }
    }

    /** {@link #block}'s host. */
    record Single(BlockPos pos, int act) implements MachineUpgradeHost {
        @Override
        public Collection<BlockPos> upgradeFootprint() { return List.of(pos); }

        @Override
        public int upgradeAct() { return act; }
    }
}
