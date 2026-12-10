package com.cybersicilian.exile_lens;

import com.mojang.datafixers.util.Pair;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Tour steps that fly to the nearest thing of a kind, high up so its chunks generate. Vanilla /locate can't feed a
 * teleport, so these ask the integrated server directly (single player only), and the tour waits while one runs
 * ({@link #seeking}; a far search takes a minute).
 * <ul>
 *   <li>"@biome &lt;id&gt;": the nearest biome of that id within 6,400 blocks (#71).</li>
 *   <li>"@structure &lt;id&gt; [chunks]": the nearest start of that structure that really generates (its own
 *       generation point checked, as /locate does) within {@code chunks} (default 100) chunks; the log line
 *       "Exile Lens: &lt;id&gt; at x z, d blocks" is the check (settlements, #3091).</li>
 * </ul>
 */
final class LensSeek {
    private static volatile boolean seeking;

    private LensSeek() {
    }

    /** Whether a search is running; the tour's countdown waits for it. */
    static boolean seeking() {
        return seeking;
    }

    static void biome(Minecraft mc, String id) {
        ResourceLocation biome = ResourceLocation.parse(id);
        run(mc, "@biome", (level, p) -> {
            Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(h -> h.is(biome), p.blockPosition(), 6400, 32, 64);
            return found == null ? null : found.getFirst();
        }, id, "6400 blocks");
    }

    static void structure(Minecraft mc, String args) {
        String[] parts = args.trim().split("\\s+");
        String id = parts[0];
        int chunks = parts.length > 1 ? Integer.parseInt(parts[1]) : 100;
        run(mc, "@structure", (level, p) -> {
            Optional<Holder.Reference<Structure>> holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                    .getHolder(ResourceKey.create(Registries.STRUCTURE, ResourceLocation.parse(id)));
            if (holder.isEmpty()) {
                ExileLens.LOGGER.warn("Exile Lens: no structure {} is registered", id);
                return null;
            }
            Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator()
                    .findNearestMapStructure(level, HolderSet.direct(holder.get()), p.blockPosition(), chunks, false);
            return found == null ? null : found.getFirst();
        }, id, chunks + " chunks");
    }

    private static void run(Minecraft mc, String verb, BiFunction<ServerLevel, ServerPlayer, BlockPos> find, String id, String reach) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            ExileLens.LOGGER.warn("Exile Lens: {} needs a single player world", verb);
            return;
        }
        UUID uuid = mc.player.getUUID();
        seeking = true;
        server.execute(() -> {
            try {
                ServerPlayer p = server.getPlayerList().getPlayer(uuid);
                if (p == null) return;
                ServerLevel level = p.serverLevel();
                BlockPos pos = find.apply(level, p);
                if (pos == null) {
                    ExileLens.LOGGER.warn("Exile Lens: no {} within {}", id, reach);
                    return;
                }
                int d = (int) Math.round(Math.hypot(pos.getX() - p.getX(), pos.getZ() - p.getZ()));
                ExileLens.LOGGER.info("Exile Lens: {} at {} {}, {} blocks", id, pos.getX(), pos.getZ(), d);
                p.teleportTo(level, pos.getX() + 0.5, 250, pos.getZ() + 0.5, p.getYRot(), p.getXRot());
            } finally {
                seeking = false;
            }
        });
    }
}
