package io.github.stainlessstasis.satiscraftory.factory_component.miner;

import io.github.stainlessstasis.satiscraftory.resource_scan.OreKinds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * A miner's resource scanner (#1271): it reads the real ground in a column under its drill head, {@link #RADIUS}
 * blocks each way and down to the bottom of the world, and counts ore blocks by kind ({@link OreKinds}). The miner
 * removes nothing; it mines the commonest kind at the pace {@link OreRichness} gives that count.
 */
public final class GroundScan {
    public static final int RADIUS = 6;

    /** What the ground under a miner holds: its commonest kind (null for none), that kind's count and commonest block. */
    public record Result(@Nullable String kind, int ore, @Nullable Block block) {
        public static final Result NONE = new Result(null, 0, null);

        public boolean minable() {
            return kind != null && OreRichness.minable(ore);
        }
    }

    private GroundScan() {}

    public static Result scan(LevelReader level, BlockPos drillHead) {
        Map<String, Integer> byKind = new HashMap<>();
        Map<String, Map<Block, Integer>> blocks = new HashMap<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                for (int y = drillHead.getY() - 1; y >= level.getMinBuildHeight(); y--) {
                    BlockState state = level.getBlockState(pos.set(drillHead.getX() + dx, y, drillHead.getZ() + dz));
                    String kind = OreKinds.kindOf(state);
                    if (kind == null) continue;
                    byKind.merge(kind, 1, Integer::sum);
                    blocks.computeIfAbsent(kind, k -> new HashMap<>()).merge(state.getBlock(), 1, Integer::sum);
                }
            }
        }
        OreRichness.Dominant dominant = OreRichness.dominant(byKind);
        if (dominant.kind() == null) return Result.NONE;
        Block block = blocks.get(dominant.kind()).entrySet().stream()
                .max(Map.Entry.<Block, Integer>comparingByValue()
                        .thenComparing(e -> BuiltInRegistries.BLOCK.getKey(e.getKey()).toString(), (a, b) -> b.compareTo(a)))
                .map(Map.Entry::getKey).orElse(null);
        return new Result(dominant.kind(), dominant.count(), block);
    }

    /** What mining the block yields: its loot without a tool (raw ore, coal, gems), else the block's own item. */
    public static ResourceLocation yieldOf(ServerLevel level, Block block, BlockPos at) {
        for (ItemStack drop : Block.getDrops(block.defaultBlockState(), level, at, null)) {
            if (!drop.isEmpty()) return BuiltInRegistries.ITEM.getKey(drop.getItem());
        }
        return BuiltInRegistries.ITEM.getKey(block.asItem());
    }
}
