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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A miner's resource scanner (#1271): it reads the real ground in a column under its drill head, {@link #RADIUS}
 * blocks each way and down to the bottom of the world, and counts ore blocks by kind ({@link OreKinds}). The miner
 * removes nothing; it mines the kind the player picks ({@link OreChoice}, the commonest by default) at the pace
 * {@link OreRichness} gives that kind's count.
 */
public final class GroundScan {
    public static final int RADIUS = 6;

    /** One kind of ore under the drill: how many blocks, and the block there is most of (its yield and particles). */
    public record Vein(int ore, ResourceLocation block) {}

    /** What the ground under a miner holds, by kind. */
    public record Result(Map<String, Vein> veins) {
        public static final Result NONE = new Result(Map.of());

        public List<String> offered() {
            return OreChoice.offered(counts());
        }

        public boolean minable() {
            return !offered().isEmpty();
        }

        /** The count of the commonest kind, for the too-lean message. */
        public int mostOre() {
            return veins.values().stream().mapToInt(Vein::ore).max().orElse(0);
        }

        private Map<String, Integer> counts() {
            Map<String, Integer> counts = new HashMap<>();
            veins.forEach((kind, vein) -> counts.put(kind, vein.ore()));
            return counts;
        }
    }

    private GroundScan() {}

    /** Sample the proposed drill head once per survey. A partial column cannot predict the miner's rate. */
    public static int preview(ServerLevel level, BlockPos drillHead, String kind) {
        if (MinerBlock.minerReadingNear(level, drillHead) != null) return OreRichness.CLAIMED;
        for (int x = (drillHead.getX() - RADIUS) >> 4; x <= (drillHead.getX() + RADIUS) >> 4; x++) {
            for (int z = (drillHead.getZ() - RADIUS) >> 4; z <= (drillHead.getZ() + RADIUS) >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) return OreRichness.UNLOADED;
            }
        }
        Vein vein = scan(level, drillHead).veins().get(kind);
        return vein == null ? 0 : vein.ore();
    }

    public static Result scan(LevelReader level, BlockPos drillHead) {
        Map<String, Map<Block, Integer>> blocks = new HashMap<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                for (int y = drillHead.getY() - 1; y >= level.getMinBuildHeight(); y--) {
                    BlockState state = level.getBlockState(pos.set(drillHead.getX() + dx, y, drillHead.getZ() + dz));
                    String kind = OreKinds.kindOf(state);
                    if (kind == null) continue;
                    blocks.computeIfAbsent(kind, k -> new HashMap<>()).merge(state.getBlock(), 1, Integer::sum);
                }
            }
        }
        Map<String, Vein> veins = new TreeMap<>();
        blocks.forEach((kind, byBlock) -> veins.put(kind, new Vein(
                byBlock.values().stream().mapToInt(Integer::intValue).sum(),
                BuiltInRegistries.BLOCK.getKey(commonest(byBlock)))));
        return new Result(veins);
    }

    /** The block there is most of; ties go to the first id in name order, so a scan always picks the same. */
    private static Block commonest(Map<Block, Integer> byBlock) {
        return byBlock.entrySet().stream()
                .max(Map.Entry.<Block, Integer>comparingByValue()
                        .thenComparing(e -> BuiltInRegistries.BLOCK.getKey(e.getKey()).toString(), (a, b) -> b.compareTo(a)))
                .map(Map.Entry::getKey).orElseThrow();
    }

    /** What mining the block yields: its loot without a tool (raw ore, coal, gems), else the block's own item. */
    public static ResourceLocation yieldOf(ServerLevel level, Block block, BlockPos at) {
        for (ItemStack drop : Block.getDrops(block.defaultBlockState(), level, at, null)) {
            if (!drop.isEmpty()) return BuiltInRegistries.ITEM.getKey(drop.getItem());
        }
        return BuiltInRegistries.ITEM.getKey(block.asItem());
    }
}
