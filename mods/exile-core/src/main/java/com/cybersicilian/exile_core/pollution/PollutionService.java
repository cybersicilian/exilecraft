package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.AirEvolution;
import com.cybersicilian.exile.rules.world.AirMix;
import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.cybersicilian.exile.rules.world.AirMix.Mix;
import com.cybersicilian.exile.rules.world.AirModel;
import com.cybersicilian.exile.rules.world.LandAbsorption;
import com.cybersicilian.exile_core.api.PollutionAccess;
import com.cybersicilian.exile_core.garbage.GarbageRegistry;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongToDoubleFunction;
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
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The live air pollution: finds emitters, steps the model and answers {@link PollutionAccess}. Emitters are block
 * entities whose block has a row in {@link PollutionTable}; the loaded chunks are tracked from the chunk load and
 * unload events, so a step reads only each loaded chunk's block entities, never every block. Land absorption samples
 * sixteen surface columns of each polluted loaded chunk per step ({@link LandAbsorption}); an unloaded chunk keeps its
 * last sampled rate, or the table's default if it was never sampled. Heavy air withers leaves the same way, by a few
 * random columns per chunk and step ({@link #wither}), and nests found in the same block entity pass blight and creep
 * ({@link NestBlight}).
 *
 * <p>Compounds (#977): each emitter's air is split by its block's mix ({@link AirMixes}) and every compound is stepped
 * beside the total ({@link AirMix}); scrubbers and the land take from each compound by its share, and a scrubber turns
 * the sulphur dioxide it takes into acid ({@link ScrubberBlockEntity#caught}).</p>
 *
 * <p>Gases (#954): a gas let into the open adds its air at once ({@link #vent}); a metered flare adds air each step by
 * what it burns and how fast ({@link GasAir#flaring}), less than venting the same gas.</p>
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
        return scan(level, null).total();
    }

    /** One scan's findings: net air per chunk, each compound's emission, what scrubbers take, and the scrubbers. */
    private record Scan(Map<Long, Double> total, Map<Compound, Map<Long, Double>> emitted, Map<Long, Double> scrubbed,
                        List<Catch> scrubbers) {}

    /** A scrubber and the air it takes per step. */
    private record Catch(ScrubberBlockEntity scrubber, double perStep) {}

    /**
     * One pass over the ticking chunks' block entities: the air their emitters add this step, and (into {@code nests},
     * when given) where the table's nests stand, so blight and creep cost no second scan.
     */
    private Scan scan(ServerLevel level, @javax.annotation.Nullable List<BlockPos> nests) {
        PollutionTable table = PollutionTable.INSTANCE;
        AirModel.Params p = table.model();
        Map<Long, Double> out = new HashMap<>(), scrubbed = new HashMap<>();
        Map<Compound, Map<Long, Double>> emitted = new EnumMap<>(Compound.class);
        List<Catch> scrubbers = new ArrayList<>();
        Scan scan = new Scan(out, emitted, scrubbed, scrubbers);
        Map<Long, LevelChunk> chunks = loaded.get(level.dimension());
        if (chunks == null) return scan;
        boolean findNests = nests != null && table.hasNests();
        for (Map.Entry<Long, LevelChunk> c : chunks.entrySet()) {
            if (!level.shouldTickBlocksAt(c.getKey())) continue;
            for (BlockEntity be : c.getValue().getBlockEntities().values()) {
                PollutionTable.Row row = table.rowFor(be);
                // Smoke follows draw: a seated shard or core, or Overclock, scales it (#1116, #2490 M2).
                var upgrades = com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades.stats(be);
                if (row != null || upgrades.count() > 0) {
                    double a = p.perStep(table.emitted(row, upgrades.draw()));
                    if (a > 0 && be instanceof net.minecraft.world.level.block.entity.CampfireBlockEntity fire
                            && com.cybersicilian.exile_core.food.campfire.CampfireFuel.of(fire).exile$vented()) a = 0;
                    if (a > 0 && com.cybersicilian.exile_core.food.campfire.Flues.vented(level, be.getBlockPos())
                            && (!(be instanceof Burner b) || !level.canSeeSky(b.exhaust(be.getBlockPos())))) a = 0;
                    long outlet = c.getKey();
                    if (a > 0 && be instanceof Burner burner) {
                        long candidate = net.minecraft.world.level.ChunkPos.asLong(burner.exhaust(be.getBlockPos()));
                        if (chunks.containsKey(candidate) && level.shouldTickBlocksAt(candidate)) outlet = candidate;
                    }
                    out.merge(outlet, a, Double::sum);
                    if (a > 0) {
                        emit(emitted, outlet, a, AirMixes.INSTANCE.smoke(be));
                    } else if (a < 0) {
                        scrubbed.merge(c.getKey(), -a, Double::sum);
                        if (be instanceof ScrubberBlockEntity s) scrubbers.add(new Catch(s, -a));
                    }
                }
                // A flare's smoke follows what it burns and how fast, milder than venting it (#954).
                GasAir.Release flare = GasAir.INSTANCE.flaring(be);
                if (flare != null && flare.air() > 0) {
                    double a = p.perStep(flare.air());
                    out.merge(c.getKey(), a, Double::sum);
                    emit(emitted, c.getKey(), a, flare.mix());
                }
                if (findNests && table.nest(be.getBlockState()) != null) nests.add(be.getBlockPos());
            }
        }
        return scan;
    }

    /** Adds {@code a} of air in chunk {@code k} to each compound's emission by the mix's shares. */
    private static void emit(Map<Compound, Map<Long, Double>> emitted, long k, double a, Mix mix) {
        AirMix.split(a, mix).forEach((cmp, v) -> emitted.computeIfAbsent(cmp, x -> new HashMap<>()).merge(k, v, Double::sum));
    }

    /**
     * One model step for a level: the emitters' air in (and into the cumulative total), spread, the land's
     * absorption, decay. Runs on the interval; tests call it directly.
     */
    public void step(ServerLevel level) {
        PollutionData data = PollutionData.get(level);
        AirModel.Params p = PollutionTable.INSTANCE.model();
        List<BlockPos> nests = new ArrayList<>();
        Scan scan = scan(level, nests);
        found.put(level.dimension(), List.copyOf(nests));
        data.addCumulative(AirEvolution.emitted(scan.total()));
        Map<Long, Double> landMemo = new HashMap<>();
        LongToDoubleFunction land = k -> landMemo.computeIfAbsent(k, key -> p.perStep(landRate(level, key)));
        Map<Long, Double> next = AirModel.step(data.air(), scan.total(), land, p);
        for (Catch c : scan.scrubbers())   // by the shares before the step, as the compounds are scrubbed
            c.scrubber().caught(c.perStep() * data.shares(chunk(c.scrubber().getBlockPos())).getOrDefault(Compound.SULPHUR_DIOXIDE, 0.0));
        data.setMix(AirMix.step(data.mix(), scan.emitted(), scan.scrubbed(), land, p));
        Map<Long, Double> rates = this.land.get(level.dimension());   // the field, not the step's land function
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
    public double cropGrowth(Level level, BlockPos pos) {
        return PollutionTable.INSTANCE.effects().cropGrowth(compoundAt(level, pos, Compound.SOOT)); // soot shades and coats leaves (#2639)
    }

    /**
     * How much of one compound the air at {@code pos} holds (#2639): the chunk's air times that compound's share. Air
     * kept before compounds were (no mix) reads as the fallback mix.
     */
    public double compoundAt(Level level, BlockPos pos, Compound c) {
        if (!(level instanceof ServerLevel sl)) return 0;
        PollutionData data = PollutionData.get(sl);
        long at = chunk(pos);
        double total = data.at(at);
        if (total <= 0) return 0;
        Map<Compound, Double> shares = data.shares(at);
        double share = shares.isEmpty() ? AirMixes.INSTANCE.fallback().shares().getOrDefault(c, 0.0) : shares.getOrDefault(c, 0.0);
        return total * share;
    }

    /**
     * Takes up to {@code amount} of one compound out of the air at {@code pos} (#3120), the rest of the air untouched.
     * Returns what was taken; nothing where the chunk has no record of that compound.
     */
    public double take(Level level, BlockPos pos, Compound c, double amount) {
        return level instanceof ServerLevel sl ? PollutionData.get(sl).take(chunk(pos), c, amount) : 0;
    }

    @Override
    public void addAir(Level level, BlockPos pos, double amount) {
        addAir(level, pos, amount, AirMixes.INSTANCE.fallback());
    }

    /** Adds air of a known makeup at {@code pos} now (negative scrubs by shares), counted into the cumulative total. */
    public void addAir(Level level, BlockPos pos, double amount, Mix makeup) {
        if (!(level instanceof ServerLevel sl)) return;
        PollutionData data = PollutionData.get(sl);
        data.add(chunk(pos), amount, makeup);
        data.addCumulative(amount);
    }

    /**
     * A gas let into the open at {@code pos} (#954: an open pipe's end, a dumped tank): its air per bucket, of its
     * vented makeup ({@link GasAir#vented}), joins the region's air now and the cumulative total. A fluid that isn't a
     * gas, or a clean one (hydrogen, the noble gases), adds nothing. Returns the air added.
     */
    public double vent(Level level, BlockPos pos, FluidStack gas) {
        if (!(level instanceof ServerLevel) || gas.isEmpty() || !GasAir.INSTANCE.gas(gas.getFluid())) return 0;
        GasAir.Release r = GasAir.INSTANCE.vented(gas);
        if (r.air() <= 0) return 0;
        addAir(level, pos, r.air(), r.mix());
        return r.air();
    }

    /**
     * Moves up to {@code amount} of air from {@code src}'s chunk in {@code from} to {@code dst}'s chunk in {@code to}
     * (a factory venting its room, #2640), keeping its makeup: the source's shares go with it (air with none on record
     * goes as the default mix). Nothing new is emitted, so the cumulative total doesn't move. Returns the air moved.
     */
    public double move(Level from, BlockPos src, Level to, BlockPos dst, double amount) {
        if (!(from instanceof ServerLevel a) || !(to instanceof ServerLevel b) || amount <= 0) return 0;
        PollutionData in = PollutionData.get(a);
        long at = chunk(src);
        double moved = Math.min(amount, in.at(at));
        if (moved <= 0) return 0;
        Map<Compound, Double> shares = in.shares(at);
        Mix makeup = shares.isEmpty() ? AirMixes.INSTANCE.fallback() : Mix.of(shares);
        in.add(at, -moved);
        PollutionData.get(b).add(chunk(dst), moved, makeup);
        return moved;
    }

    /** Each compound's share of the air in {@code pos}'s chunk (#977); empty where it has none on record. */
    public Map<Compound, Double> shares(Level level, BlockPos pos) {
        return level instanceof ServerLevel sl ? PollutionData.get(sl).shares(chunk(pos)) : Map.of();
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
                PollutionTable.Row row = PollutionTable.INSTANCE.rowFor(be);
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
