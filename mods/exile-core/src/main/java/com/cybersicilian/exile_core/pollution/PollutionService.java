package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.AirEvolution;
import com.cybersicilian.exile.rules.world.AirModel;
import com.cybersicilian.exile.rules.factory.MachineBoost;
import com.cybersicilian.exile.rules.world.LandAbsorption;
import com.cybersicilian.exile_core.api.PollutionAccess;
import com.cybersicilian.exile_core.boost.MachineBoosts;
import com.cybersicilian.exile_core.garbage.GarbageRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The live air pollution: finds emitters, steps the model and answers {@link PollutionAccess}. Emitters are block
 * entities whose block has a row in {@link PollutionTable}; the loaded chunks are tracked from the chunk load and
 * unload events, so a step reads only each loaded chunk's block entities, never every block. Land absorption samples
 * sixteen surface columns of each polluted loaded chunk per step ({@link LandAbsorption}); an unloaded chunk keeps its
 * last sampled rate, or the table's default if it was never sampled. Heavy air withers leaves the same way, by a few
 * random columns per chunk and step ({@link #wither}), and nests found in the same block entity pass blight and creep
 * ({@link NestBlight}).
 */
public final class PollutionService implements PollutionAccess {
    public static final PollutionService INSTANCE = new PollutionService();

    private final Map<ResourceKey<Level>, Map<Long, LevelChunk>> loaded = new ConcurrentHashMap<>();
    /** Last sampled land rate (air per minute) of chunks that hold air, per level. */
    private final Map<ResourceKey<Level>, Map<Long, Double>> land = new ConcurrentHashMap<>();
    /** The nests the last step found, per level, for the radar to read ({@link NestRadar}). */
    private final Map<ResourceKey<Level>, List<BlockPos>> found = new ConcurrentHashMap<>();

    /** How many leaves down from the top of a column one withering reaches (a crown's top layers, not the tree). */
    static final int WITHER_DEPTH = 4;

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
        found.clear();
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

    /**
     * Where the table's nests stood at the last step in the level's ticking chunks (empty before the first step, with
     * pollution off, or with no {@code nests} rows). Up to one step old: a reader checks the block is still a nest.
     */
    public List<BlockPos> nests(ServerLevel level) { return found.getOrDefault(level.dimension(), List.of()); }

    /** The air each chunk's emitters add in one step (negative where scrubbers win). */
    public Map<Long, Double> emission(ServerLevel level) {
        return scan(level, null);
    }

    /**
     * One pass over the ticking chunks' block entities: the air their emitters add this step, and (into {@code nests},
     * when given) where the table's nests stand, so blight and creep cost no second scan.
     */
    private Map<Long, Double> scan(ServerLevel level, @javax.annotation.Nullable List<BlockPos> nests) {
        PollutionTable table = PollutionTable.INSTANCE;
        AirModel.Params p = table.model();
        Map<Long, Double> out = new HashMap<>();
        Map<Long, LevelChunk> chunks = loaded.get(level.dimension());
        if (chunks == null) return out;
        boolean findNests = nests != null && table.hasNests();
        for (Map.Entry<Long, LevelChunk> c : chunks.entrySet()) {
            if (!level.shouldTickBlocksAt(c.getKey())) continue;
            for (BlockEntity be : c.getValue().getBlockEntities().values()) {
                PollutionTable.Row row = table.rowFor(be.getBlockState());
                MachineBoost boost = MachineBoosts.get(be);   // a seated shard or core scales the smoke (#1116)
                if (row != null || !boost.empty()) out.merge(c.getKey(), p.perStep(table.emitted(row, boost.pollution())), Double::sum);
                if (findNests && table.nest(be.getBlockState()) != null) nests.add(be.getBlockPos());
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
        List<BlockPos> nests = new ArrayList<>();
        Map<Long, Double> emitted = scan(level, nests);
        found.put(level.dimension(), List.copyOf(nests));
        data.addCumulative(AirEvolution.emitted(emitted));
        Map<Long, Double> next = AirModel.step(data.air(), emitted, k -> p.perStep(landRate(level, k)), p);
        Map<Long, Double> rates = land.get(level.dimension());
        if (rates != null) rates.keySet().retainAll(next.keySet());
        data.set(next);
        wither(level, next);
        NestBlight.step(level, nests, this);
    }

    /**
     * Heavy air withers leaves (#1146, MineTorio's tree-killing done by our air): in each loaded chunk at or over the
     * table's wither line, {@code wither_columns} random columns are read, and a leaf on top turns into its withered
     * block, with the leaves under it down to {@link #WITHER_DEPTH}. Sampled, never ticked per block; neighbours get
     * no shape update, so a withered crown doesn't make the rest of the tree decay. With no {@code withers} rows (the
     * withered blocks' mod absent) it does nothing.
     */
    void wither(ServerLevel level, Map<Long, Double> air) {
        PollutionTable table = PollutionTable.INSTANCE;
        Map<Long, LevelChunk> chunks = loaded.get(level.dimension());
        if (!table.withers() || chunks == null) return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (Map.Entry<Long, Double> e : air.entrySet()) {
            LevelChunk c = chunks.get(e.getKey());
            if (c == null || table.effects().pressure(e.getValue()) < table.witherPressure()
                    || !level.shouldTickBlocksAt(e.getKey())) continue;
            for (int i = 0; i < table.witherColumns(); i++) {
                int ox = level.random.nextInt(16), oz = level.random.nextInt(16);
                pos.set(c.getPos().getBlockX(ox), c.getHeight(Heightmap.Types.MOTION_BLOCKING, ox, oz), c.getPos().getBlockZ(oz));
                for (int n = 0; n < WITHER_DEPTH; n++, pos.move(Direction.DOWN)) {
                    BlockState dead = table.withered(c.getBlockState(pos));
                    if (dead == null) break;
                    level.setBlock(pos, dead, Block.UPDATE_CLIENTS);
                }
            }
        }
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
    public Optional<BlockPos> polluter(Level level, BlockPos center, int chunkRadius) {
        if (!(level instanceof ServerLevel sl)) return Optional.empty();
        Map<Long, Double> air = PollutionData.get(sl).air();
        int cx = center.getX() >> 4, cz = center.getZ() >> 4;
        long worst = 0;
        double most = 0;
        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                long k = ChunkPos.asLong(cx + dx, cz + dz);
                double a = air.getOrDefault(k, 0.0);
                if (a > most) {
                    most = a;
                    worst = k;
                }
            }
        }
        if (most <= 0) return Optional.empty();
        Map<Long, LevelChunk> m = loaded.get(sl.dimension());
        LevelChunk c = m == null ? null : m.get(worst);
        BlockPos best = null;
        double rate = 0;
        if (c != null) {
            for (BlockEntity be : c.getBlockEntities().values()) {
                PollutionTable.Row row = PollutionTable.INSTANCE.rowFor(be.getBlockState());
                if (row != null && row.perMinute() > rate) {
                    rate = row.perMinute();
                    best = be.getBlockPos();
                }
            }
        }
        if (best != null) return Optional.of(best);
        ChunkPos at = new ChunkPos(worst);
        return Optional.of(sl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getMiddleBlockPosition(center.getY())));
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
