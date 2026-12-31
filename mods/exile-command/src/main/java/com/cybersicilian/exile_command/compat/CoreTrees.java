package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_core.compat.TreeWork;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

/** Loaded, bounded tree networks. Only a complete survey may authorize a single native cut. */
public final class CoreTrees {
    private CoreTrees() {}

    public record Stand(String product, int logs, int branches) {}

    public static int radius(BlockState state) {
        return CoreWork.loaded() && ModList.get().isLoaded("dynamictrees") ? TreeWork.radius(state) : 0;
    }

    /** A visible trunk can identify a wood type even before a complete harvest survey. */
    public static net.minecraft.world.level.block.Block visibleLog(BlockState state) {
        return radius(state)>=4 ? TreeWork.timber(state) : null;
    }

    public static Optional<Stand> inspect(ServerLevel level, BlockPos base, Predicate<BlockPos> permits, int limit) {
        var stem = level.getBlockState(base);
        if (radius(stem) < 4 || radius(level.getBlockState(base.below())) > 0) return Optional.empty();
        var log = TreeWork.timber(stem);
        if (log == null || log.asItem() == Items.AIR) return Optional.empty();
        var visited = new HashSet<BlockPos>();
        var open = new ArrayDeque<BlockPos>();
        open.add(base);
        int volume = 0, height = 0;
        while (!open.isEmpty()) {
            var at = open.remove();
            if (!visited.add(at)) continue;
            if (visited.size() > limit || !permits.test(at)) return Optional.empty();
            var state = level.getBlockState(at);
            int r = radius(state);
            if (r == 0 || state.hasBlockEntity() || TreeWork.timber(state) != log) return Optional.empty();
            volume += r * r;
            height = Math.max(height, at.getY() - base.getY() + 1);
            for (var d : Direction.values()) {
                var next = at.relative(d);
                if (visited.contains(next)) continue;
                if (!level.hasChunkAt(next)) return Optional.empty();
                if (radius(level.getBlockState(next)) == 0) continue;
                if (next.getY() < base.getY()) return Optional.empty();
                open.add(next);
            }
        }
        if (height < 4 || volume < 64 || !base.below().equals(TreeWork.root(level, base))) return Optional.empty();
        // An eight-pixel radius fills the whole voxel. Only native loot determines what enters storage.
        return Optional.of(new Stand(BuiltInRegistries.ITEM.getKey(log.asItem()).toString(), volume / 64, visited.size()));
    }

    public static boolean fell(ServerLevel level, BlockPos trunk, List<ItemStack> result) {
        return TreeWork.harvest(level, trunk, (at, stack) -> {
            if (!stack.isEmpty()) result.add(stack.copy());
        });
    }

    public static boolean matches(ItemStack seed, String species) {
        var log = TreeWork.seedLog(seed);
        return log != null && BuiltInRegistries.ITEM.getKey(log.asItem()).toString().equals(species);
    }

    public static boolean plant(ServerLevel level, BlockPos trunk, ItemStack seed) {
        return !seed.isEmpty() && TreeWork.plant(level, trunk, seed);
    }
}
