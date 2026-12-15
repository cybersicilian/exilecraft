package com.cybersicilian.exile_wilderness.world.ruin;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.neoforged.neoforge.common.Tags;

/**
 * Structures that stand as ruins (Ian, 2026-12-13, #2531: Fossils and Archaeology's seven structures are kept as
 * ruins). A structure in the tag {@code #exile_wilderness:stands_as_ruin} is weathered as each of its chunks is laid,
 * after its own pieces are placed ({@code StandingRuinMixin}), so a mod's standing building reads as a place left for
 * generations without its templates or its code being touched:
 *
 * <ul>
 *   <li>doors, shutters, glass, beds, cloth and lights are mostly gone;</li>
 *   <li>worked timber has rotted through in places;</li>
 *   <li>masonry is cracked and mossed, with a stone missing here and there, and vines hang on its open faces.</li>
 * </ul>
 *
 * Only what stands inside a piece's own box is touched, and only inside the chunk being laid. Anything that holds
 * something (a chest, a machine, a spawner, a sign) is left exactly as the structure set it, as are the ground, logs
 * and leaves. Every choice is a hash of the world seed and the block, so a ruin laid over several chunks is one ruin
 * and the same seed gives the same ruin. Any mod's structure can be made a ruin by adding it to the tag.
 */
public final class StandingRuins {
    public static final TagKey<Structure> STANDS_AS_RUIN =
            TagKey.create(Registries.STRUCTURE, ExileWilderness.id("stands_as_ruin"));

    /** The share of fragile things gone, of worked timber rotted away, and of masonry fallen out. */
    private static final double FRAGILE = 0.75, ROT = 0.22, FALLEN = 0.05;
    /** The share of masonry that is cracked, and that is mossed; and of its open faces that carry a vine. */
    private static final double CRACKED = 0.2, MOSSED = 0.25, VINES = 0.05;

    /** Masonry and what it weathers to: cracked first, mossy second (the same block where there is no such form). */
    private static final Map<Block, Block[]> WEATHERS = Map.ofEntries(
            Map.entry(Blocks.STONE_BRICKS, new Block[] {Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS}),
            Map.entry(Blocks.STONE_BRICK_STAIRS, new Block[] {Blocks.STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_STAIRS}),
            Map.entry(Blocks.STONE_BRICK_SLAB, new Block[] {Blocks.STONE_BRICK_SLAB, Blocks.MOSSY_STONE_BRICK_SLAB}),
            Map.entry(Blocks.STONE_BRICK_WALL, new Block[] {Blocks.STONE_BRICK_WALL, Blocks.MOSSY_STONE_BRICK_WALL}),
            Map.entry(Blocks.COBBLESTONE, new Block[] {Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE}),
            Map.entry(Blocks.COBBLESTONE_STAIRS, new Block[] {Blocks.COBBLESTONE_STAIRS, Blocks.MOSSY_COBBLESTONE_STAIRS}),
            Map.entry(Blocks.COBBLESTONE_SLAB, new Block[] {Blocks.COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_SLAB}),
            Map.entry(Blocks.COBBLESTONE_WALL, new Block[] {Blocks.COBBLESTONE_WALL, Blocks.MOSSY_COBBLESTONE_WALL}),
            Map.entry(Blocks.DEEPSLATE_BRICKS, new Block[] {Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS}),
            Map.entry(Blocks.DEEPSLATE_TILES, new Block[] {Blocks.CRACKED_DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES}),
            Map.entry(Blocks.POLISHED_BLACKSTONE_BRICKS,
                    new Block[] {Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS}),
            Map.entry(Blocks.NETHER_BRICKS, new Block[] {Blocks.CRACKED_NETHER_BRICKS, Blocks.NETHER_BRICKS}),
            Map.entry(Blocks.BRICKS, new Block[] {Blocks.BRICKS, Blocks.BRICKS}),
            Map.entry(Blocks.SANDSTONE, new Block[] {Blocks.SANDSTONE, Blocks.SANDSTONE}),
            Map.entry(Blocks.CUT_SANDSTONE, new Block[] {Blocks.SANDSTONE, Blocks.CUT_SANDSTONE}),
            Map.entry(Blocks.SMOOTH_SANDSTONE, new Block[] {Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE}));

    private StandingRuins() {
    }

    /** True for a structure the tag names. */
    public static boolean ruin(WorldGenLevel level, Structure structure) {
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(structure).is(STANDS_AS_RUIN);
    }

