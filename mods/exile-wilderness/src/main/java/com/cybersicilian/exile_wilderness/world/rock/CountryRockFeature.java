package com.cybersicilian.exile_wilderness.world.rock;

import com.cybersicilian.exile_core.world.update.WorldUpdates;
import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.rings.RingLayout;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Lays the region's rock (#1775, {@link CountryRock}): every block of plain stone in the chunk from the floor up turns
 * to it. Placed with no placement modifiers in the first step, so structures, ores and plants come after it and no
 * built block is touched; a chunk that is already whole is left alone, so a replay never turns a player's stone. The
 * stone is swapped in the chunk's own sections, since one solid rock for another changes no height, light or fluid.
 *
 * <p>Against land generated before it ({@link CountryRock#since}) the rock frays into the old stone over a few blocks
 * rather than stopping on the chunk's line.
 */
public class CountryRockFeature extends Feature<NoneFeatureConfiguration> {
    /** How far into this chunk old land's plain stone reaches, at most. */
    private static final int FRAY = 11;
    /** How far the floor rises and falls. */
    private static final int SWELL = 6;
    private static final int[] PROBES = {0, 8, 15};

    public CountryRockFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!(ctx.chunkGenerator().getBiomeSource() instanceof RingBiomeSource source) || source.layout() == null) {
            return false;
        }
        RingLayout layout = source.layout();
        WorldGenLevel level = ctx.level();
        ChunkAccess chunk = level.getChunk(ctx.origin());
        return layout.rock().on() && chunk instanceof ProtoChunk
                && lay(layout, chunk, oldSides(level, chunk.getPos(), layout.rock().since()), level.getSeed());
    }

    /** Which of the chunk's north, south, west and east neighbours were generated before the rock, one bit each. */
    private static int oldSides(WorldGenLevel level, ChunkPos at, int since) {
        int sides = 0;
        int[][] around = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        for (int s = 0; s < around.length; s++) {
            int x = at.x + around[s][0];
            int z = at.z + around[s][1];
            ChunkAccess c = level.hasChunk(x, z) ? level.getChunk(x, z, ChunkStatus.EMPTY, false) : null;
            if (c != null && c.getPersistedStatus().isOrAfter(ChunkStatus.FULL) && WorldUpdates.epochOf(c) < since) {
                sides |= 1 << s;
            }
        }
        return sides;
    }

    static boolean lay(RingLayout layout, ChunkAccess chunk, int oldSides, long seed) {
        CountryRock rock = layout.rock();
        int ox = chunk.getPos().getMinBlockX();
        int oz = chunk.getPos().getMinBlockZ();
        BlockState one = uniform(layout, rock, ox, oz);
        BlockState[] columns = one == null ? columns(layout, rock, ox, oz) : null;
        if (one != null && one.is(Blocks.STONE)) {
            return false;
        }
        int[] floors = floors(rock.floor(), ox, oz, seed);
        boolean placed = false;
        int lowest = chunk.getSectionIndex(Math.max(chunk.getMinBuildHeight(), rock.floor() - SWELL));
        for (int i = lowest; i < chunk.getSectionsCount(); i++) {
            LevelChunkSection section = chunk.getSection(i);
            if (section.hasOnlyAir() || !section.maybeHas(s -> s.is(Blocks.STONE))) {
                continue;
            }
            int base = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            placed |= layIn(section, base, one, columns, floors, oldSides, ox, oz, seed);
        }
        return placed;
    }

    private static boolean layIn(LevelChunkSection section, int base, BlockState one, BlockState[] columns,
                                 int[] floors, int oldSides, int ox, int oz, long seed) {
        boolean placed = false;
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int column = z << 4 | x;
                    if (base + y < floors[column] || section.getBlockState(x, y, z) != STONE
                            || oldSides != 0 && frays(oldSides, x, z, ox + x, base + y, oz + z, seed)) {
                        continue;
                    }
                    BlockState state = one != null ? one : columns[column];
                    if (state != STONE) {
                        section.setBlockState(x, y, z, state, false);
                        placed = true;
                    }
                }
            }
        }
        return placed;
    }

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();

    /** The chunk's one rock, or null where a contact crosses it. */
    private static BlockState uniform(RingLayout layout, CountryRock rock, int ox, int oz) {
        BlockState first = null;
        for (int dz : PROBES) {
            for (int dx : PROBES) {
                BlockState s = rock.of(layout, layout.cellAt(ox + dx, oz + dz)).state();
                if (first == null) {
                    first = s;
                } else if (s != first) {
                    return null;
                }
            }
        }
        return first;
    }

    private static BlockState[] columns(RingLayout layout, CountryRock rock, int ox, int oz) {
        BlockState[] out = new BlockState[256];
        for (int i = 0; i < out.length; i++) {
            out[i] = rock.of(layout, layout.cellAt(ox + (i & 15), oz + (i >> 4))).state();
        }
        return out;
    }

    /** Query the geological plan without loading a chunk. Old-save edge blending is placement-only. */
    public static @javax.annotation.Nullable String rockAt(ChunkGenerator generator, int x, int y, int z) {
        if (!(generator.getBiomeSource() instanceof RingBiomeSource source)) return null;
        RingLayout layout = source.layout();
        if (layout == null || !layout.rock().on() || y < floorAt(layout.rock().floor(), x, z, source.seed())) return null;
        CountryRock.Rock rock = layout.rock().of(layout, layout.cellAt(x, z));
        return rock.plain() ? null : rock.id().toString();
    }

    private static int floorAt(int floor, int x, int z, long seed) {
        double n = Seeded.noise(seed, x / 40.0, z / 40.0, 61);
        return floor + (int) Math.round((2 * n - 1) * SWELL);
    }

    private static int[] floors(int floor, int ox, int oz, long seed) {
        int[] out = new int[256];
        for (int i = 0; i < out.length; i++) {
            out[i] = floorAt(floor, ox + (i & 15), oz + (i >> 4), seed);
        }
        return out;
    }

    /** Whether old land's stone still shows here: likelier nearer the old side, in ragged lumps. */
    private static boolean frays(int sides, int x, int z, int wx, int y, int wz, long seed) {
        int d = FRAY;
        if ((sides & 1) != 0) d = Math.min(d, z);
        if ((sides & 2) != 0) d = Math.min(d, 15 - z);
        if ((sides & 4) != 0) d = Math.min(d, x);
        if ((sides & 8) != 0) d = Math.min(d, 15 - x);
        return d < FRAY && Seeded.noise3(seed, wx / 7.0, y / 5.0, wz / 7.0, 62) > (double) d / FRAY;
    }
}
