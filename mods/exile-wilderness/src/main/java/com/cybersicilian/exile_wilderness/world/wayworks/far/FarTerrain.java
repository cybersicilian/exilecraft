package com.cybersicilian.exile_wilderness.world.wayworks.far;

import com.cybersicilian.exile_wilderness.world.places.LevelTerrain;
import com.cybersicilian.exile_wilderness.geo.Terrain;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Wayworks' far terrain (#3451): a level's columns as they look from a long way off, from the seed alone. Each column
 * costs one scan of the terrain noise down to its first solid block, answering its ground and its water surface together (exile_core BaseHeights,
 * kept for the structure starts that ask the same columns), and one biome read at the ground. No chunk is generated, so
 * a far view costs a read per column it draws rather than every generation step of every chunk under it.
 *
 * <p>The top block comes from the biome's broad kind of ground ({@link LevelTerrain#classify}): grass, sand, snow,
 * stone, and woods get a leaf canopy. Single trees, structures and carved caves are not drawn; the real chunk replaces the far one as the player nears.
 * Streams, lakes and the valleys they cut come from the drainage plan ({@link FarWater}), as the carve will lay them.
 * Pure in the seed and safe from any thread, as structure placement is.
 */
public final class FarTerrain {
    private final ServerLevel level;
    private final ChunkGenerator generator;
    private final RandomState noise;
    /** What fills the low ground: lava in a hot dimension's seas (the Nether), else water. */
    private final BlockState sea;

    public FarTerrain(ServerLevel level) {
        this.level = level;
        this.generator = level.getChunkSource().getGenerator();
        this.noise = level.getChunkSource().randomState();
        this.sea = (level.dimensionType().ultraWarm() ? Blocks.LAVA : Blocks.WATER).defaultBlockState();
    }

    public int minY() {
        return level.getMinBuildHeight();
    }

    /**
     * A square section of far columns, {@code width} on a side and {@code step} blocks apart from (x0, z0), each read
     * at its middle, row by row (z outer). The drainage plan is read once for the section ({@link FarWater}).
     */
    public FarColumn[] section(int x0, int z0, int step, int width) {
        FarWater water = FarWater.of(level, x0, z0, step * width, step);
        FarColumn[] out = new FarColumn[width * width];
        for (int j = 0; j < width; j++) {
            for (int i = 0; i < width; i++) {
                out[j * width + i] = column(x0 + i * step + step / 2, z0 + j * step + step / 2, water);
            }
        }
        return out;
    }

    /** One far column, with no planned water on it. */
    public FarColumn column(int x, int z) {
        return column(x, z, FarWater.NONE);
    }

    private FarColumn column(int x, int z, FarWater water) {
        int seaFloor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, noise);
        int seaTop = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, noise);
        // The plan's streams and lakes, and the valleys they cut, as the carve will leave them. Heights here are
        // exclusive (the first open block), the plan's are the top block's.
        FarWater.Cut cut = water.cut(x, z, seaFloor - 1, seaTop > seaFloor);
        int floor = cut.top() + 1;
        int surface = Math.max(seaTop, cut.water() == FarWater.DRY ? floor : cut.water() + 1);
        Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(floor),
                QuartPos.fromBlock(z), noise.sampler());
        boolean wet = surface > floor;
        BlockState fluid = !wet ? Blocks.AIR.defaultBlockState() : sea;
        Terrain.Ground kind = LevelTerrain.classify(biome);
        // Woods carry a canopy: about half a wood's columns stand a few blocks of leaves over the ground, picked by
        // the column's own position, so far forest reads as forest and not as bare lawn.
        int canopy = 0;
        if (kind == Terrain.Ground.WOOD && !wet) {
            long h = (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
            h ^= h >>> 29;
            if (Math.floorMod(h, 100) < 55) canopy = 4 + (int) Math.floorMod(h >>> 8, 5);
        }
        BlockState leaves = (biome.is(net.minecraft.tags.BiomeTags.IS_TAIGA) ? Blocks.SPRUCE_LEAVES : Blocks.OAK_LEAVES).defaultBlockState();
        return new FarColumn(floor, top(kind, wet, floor), ground(kind), surface, fluid, biome, canopy, leaves);
    }

    private static BlockState top(Terrain.Ground kind, boolean underWater, int y) {
        if (underWater) {
            return (kind == Terrain.Ground.OCEAN ? Blocks.GRAVEL : Blocks.SAND).defaultBlockState();
        }
        return switch (kind) {
            case SHORE, DRY -> Blocks.SAND.defaultBlockState();
            case SNOW -> Blocks.SNOW_BLOCK.defaultBlockState();
            case PEAK -> (y > 180 ? Blocks.SNOW_BLOCK : Blocks.STONE).defaultBlockState();
            case MARSH -> Blocks.MUD.defaultBlockState();
            case OCEAN, RIVER -> Blocks.SAND.defaultBlockState();
            default -> Blocks.GRASS_BLOCK.defaultBlockState();
        };
    }

    private static BlockState ground(Terrain.Ground kind) {
        return (kind == Terrain.Ground.DRY ? Blocks.SANDSTONE : Blocks.STONE).defaultBlockState();
    }
}
