package com.cybersicilian.exile_scp.quiet;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.ScpRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Quiet's town, one chunk at a time: every chunk is a lot with a lane along its north and west edges, and on
 * the lot a house, a hall or a dead yard. Houses have ordinary two-high doorways a Composer can't pass; halls have
 * four-high ones it can. The plaza at chunk (0, 0) holds the breach home. Built in code, like the wayside, so there
 * are no structure files to keep; every lot is drawn from the chunk's own random, so the town is the same each time.
 */
public class QuietTownFeature extends Feature<NoneFeatureConfiguration> {
    public static final ResourceKey<LootTable> HOUSE_LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(ExileScp.MOD_ID, "chests/quiet_house"));
    public static final ResourceKey<LootTable> HALL_LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(ExileScp.MOD_ID, "chests/quiet_hall"));

    private static final int G = Quiet.GROUND;

    public QuietTownFeature(Codec<NoneFeatureConfiguration> codec) { super(codec); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        ChunkPos chunk = new ChunkPos(context.origin());
        RandomSource random = RandomSource.create(level.getSeed() ^ chunk.toLong() * 0x9E3779B97F4A7C15L);
        int x0 = chunk.getMinBlockX();
        int z0 = chunk.getMinBlockZ();
        lanes(level, random, x0, z0);
        if (chunk.x == 0 && chunk.z == 0) {
            plaza(level, random, x0, z0);
        } else {
            int roll = random.nextInt(8);
            if (roll == 0) yard(level, random, x0, z0);
            else if (roll == 1) hall(level, random, x0, z0);
            else house(level, random, x0, z0);
        }
        return true;
    }

    // --- pieces ---------------------------------------------------------------------------------------------

    private void lanes(WorldGenLevel level, RandomSource random, int x0, int z0) {
        for (int i = 0; i < 16; i++) {
            for (int j = 0; j < 2; j++) {
                lane(level, random, new BlockPos(x0 + i, G, z0 + j));
                lane(level, random, new BlockPos(x0 + j, G, z0 + i));
            }
        }
        // A dead street lamp at the crossing: a post with a chain where the lamp was.
        put(level, new BlockPos(x0 + 2, G + 1, z0 + 2), Blocks.SPRUCE_FENCE.defaultBlockState());
        put(level, new BlockPos(x0 + 2, G + 2, z0 + 2), Blocks.SPRUCE_FENCE.defaultBlockState());
        put(level, new BlockPos(x0 + 2, G + 3, z0 + 2), Blocks.SPRUCE_FENCE.defaultBlockState());
        put(level, new BlockPos(x0 + 2, G + 4, z0 + 2), Blocks.CHAIN.defaultBlockState());
    }

    private void lane(WorldGenLevel level, RandomSource random, BlockPos pos) {
        int r = random.nextInt(10);
        put(level, pos, r < 6 ? Blocks.DIRT_PATH.defaultBlockState() : r < 9 ? Blocks.GRAVEL.defaultBlockState()
                : Blocks.COBBLESTONE.defaultBlockState());
    }

    private void plaza(WorldGenLevel level, RandomSource random, int x0, int z0) {
        for (int x = 3; x < 15; x++) {
            for (int z = 3; z < 15; z++) {
                put(level, new BlockPos(x0 + x, G, z0 + z), random.nextInt(4) == 0
                        ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                put(level, new BlockPos(x0 + 8 + dx, G, z0 + 8 + dz), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            }
        }
        BlockState breach = ScpRegistry.BREACH.get().defaultBlockState();
        put(level, Quiet.HOME_BREACH, breach);
        put(level, Quiet.HOME_BREACH.above(), breach);
        for (int[] c : new int[][] {{4, 4}, {12, 4}, {4, 12}, {12, 12}}) {
            for (int y = 1; y <= 3; y++) put(level, new BlockPos(x0 + c[0], G + y, z0 + c[1]), Blocks.STONE_BRICK_WALL.defaultBlockState());
        }
    }

    private void yard(WorldGenLevel level, RandomSource random, int x0, int z0) {
        for (int i = 0; i < 6; i++) {
            BlockPos p = new BlockPos(x0 + 3 + random.nextInt(12), G + 1, z0 + 3 + random.nextInt(12));
            put(level, p, Blocks.DEAD_BUSH.defaultBlockState());
            put(level, p.below(), Blocks.COARSE_DIRT.defaultBlockState());
        }
        BlockPos tree = new BlockPos(x0 + 6 + random.nextInt(5), G + 1, z0 + 6 + random.nextInt(5));
        int h = 3 + random.nextInt(3);
        for (int y = 0; y < h; y++) put(level, tree.above(y), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
        put(level, tree.above(h - 1).east(), Blocks.DARK_OAK_FENCE.defaultBlockState());
        put(level, tree.above(h - 2).north(), Blocks.DARK_OAK_FENCE.defaultBlockState());
    }

    private void house(WorldGenLevel level, RandomSource random, int x0, int z0) {
        int w = 7 + random.nextInt(5);
        int d = 7 + random.nextInt(5);
        int ax = x0 + 3 + random.nextInt(15 - 2 - w);
        int az = z0 + 3;
        building(level, random, ax, az, w, d, 4, 1, 2, Blocks.SPRUCE_PLANKS.defaultBlockState(),
                Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), Blocks.DARK_OAK_SLAB.defaultBlockState(), HOUSE_LOOT, 1);
    }

    private void hall(WorldGenLevel level, RandomSource random, int x0, int z0) {
        building(level, random, x0 + 3, z0 + 3, 12, 12, 6, 2, 4, Blocks.STONE_BRICKS.defaultBlockState(),
                Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Blocks.STONE_BRICK_SLAB.defaultBlockState(), HALL_LOOT, 2);
    }

    /**
     * A box of a building: walls {@code wallH} high on a cobbled footing, a flat slab roof, broken windows, one
     * doorway on the north (lane) side {@code doorW} wide and {@code doorH} high, cobwebs up in the corners, and
     * {@code chests} chests against the back wall.
     */
    private void building(WorldGenLevel level, RandomSource random, int ax, int az, int w, int d, int wallH,
                          int doorW, int doorH, BlockState wall, BlockState corner, BlockState roofSlab,
                          ResourceKey<LootTable> loot, int chests) {
        int doorX = ax + (w - doorW) / 2;
        for (int x = ax; x < ax + w; x++) {
            for (int z = az; z < az + d; z++) {
                boolean edgeX = x == ax || x == ax + w - 1;
                boolean edgeZ = z == az || z == az + d - 1;
                boolean edge = edgeX || edgeZ;
                put(level, new BlockPos(x, G, z), edge ? Blocks.COBBLESTONE.defaultBlockState()
                        : random.nextInt(6) == 0 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState());
                for (int y = 1; y <= wallH; y++) {
                    BlockPos p = new BlockPos(x, G + y, z);
                    BlockState s;
                    if (edgeX && edgeZ) s = corner;
                    else if (edge) {
                        boolean door = z == az && x >= doorX && x < doorX + doorW && y <= doorH;
                        boolean window = y == 2 && (x + z) % 3 == 0 && !(edgeX && edgeZ);
                        s = door || window ? Blocks.AIR.defaultBlockState()
                                : random.nextInt(9) == 0 ? Blocks.COBBLESTONE.defaultBlockState() : wall;
                    } else {
                        s = y == wallH && random.nextInt(14) == 0 ? Blocks.COBWEB.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    }
                    put(level, p, s);
                }
                // The roof, with a few holes fallen in.
                put(level, new BlockPos(x, G + wallH + 1, z), random.nextInt(16) == 0 && !edge ? Blocks.AIR.defaultBlockState()
                        : roofSlab.setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            }
        }
        for (int i = 0; i < chests; i++) {
            BlockPos chest = new BlockPos(ax + 1 + random.nextInt(w - 2), G + 1, az + d - 2);
            put(level, chest, find(Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH)));
            RandomizableContainer.setBlockEntityLootTable(level, random, chest, loot);
        }
        // Clutter: an overturned barrel and a little carpet left behind.
        put(level, new BlockPos(ax + 1, G + 1, az + 1 + random.nextInt(d - 2)), find(Blocks.BARREL.defaultBlockState()));
        put(level, new BlockPos(ax + w / 2, G + 1, az + d / 2), Blocks.RED_CARPET.defaultBlockState());
    }

    /**
     * Exile Core's nailed crate, a find, where it is installed (docs/loot-finds.md: nothing a structure places is
     * storage); else {@code fallback}. Looked up by id, since this mod does not compile against Exile Core.
     */
    private static BlockState find(BlockState fallback) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_core", "find_crate"))
                .map(Block::defaultBlockState).orElse(fallback);
    }

    private static void put(WorldGenLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }
}