    /**
     * Weathers what a tagged structure's pieces laid in {@code box}, the part of the world the chunk being generated
     * may write to. Called after the structure's own placement; does nothing for any other structure.
     */
    public static void weather(WorldGenLevel level, Structure structure, List<StructurePiece> pieces, BoundingBox box) {
        if (pieces.isEmpty() || !ruin(level, structure)) {
            return;
        }
        long seed = level.getSeed();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (StructurePiece piece : pieces) {
            BoundingBox b = piece.getBoundingBox();
            int x0 = Math.max(b.minX(), box.minX()), x1 = Math.min(b.maxX(), box.maxX());
            int y0 = Math.max(b.minY(), box.minY()), y1 = Math.min(b.maxY(), box.maxY());
            int z0 = Math.max(b.minZ(), box.minZ()), z1 = Math.min(b.maxZ(), box.maxZ());
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    for (int y = y1; y >= y0; y--) {
                        p.set(x, y, z);
                        BlockState state = level.getBlockState(p);
                        if (!state.isAir()) {
                            wear(level, box, p, state, seed);
                        }
                    }
                }
            }
        }
    }

    private static void wear(WorldGenLevel level, BoundingBox box, BlockPos p, BlockState state, long seed) {
        if (state.hasBlockEntity() && !(state.getBlock() instanceof BedBlock)) {
            return;   // what holds something or bears words stays as it was set
        }
        double u = roll(seed, p, 1), v = roll(seed, p, 2);
        if (fragile(state)) {
            if (pairRoll(seed, p, state) < FRAGILE) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            return;
        }
        if (timber(state)) {
            if (u < ROT) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            return;
        }
        Block[] to = WEATHERS.get(state.getBlock());
        if (to == null) {
            return;
        }
        if (u < FALLEN) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            return;
        }
        Block next = v < CRACKED ? to[0] : v < CRACKED + MOSSED ? to[1] : state.getBlock();
        if (next != state.getBlock()) {
            level.setBlock(p, next.withPropertiesOf(state), Block.UPDATE_CLIENTS);
        }
        if (!state.isCollisionShapeFullBlock(level, p)) {
            return;
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos side = p.relative(d);
            if (box.isInside(side) && level.getBlockState(side).isAir() && roll(seed, side, 3 + d.get2DDataValue()) < VINES) {
                level.setBlock(side, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(d.getOpposite()), true),
                        Block.UPDATE_CLIENTS);
            }
        }
    }

    /** What stands open or goes out when a place is left. */
    private static boolean fragile(BlockState s) {
        return s.is(BlockTags.DOORS) || s.is(BlockTags.TRAPDOORS) || s.is(Tags.Blocks.GLASS_BLOCKS)
                || s.is(Tags.Blocks.GLASS_PANES) || s.is(BlockTags.BEDS) || s.is(BlockTags.WOOL)
                || s.is(BlockTags.WOOL_CARPETS) || s.is(BlockTags.CANDLES) || s.is(BlockTags.FLOWER_POTS)
                || s.is(BlockTags.FENCE_GATES) || s.getBlock() instanceof TorchBlock || s.getBlock() instanceof LanternBlock;
    }

    /** Worked timber: planks and what is cut from them. Logs and leaves are the wood's own and are left. */
    private static boolean timber(BlockState s) {
        return s.is(BlockTags.PLANKS) || s.is(BlockTags.WOODEN_STAIRS) || s.is(BlockTags.WOODEN_SLABS)
                || s.is(BlockTags.WOODEN_FENCES);
    }

    /**
     * The roll for a fragile block. A door's two halves and a bed's two ends share one roll (the lower half's, the
     * foot's), so neither is left standing alone.
     */
    private static double pairRoll(long seed, BlockPos p, BlockState state) {
        BlockPos key = p;
        if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
            key = p.below();
        } else if (state.getBlock() instanceof BedBlock
                && state.getValue(BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD) {
            key = p.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
        }
        return roll(seed, key, 1);
    }

    /** A number in [0, 1) that is the same for the same seed, block and {@code salt}. */
    private static double roll(long seed, BlockPos p, int salt) {
        long h = seed * 0x9E3779B97F4A7C15L ^ p.asLong() * 0xBF58476D1CE4E5B9L ^ salt * 0x94D049BB133111EBL;
        h ^= h >>> 30;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }
}
