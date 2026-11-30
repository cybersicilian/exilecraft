package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.AirEvolution;
import com.cybersicilian.exile.rules.world.AirModel;
import com.cybersicilian.exile.rules.world.LandAbsorption;
import com.cybersicilian.exile_core.api.PollutionAccess;
import com.cybersicilian.exile_core.garbage.GarbageRegistry;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The live air pollution: finds emitters, steps the model and answers {@link PollutionAccess}. Emitters are block
 * entities whose block has a row in {@link PollutionTable}; the loaded chunks are tracked from the chunk load and
 * unload events, so a step reads only each loaded chunk's block entities, never every block. Land absorption samples
 * sixteen surface columns of each polluted loaded chunk per step ({@link LandAbsorption}); an unloaded chunk keeps its
 * last sampled rate, or the table's default if it was never sampled.
 */
public final class PollutionService implements PollutionAccess {
    public static final PollutionService INSTANCE = new PollutionService();

    private final Map<ResourceKey<Level>, Map<Long, LevelChunk>> loaded = new ConcurrentHashMap<>();
    /** Last sampled land rate (air per minute) of chunks that hold air, per level. */
    private final Map<ResourceKey<Level>, Map<Long, Double>> land = new ConcurrentHashMap<>();

    private PollutionService() {}

    void track(ServerLevel level, LevelChunk chunk) {
        loaded.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>()).put(chunk.getPos().toLong(), chunk);
    }

    void untrack(ServerLevel level, ChunkPos pos) {
        Map<Long, LevelChunk> m = loaded.get(level.dimension());
        if (m != null) m.remove(pos.toLong());
    }

    void clear() {
        loaded.clear();
        land.clear();
    }

    public boolean isTracked(ServerLevel level, BlockPos pos) {
        Map<Long, LevelChunk> m = loaded.get(level.dimension());
        LevelChunk c = m == null ? null : m.get(chunk(pos));
        return c != null && c == level.getChunkAt(pos);
    }

    /** How many loaded chunks of the level are tracked for emitters. */
    public int tracked(ServerLevel level) {
        Map<Long, LevelChunk> m = loaded.get(level.dimension());
        return m == null ? 0 : m.size();
    }

    /** The air each chunk's emitters add in one step (negative where scrubbers win). */
    public Map<Long, Double> emission(ServerLevel level) {
        PollutionTable table = PollutionTable.INSTANCE;
        AirModel.Params p = table.model();
        Map<Long, Double> out = new HashMap<>();
        Map<Long, LevelChunk> chunks = loaded.get(level.dimension());
        if (chunks == null) return out;
        for (Map.Entry<Long, LevelChunk> c : chunks.entrySet()) {
            if (!level.shouldTickBlocksAt(c.getKey())) continue;
            for (BlockEntity be : c.getValue().getBlockEntities().values()) {
                PollutionTable.Row row = table.rowFor(be.getBlockState());
                if (row != null) out.merge(c.getKey(), p.perStep(row.perMinute()), Double::sum);
            }
        }
        return out;
    }

    /**
     * One model step for a level: the emitters' air in (and into the cumulative total), spread, the land's
     * absorption, decay. Runs on the interval; tests call it directly.
     */
    public void step(ServerLevel level) {
        PollutionData data = PollutionData.get(level);
        AirModel.Params p = PollutionTable.INSTANCE.model();
        Map<Long, Double> emitted = emission(level);
        data.addCumulative(AirEvolution.emitted(emitted));
        Map<Long, Double> next = AirModel.step(data.air(), emitted, k -> p.perStep(landRate(level, k)), p);
        Map<Long, Double> rates = land.get(level.dimension());
        if (rates != null) rates.keySet().retainAll(next.keySet());
        data.set(next);
    }

    /**
     * Air per minute the land of a chunk absorbs: the mean of its sampled surface columns' rates (top block by the
     * motion-blocking heightmap, so leaves and water count) when loaded, else its last sample or the default.
     */
    public double landRate(ServerLevel level, long chunk) {
        PollutionTable table = PollutionTable.INSTANCE;
        Map<Long, LevelChunk> m = loaded.get(level.dimension());
        LevelChunk c = m == null ? null : m.get(chunk);
        Map<Long, Double> rates = land.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
        if (c == null) return rates.getOrDefault(chunk, table.absorbDefault());
        int[] at = LandAbsorption.offsets(LandAbsorption.PER_SIDE);
        double[] samples = new double[at.length * at.length];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int i = 0;
        for (int ox : at) {
            for (int oz : at) {
                int y = c.getHeight(Heightmap.Types.MOTION_BLOCKING, ox, oz);
                samples[i++] = y < level.getMinBuildHeight() ? 0
                        : table.absorption(c.getBlockState(pos.set(c.getPos().getBlockX(ox), y, c.getPos().getBlockZ(oz))));
            }
        }
        double rate = LandAbsorption.chunkRate(samples);
        rates.put(chunk, rate);
        return rate;
    }

    private static long chunk(BlockPos pos) { return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4); }

    @Override
    public double airAt(Level level, BlockPos pos) {
        return level instanceof ServerLevel sl ? PollutionData.get(sl).at(chunk(pos)) : 0;
    }

    @Override
    public double meanAir(Level level, BlockPos center, int chunkRadius) {
        return level instanceof ServerLevel sl ? AirModel.mean(PollutionData.get(sl).air(), center.getX() >> 4, center.getZ() >> 4, chunkRadius) : 0;
    }

    @Override
    public double pressure(Level level, BlockPos center, int chunkRadius) {
        return PollutionTable.INSTANCE.effects().pressure(meanAir(level, center, chunkRadius));
    }

    @Override
    public double cropGrowth(Level level, BlockPos pos) { return PollutionTable.INSTANCE.effects().cropGrowth(airAt(level, pos)); }

    @Override
    public void addAir(Level level, BlockPos pos, double amount) {
        if (!(level instanceof ServerLevel sl)) return;
        PollutionData data = PollutionData.get(sl);
        data.add(chunk(pos), amount);
        data.addCumulative(amount);
    }

    @Override
    public double cumulative(Level level) { return level instanceof ServerLevel sl ? PollutionData.get(sl).cumulative() : 0; }

    @Override
    public double evolution(Level level) { return AirEvolution.of(cumulative(level), PollutionTable.INSTANCE.evolutionHalf()); }

    @Override
    public int garbageIn(Level level, BlockPos min, BlockPos max) {
        int n = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (int sy = level.getSectionIndex(Math.max(min.getY(), level.getMinBuildHeight()));
                        sy <= level.getSectionIndex(Math.min(max.getY(), level.getMaxBuildHeight() - 1)); sy++) {
                    LevelChunkSection section = chunk.getSection(sy);
                    if (section.hasOnlyAir() || !section.maybeHas(s -> s.is(GarbageRegistry.GARBAGE_TAG))) continue;
                    int y0 = level.getSectionYFromSectionIndex(sy) << 4;
                    for (int x = Math.max(min.getX(), cx << 4); x <= Math.min(max.getX(), (cx << 4) + 15); x++) {
                        for (int z = Math.max(min.getZ(), cz << 4); z <= Math.min(max.getZ(), (cz << 4) + 15); z++) {
                            for (int y = Math.max(min.getY(), y0); y <= Math.min(max.getY(), y0 + 15); y++) {
                                if (chunk.getBlockState(at.set(x, y, z)).is(GarbageRegistry.GARBAGE_TAG)) n++;
                            }
                        }
                    }
                }
            }
        }
        return n;
    }
}
