package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.compat.CoreWork;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The containers standing on a district's ground (docs/plans/districts.md § 5): where its tools and seed are kept, and
 * its out crate, a Work Crate chalked "out", where what is worked goes before haulers carry it on.
 */
final class DistrictStock {
    private DistrictStock() {}

    /** A container on the district's ground (not its out crate) holding something {@code wanted}. */
    static Optional<BlockPos> find(ServerLevel level, Districts.District d, Predicate<ItemStack> wanted) {
        return find(level, d, wanted, false);
    }

    static Optional<BlockPos> find(ServerLevel level, Districts.District d, Predicate<ItemStack> wanted, boolean civic) {
        return first(level, d, (p, h) -> !CoreWork.isOutCrate(level, p)
                && (!civic || CoreStores.publicHost(level, p)) && holds(h, wanted));
    }

    static boolean communal(ServerLevel level, BlockPos hall) {
        return net.neoforged.fml.ModList.get().isLoaded("exile_commons") && CommonsBuilding.crewing(level, hall);
    }

    /** Optional supplies for a public cut obey the same boundaries as its tools. */
    static ItemStack supplies(ServerLevel level, BlockPos at, int range, Predicate<ItemStack> wanted, int count, boolean civic) {
        return civic ? CoreStores.takePublic(level, at, range, wanted, count, false)
                : CoreStores.take(level, at, range, wanted, count);
    }

    static boolean stairs(ServerLevel level, BlockPos hall) {
        Predicate<ItemStack> stair = s -> s.is(net.minecraft.tags.ItemTags.STAIRS);
        return (communal(level, hall) ? CoreStores.source(level, hall, Hauler.STORES, stair)
                : CoreStores.locate(level, hall, Hauler.STORES, stair)).isPresent();
    }

    /** The district's out crate, if one stands on its ground. */
    static Optional<BlockPos> outCrate(ServerLevel level, Districts.District d) {
        return first(level, d, (p, h) -> CoreWork.isOutCrate(level, p));
    }

    /** Takes one {@code wanted} item out of the container at {@code at}; empty if it has none now. */
    static ItemStack take(ServerLevel level, BlockPos at, Predicate<ItemStack> wanted) {
        return take(level, at, wanted, (a, b) -> 0);
    }

    /**
     * Takes the best {@code wanted} item by {@code order} (worst to best; the first of equals) out of the container at
     * {@code at}, as a worker picks the best tool in the toolbox (#2517); empty if it has none now.
     */
    static ItemStack take(ServerLevel level, BlockPos at, Predicate<ItemStack> wanted, Comparator<ItemStack> order) {
        if (!level.hasChunkAt(at)) return ItemStack.EMPTY;
        IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
        if (h == null) return ItemStack.EMPTY;
        int best = -1;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (wanted.test(s) && (best < 0 || order.compare(s, h.getStackInSlot(best)) > 0)) best = i;
        }
        return best < 0 ? ItemStack.EMPTY : h.extractItem(best, 1, false);
    }

    /**
     * Puts what was worked into the out crate, else leaves it lying at {@code spot} for the haulers. A Work Crate takes
     * it as a station's worker fills one ({@code CoreWork.fill}): through its block capability a crate refuses
     * everything unless it stands against a station and is chalked "in", so a field's or a pit's out crate, which
     * stands by no station, took nothing and the whole harvest lay loose.
     */
    static void output(ServerLevel level, Optional<BlockPos> out, BlockPos spot, ItemStack stack) {
        ItemStack rest = stack;
        if (out.isPresent() && !level.hasChunkAt(out.get())) out = Optional.empty();
        if (out.isPresent() && CoreWork.isOutCrate(level, out.get())) {
            rest = CoreWork.fill(level, out.get(), stack);
        } else if (out.isPresent()) {
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, out.get(), null);
            if (h != null) rest = ItemHandlerHelper.insertItemStacked(h, stack, false);
        }
        if (!rest.isEmpty()) level.addFreshEntity(new ItemEntity(level, spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5, rest));
    }

    private interface Test {
        boolean ok(BlockPos p, IItemHandler h);
    }

    private static Optional<BlockPos> first(ServerLevel level, Districts.District d, Test test) {
        BlockPos[] found = {null};
        d.cells.forEach((x, z) -> {
            if (found[0] != null || !level.hasChunk(x >> 4, z >> 4)) return;
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)).below();
            if (level.getBlockEntity(p) == null) return;
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
            if (h != null && test.ok(p, h)) found[0] = p.immutable();
        });
        return Optional.ofNullable(found[0]);
    }

    private static boolean holds(IItemHandler h, Predicate<ItemStack> wanted) {
        for (int i = 0; i < h.getSlots(); i++) if (wanted.test(h.getStackInSlot(i))) return true;
        return false;
    }
}
