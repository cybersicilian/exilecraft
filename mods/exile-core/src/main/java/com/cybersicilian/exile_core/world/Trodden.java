package com.cybersicilian.exile_core.world;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ground worn by feet: the one rule a trail between towns (Commons' {@code RoadWorks}, #2699), a generated street
 * (Exile Command's {@code StreetPiece}, #2808) and a cavern town's lane (#2816) share. Soil (the dirt tag: grass, dirt,
 * podzol; not a path already, not mud) wears to a dirt path. With {@code rock}, as on a cave floor, a bare rock also
 * wears smooth to its polished form where its mod has one ({@code polished_<rock>}, a {@code cobbled_} rock's too, so
 * cobbled deepslate goes to polished deepslate); a rock already polished, or with no polished form, stays. Sand, gravel
 * and anything under water never wear. A plant or snow layer standing on worn ground is trodden away. Plain level calls,
 * so it runs at generation (a {@code WorldGenLevel}) as well as live; the caller picks the update flags.
 */
public final class Trodden {
    private static final String POLISHED = "polished_", COBBLED = "cobbled_";
    /** Each rock's polished form, looked up once per block (generation runs on several threads). */
    private static final Map<Block, Optional<BlockState>> SMOOTH = new ConcurrentHashMap<>();

    private Trodden() {
    }

    /** What feet wear {@code top} to: a dirt path for soil, its polished form for a rock when {@code rock}; empty when it stays. */
    public static Optional<BlockState> worn(BlockState top, boolean rock) {
        if (top.is(BlockTags.DIRT)) {
            return top.is(Blocks.DIRT_PATH) || top.is(Blocks.MUD) ? Optional.empty() : Optional.of(Blocks.DIRT_PATH.defaultBlockState());
        }
        return rock ? SMOOTH.computeIfAbsent(top.getBlock(), Trodden::polished) : Optional.empty();
    }

    /** Whether the ground at {@code ground} wears: it has a worn form and nothing solid or wet stands on it. */
    public static boolean wears(LevelReader level, BlockPos ground, boolean rock) {
        return worn(level.getBlockState(ground), rock).isPresent() && open(level, ground.above());
    }

    /** Wears the ground at {@code ground}, treading away what stands on it; true when it changed. */
    public static boolean wear(LevelAccessor level, BlockPos ground, boolean rock, int flags) {
        Optional<BlockState> to = worn(level.getBlockState(ground), rock);
        BlockPos above = ground.above();
        if (to.isEmpty() || !open(level, above)) return false;
        if (!level.getBlockState(above).isAir()) level.setBlock(above, Blocks.AIR.defaultBlockState(), flags);
        level.setBlock(ground, to.get(), flags);
        return true;
    }

    /** Air, or something feet tread away (a plant, a snow layer), and no water. */
    static boolean open(LevelReader level, BlockPos above) {
        BlockState over = level.getBlockState(above);
        return level.getFluidState(above).isEmpty() && (over.isAir() || over.canBeReplaced());
    }

    /** The rock's polished form in its own mod: {@code polished_<path>}, {@code cobbled_} dropped; full blocks only. */
    static Optional<BlockState> polished(Block rock) {
        if (rock instanceof SlabBlock || rock instanceof StairBlock || rock instanceof WallBlock) return Optional.empty();
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(rock);
        String path = id.getPath();
        if (path.startsWith(POLISHED)) return Optional.empty();
        String base = path.startsWith(COBBLED) ? path.substring(COBBLED.length()) : path;
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), POLISHED + base))
                .filter(b -> b != rock && !(b instanceof SlabBlock || b instanceof StairBlock || b instanceof WallBlock))
                .map(Block::defaultBlockState);
    }
}
