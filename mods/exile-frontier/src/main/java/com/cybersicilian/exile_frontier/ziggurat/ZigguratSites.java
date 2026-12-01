package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.world.PatchInterior;
import com.cybersicilian.exile_frontier.world.FrontierBiomes;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Finds where a ziggurat stands: when a player stands in the Scintillant Sands and no site is near, the biome map is
 * sampled on a 16-block grid round them, off the main thread (it reads noise only, no chunks), and the patch's
 * deepest point becomes the site if it lies at least 48 blocks from any edge; otherwise the patch is noted as barren.
 * A site then rises as soon as it is recorded, and again after a restart if it was left half-raised.
 */
public final class ZigguratSites {
    static final int STEP = 16, SPAN = 64;
    /** A site needs its patch this deep (in grid cells) round it: 48 blocks, room for the plinth. */
    static final int MIN_DEPTH = 3;
    /** Sites stand at least this far apart, and a player this close to one doesn't search again. */
    static final int SPACING = 512;
    /** A barren patch's heart this close stops a new search. */
    static final int BARREN_NEAR = 192;
    private static final Set<Long> SEARCHING = ConcurrentHashMap.newKeySet();

    private ZigguratSites() {
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || (player.tickCount + player.getId()) % 100 != 0
                || player.level().dimension() != Level.OVERWORLD || player.isSpectator()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos at = player.blockPosition();
        if (!level.getBiome(at).is(FrontierBiomes.SCINTILLANT_SANDS)) {
            return;
        }
        ZigguratData data = ZigguratData.get(level.getServer());
        Optional<Ziggurat> near = data.nearest(at.getX(), at.getZ());
        if (near.isPresent() && dist2(near.get(), at.getX(), at.getZ()) <= (long) SPACING * SPACING) {
            if (!near.get().built && !near.get().razed) {
                ZigguratBuilder.raise(level, near.get());
            }
            return;
        }
        if (data.barrenWithin(at.getX(), at.getZ(), BARREN_NEAR)) {
            return;
        }
        long key = BlockPos.asLong(at.getX() >> 8, 0, at.getZ() >> 8);
        if (!SEARCHING.add(key)) {
            return;
        }
        BiomeSource source = level.getChunkSource().getGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
        int y = Math.max(level.getSeaLevel() + 8, at.getY());
        CompletableFuture.supplyAsync(() -> search(source, sampler, at.getX(), y, at.getZ()), Util.backgroundExecutor())
                .whenCompleteAsync((found, error) -> {
                    SEARCHING.remove(key);
                    if (error == null) {
                        settle(level, at, found);
                    }
                }, level.getServer());
    }

    private static long dist2(Ziggurat zg, int x, int z) {
        long dx = zg.x - x, dz = zg.z - z;
        return dx * dx + dz * dz;
    }

    /** The deepest point of the patch round (x, z), in blocks, with its depth in grid cells. */
    static Optional<PatchInterior.Cell> search(BiomeSource source, Climate.Sampler sampler, int x, int y, int z) {
        int ox = x - SPAN / 2 * STEP, oz = z - SPAN / 2 * STEP;
        boolean[][] in = new boolean[SPAN][SPAN];
        int qy = QuartPos.fromBlock(y);
        for (int i = 0; i < SPAN; i++) {
            for (int j = 0; j < SPAN; j++) {
                int bx = ox + i * STEP + STEP / 2, bz = oz + j * STEP + STEP / 2;
                in[i][j] = source.getNoiseBiome(QuartPos.fromBlock(bx), qy, QuartPos.fromBlock(bz), sampler)
                        .is(FrontierBiomes.SCINTILLANT_SANDS);
            }
        }
        return PatchInterior.find(in, SPAN / 2, SPAN / 2).map(c -> new PatchInterior.Cell(
                ox + c.x() * STEP + STEP / 2, oz + c.z() * STEP + STEP / 2, c.depth()));
    }

    private static void settle(ServerLevel level, BlockPos from, Optional<PatchInterior.Cell> found) {
        ZigguratData data = ZigguratData.get(level.getServer());
        if (found.isEmpty()) {
            data.markBarren(from.getX(), from.getZ());
            return;
        }
        PatchInterior.Cell c = found.get();
        if (c.depth() < MIN_DEPTH) {
            data.markBarren(c.x(), c.z());
            return;
        }
        Optional<Ziggurat> near = data.nearest(c.x(), c.z());
        if (near.isPresent() && dist2(near.get(), c.x(), c.z()) < (long) SPACING * SPACING) {
            return;
        }
        Ziggurat zg = data.add(c.x(), c.z(), level.getSeed() ^ BlockPos.asLong(c.x(), 0, c.z()) * 0x9E3779B97F4A7C15L);
        ZigguratBuilder.raise(level, zg);
    }

    /** Records and raises a ziggurat centred on a column at once (the raise command, GameTests). */
    public static Ziggurat raiseAt(ServerLevel level, int x, int z) {
        ZigguratData data = ZigguratData.get(level.getServer());
        data.forgetOverlapping(x, z);
        Ziggurat zg = data.add(x, z, level.getSeed() ^ BlockPos.asLong(x, 0, z) * 0x9E3779B97F4A7C15L);
        ZigguratBuilder.raise(level, zg);
        return zg;
    }
}
