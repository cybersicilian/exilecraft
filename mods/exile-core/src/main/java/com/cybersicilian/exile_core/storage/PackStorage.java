package com.cybersicilian.exile_core.storage;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The pack's chest or barrel standing in for a retired vanilla one (#3437) where something builds a plan rather than
 * placing a template (a town's builders reading a blueprint, #2508): the plan's chests become working stores of the
 * building's own wood, paid for with the pack's chest item, since the vanilla chest can no longer be made. Templates
 * placed into a world don't come here: their containers become finds ({@code world.rewrite.LootHolds}).
 */
public final class PackStorage {
    /** The wood a plan with no recognisable timber is built in. */
    public static final String FALLBACK_WOOD = "oak";

    private PackStorage() {
    }

    /** Whether {@code s} is a retired vanilla store this class replaces. */
    public static boolean retired(BlockState s) {
        return s.is(Blocks.CHEST) || s.is(Blocks.TRAPPED_CHEST) || s.is(Blocks.BARREL);
    }

    /**
     * The pack's store for {@code s} in {@code wood} (falling back to {@link #FALLBACK_WOOD}), facing as {@code s}
     * faced; {@code s} unchanged when it is not a retired vanilla store.
     */
    public static BlockState replace(BlockState s, String wood) {
        if (!retired(s)) return s;
        String w = StorageRegistry.CHESTS.containsKey(wood) ? wood : FALLBACK_WOOD;
        if (s.is(Blocks.BARREL)) return StorageRegistry.BARRELS.get(w).get().defaultBlockState();
        Direction facing = s.getValue(BlockStateProperties.HORIZONTAL_FACING);
        return StorageRegistry.CHESTS.get(w).get().defaultBlockState().setValue(PackChestBlock.FACING, facing);
    }

    /**
     * The wood most of a plan's timber is (planks and logs, stripped or not) among the woods the pack makes chests in,
     * or empty when none is.
     */
    public static Optional<String> woodOf(Iterable<BlockState> blocks) {
        Map<String, Integer> counts = new HashMap<>();
        for (BlockState s : blocks) {
            wood(s.getBlock()).ifPresent(w -> counts.merge(w, 1, Integer::sum));
        }
        return counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey);
    }

    /** The chest wood a planks or log block is, when the pack makes chests in it. */
    static Optional<String> wood(Block b) {
        String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
        String base = null;
        for (String suffix : new String[] {"_planks", "_log", "_wood", "_stem", "_hyphae"}) {
            if (path.endsWith(suffix)) {
                base = path.substring(0, path.length() - suffix.length());
                break;
            }
        }
        if (base == null) return Optional.empty();
        if (base.startsWith("stripped_")) base = base.substring("stripped_".length());
        return StorageRegistry.CHESTS.containsKey(base) ? Optional.of(base) : Optional.empty();
    }
}
