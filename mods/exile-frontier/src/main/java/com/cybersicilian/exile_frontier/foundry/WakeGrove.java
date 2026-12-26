package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

/**
 * The first binding is plant fibre, pulled from grass by hand, so the Wake Hall's door must open onto grass and a
 * few trees (#213). A river, beach or ocean at the world's centre can take them away; then a small grove is planted
 * in front of the door: a raised turf pad with grass, ferns and young oaks and birches (Exile Core's species features,
 * so they are Dynamic Trees; README rule 1). Ground that already has enough is left as it is.
 */
final class WakeGrove {
    /** How far from the door the grass and trees must be. */
    static final int REACH = 32;
    static final int MIN_GRASS = 12;
    static final int MIN_TREES = 3;
    /** Blocks that yield plant fibre (Exile Tinkers' tag); vanilla grass and ferns count without it. */
    private static final TagKey<Block> FIBRE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile_tinkers", "yields_plant_fibre"));
    /** The soil under a Dynamic Trees trunk, which is not in {@code #minecraft:dirt}. */
    private static final TagKey<Block> ROOTY_SOIL =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("dynamictrees", "rooty_soil"));
    private static final ResourceKey<ConfiguredFeature<?, ?>> OAK = species("oak");
    private static final ResourceKey<ConfiguredFeature<?, ?>> BIRCH = species("birch");
    private static final int PAD = 6;
    private static final int[][] TREES = {{-3, -2}, {3, -1}, {-4, 3}, {3, 3}}; // off the Wake Road (|x| <= 2)

    private WakeGrove() {
    }

    record Survey(int grass, int trees) {
        boolean enough() {
            return grass >= MIN_GRASS && trees >= MIN_TREES;
        }
    }

    /** Plants the grove in front of {@code door} (facing south) unless the ground already has enough. */
    static Survey ensure(ServerLevel level, BlockPos door) {
        Survey found = survey(level, door, REACH);
        if (found.enough()) {
            return found;
        }
        plant(level, door.offset(0, 0, PAD + 4));
        Survey after = survey(level, door, REACH);
        ExileFrontier.LOG.info("Wake Hall: {} grass and {} trees within {} blocks, so planted a grove ({} and {} now)",
                found.grass(), found.trees(), REACH, after.grass(), after.trees());
        return after;
    }

    /** Fibre plants and tree trunks (a log column standing on soil) within {@code reach} of {@code at}. */
    static Survey survey(ServerLevel level, BlockPos at, int reach) {
        int grass = 0;
        int trees = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = at.getX() - reach; x <= at.getX() + reach; x++) {
            for (int z = at.getZ() - reach; z <= at.getZ() + reach; z++) {
                if (onRoad(at, x, z)) continue;
                int top = surface(level, x, z);
                for (int y = top; y >= top - 40 && y > level.getMinBuildHeight(); y--) {
                    BlockState s = level.getBlockState(p.set(x, y, z));
                    if (isFibre(s)) {
                        grass++;
                        break; // One distinct harvest per column.
                    } else if (s.is(BlockTags.LOGS) && isSoil(level.getBlockState(p.set(x, y - 1, z)))) {
                        trees++;
                        break;
                    } else if (!s.isAir() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS) && !s.canBeReplaced()) {
                        break;
                    }
                }
            }
        }
        return new Survey(grass, trees);
    }

    /** The first air above the column's top solid block, loading the chunk if it isn't (Level.getHeight won't). */
    static int surface(ServerLevel level, int x, int z) {
        return level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
    }

    private static boolean onRoad(BlockPos door, int x, int z) {
        int row = z - door.getZ() + WakeLibrary.SOUTH;
        return Math.abs(x - door.getX()) <= WakeRoad.VERGE && row >= WakeRoad.START && row <= WakeRoad.END;
    }

    /**
     * One final pass during the initial Foundry build, after earthworks, stairs and lodge. Never run on return.
     * No regrading, uprooting or drops. Try existing turf close to the door first and leave occupied ground alone.
     * The survey measures harvestable columns. It cannot promise that every route to them will be walkable.
     */
    static Survey afterBuilding(ServerLevel level, BlockPos door) {
        Survey initial = survey(level, door, REACH);
        int missing = MIN_GRASS - initial.grass();
        if (missing <= 0) return initial;
        BlockState grass = Blocks.SHORT_GRASS.defaultBlockState();
        plants:
        for (int r = 1; r <= REACH; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = 1; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), dz) != r) continue;
                    int x = door.getX() + dx, z = door.getZ() + dz;
                    if (onRoad(door, x, z)) continue;
                    BlockPos at = new BlockPos(x, surface(level, x, z), z);
                    if (Math.abs(at.getY() - door.getY()) > 4 || !level.getBlockState(at).isAir()
                            || !level.getBlockState(at.above()).isAir() || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)
                            || !grass.canSurvive(level, at)) continue;
                    if (level.setBlock(at, grass, Block.UPDATE_CLIENTS) && --missing == 0) break plants;
                }
            }
        }
        return survey(level, door, REACH);
    }

    static boolean isFibre(BlockState s) {
        if (s.getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).orElse(DoubleBlockHalf.LOWER)
                == DoubleBlockHalf.UPPER) return false;
        return s.is(FIBRE) || s.is(Blocks.SHORT_GRASS) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.FERN)
                || s.is(Blocks.LARGE_FERN);
    }

    private static boolean isSoil(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(ROOTY_SOIL);
    }

    private static ResourceKey<ConfiguredFeature<?, ?>> species(String name) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE,
                ResourceLocation.fromNamespaceAndPath("exile_core", "species/" + name));
    }

    /** A round turf pad at the door's level, built up from whatever is below (water, sand, stone). */
    private static void plant(ServerLevel level, BlockPos centre) {
        RandomSource random = RandomSource.create(level.getSeed() ^ 0x6A0FE5L);
        int floor = centre.getY() - 1;
        for (int dx = -PAD; dx <= PAD; dx++) {
            for (int dz = -PAD; dz <= PAD; dz++) {
                if (dx * dx + dz * dz > PAD * PAD + 2) {
                    continue;
                }
                int x = centre.getX() + dx;
                int z = centre.getZ() + dz;
                for (int y = floor + 1; y <= floor + 12; y++) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                for (int y = floor - 1; y > level.getMinBuildHeight() && level.getBlockState(new BlockPos(x, y, z))
                        .canBeReplaced(); y--) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                level.setBlock(new BlockPos(x, floor - 1, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(x, floor, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                if (random.nextInt(3) > 0) {
                    BlockState plant = random.nextInt(5) == 0 ? Blocks.FERN.defaultBlockState()
                            : Blocks.SHORT_GRASS.defaultBlockState();
                    level.setBlock(new BlockPos(x, floor + 1, z), plant, Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int i = 0; i < TREES.length; i++) {
            BlockPos at = new BlockPos(centre.getX() + TREES[i][0], floor + 1, centre.getZ() + TREES[i][1]);
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            grow(level, i % 2 == 0 ? OAK : BIRCH, at, random);
        }
    }

    private static void grow(ServerLevel level, ResourceKey<ConfiguredFeature<?, ?>> tree, BlockPos at,
            RandomSource random) {
        level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getHolder(tree)
                .ifPresent(feature -> feature.value().place(level, level.getChunkSource().getGenerator(), random, at));
    }
}
