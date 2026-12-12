package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CoreStores;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.ModList;

/**
 * Stockpile districts (docs/plans/districts.md § 6, D5, #2447): ground the haulers treat as the town's stores. What a
 * hauler carries goes to the town's biggest yard first, into the containers standing on its cells near the middle; when they are full
 * the hauler sets down a barrel from the stores on a free yard cell and fills that. With no yard, the stores as before.
 */
final class Yards {
    private Yards() {}

    /** Where a yard's goods are set down: its middle, on the ground. */
    record Yard(BlockPos at, Districts.District district) {}

    static Optional<Yard> of(ServerLevel level, BlockPos near) {
        if (!ModList.get().isLoaded("exile_commons")) return Optional.empty();
        return CommonsDistricts.largest(level, near, DistrictKind.STOCKPILE).map(d -> {
            int[] m = d.cells.middle();
            return new Yard(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(m[0], 0, m[1])), d);
        });
    }

    /** Stores {@code stack} in the yard, setting down a barrel from the stores round {@code stores} if it needs one; the rest. */
    static ItemStack store(ServerLevel level, Yard yard, BlockPos stores, ItemStack stack) {
        ItemStack rest = intoYard(level, yard, stack);
        if (!rest.isEmpty() && barrel(level, yard, stores)) rest = intoYard(level, yard, rest);
        return rest;
    }

    /** Fills the containers standing on yard cells near its middle (only those: stores beside the yard are not it). */
    private static ItemStack intoYard(ServerLevel level, Yard yard, ItemStack stack) {
        int r = Hauler.NEAR_STORES;
        for (int dx = -r; dx <= r && !stack.isEmpty(); dx++) {
            for (int dz = -r; dz <= r && !stack.isEmpty(); dz++) {
                int x = yard.at().getX() + dx, z = yard.at().getZ() + dz;
                if (!yard.district().cells.contains(x, z)) continue;
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)).below();
                if (level.getBlockEntity(top) != null) stack = CoreStores.feed(level, top, stack);
            }
        }
        return stack;
    }

    /** Takes a barrel from the stores and sets it on a free yard cell near the middle; false when there is none or no room. */
    private static boolean barrel(ServerLevel level, Yard yard, BlockPos stores) {
        Optional<BlockPos> spot = free(level, yard);
        if (spot.isEmpty()) return false;
        // the pack's barrels (#3437): any wood's; the vanilla barrel is retired
        ItemStack b = CoreStores.take(level, stores, Hauler.STORES, s -> s.is(net.neoforged.neoforge.common.Tags.Items.BARRELS_WOODEN)
                && s.getItem() instanceof net.minecraft.world.item.BlockItem, 1);
        if (b.isEmpty()) return false;
        level.setBlockAndUpdate(spot.get(), ((net.minecraft.world.item.BlockItem) b.getItem()).getBlock().defaultBlockState());
        return true;
    }

    /** The nearest yard cell to the middle, within reach of it, with open air on solid ground. */
    private static Optional<BlockPos> free(ServerLevel level, Yard yard) {
        int r = Hauler.NEAR_STORES;
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int x = yard.at().getX() + dx, z = yard.at().getZ() + dz;
                if (!yard.district().cells.contains(x, z)) continue;
                BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
                if (!level.getBlockState(p).isAir() || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
                double d = dx * dx + dz * dz;
                if (d < bestD) {
                    best = p;
                    bestD = d;
                }
            }
        }
        return Optional.ofNullable(best);
    }
}
