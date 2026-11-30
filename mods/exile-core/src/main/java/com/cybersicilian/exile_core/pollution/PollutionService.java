package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.AirModel;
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

/**
 * The live air pollution: finds emitters, steps the model and answers {@link PollutionAccess}. Emitters are block
 * entities whose block has a row in {@link PollutionTable}; the loaded chunks are tracked from the chunk load and
 * unload events, so a step reads only each loaded chunk's block entities, never every block.
 */
public final class PollutionService implements PollutionAccess {
    public static final PollutionService INSTANCE = new PollutionService();

    private final Map<ResourceKey<Level>, Map<Long, LevelChunk>> loaded = new ConcurrentHashMap<>();

    private PollutionService() {}

    void track(ServerLevel level, LevelChunk chunk) {
        loaded.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>()).put(chunk.getPos().toLong(), chunk);
    }

    void untrack(ServerLevel level, ChunkPos pos) {
        Map<Long, LevelChunk> m = loaded.get(level.dimension());
        if (m != null) m.remove(pos.toLong());
    }

    void clear() { loaded.clear(); }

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

    /** One model step for a level: the emitters' air in, spread, decay. Runs on the interval; tests call it directly. */
    public void step(ServerLevel level) {
        PollutionData data = PollutionData.get(level);
        data.set(AirModel.step(data.air(), emission(level), PollutionTable.INSTANCE.model()));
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
        if (level instanceof ServerLevel sl) PollutionData.get(sl).add(chunk(pos), amount);
    }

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
