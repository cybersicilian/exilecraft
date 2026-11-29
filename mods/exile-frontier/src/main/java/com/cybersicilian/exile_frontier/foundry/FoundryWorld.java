package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Builds the Sunken Foundry the first time a world starts, makes its Wake Hall the world spawn, and seats its
 * two captives.
 */
public final class FoundryWorld {
    private FoundryWorld() {
    }

    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        ServerLevel overworld = event.getServer().overworld();
        FoundryData town = FoundryData.get(event.getServer());
        if (town.foundryBuilt()) {
            return;
        }
        ExileFrontier.LOG.info("Building the Sunken Foundry at the world's center");
        overworld.getChunk(0, 0); // make sure the center is generated before reading its height
        FoundryBuilder.Layout layout = new FoundryBuilder(overworld).build();
        town.recordFoundry(layout.keeper(), layout.descent());
        town.recordSeals(layout.seals(), layout.top(), layout.bottom());
        CryoData.get(event.getServer()).recordPods(layout.pods());
        // The Wake Hall is where the world starts and where you come back to without a bed.
        overworld.setDefaultSpawnPos(layout.spawn(), 180.0F);
        overworld.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(0, event.getServer());
        seat(overworld, BoundCaptives.ARCHIVIST, layout.archivist());
        seat(overworld, BoundCaptives.MECHANIST, layout.mechanist());
        prepareNetherLanding(event.getServer(), town);
    }

    /**
     * Builds the Nether landing ahead of the first trip down, without stalling the server: its four chunks
     * generate off the main thread first (the pack's Nether takes far longer than the watchdog allows when forced
     * synchronously), and the landing is built on the main thread once they're ready. If someone reaches the
     * Descent first, DescentGateBlock still builds it on the spot.
     */
    private static void prepareNetherLanding(net.minecraft.server.MinecraftServer server, FoundryData town) {
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (nether == null || town.netherLanding() != null) {
            return;
        }
        BlockPos at = DescentGateBlock.LANDING;
        int minX = (at.getX() - 4) >> 4;
        int maxX = (at.getX() + 4) >> 4;
        int minZ = (at.getZ() - 4) >> 4;
        int maxZ = (at.getZ() + 4) >> 4;
        java.util.List<java.util.concurrent.CompletableFuture<?>> chunks = new java.util.ArrayList<>();
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                chunks.add(nether.getChunkSource().getChunkFuture(cx, cz,
                        net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true));
            }
        }
        java.util.concurrent.CompletableFuture.allOf(chunks.toArray(java.util.concurrent.CompletableFuture[]::new))
                .thenRunAsync(() -> {
                    if (town.netherLanding() == null) {
                        town.recordNetherLanding(FoundryBuilder.buildNetherLanding(nether, at));
                        ExileFrontier.LOG.info("Built the Nether landing at {}", at);
                    }
                }, server)
                .exceptionally(error -> {
                    ExileFrontier.LOG.warn("Couldn't prepare the Nether landing ahead of time; the Descent will build it", error);
                    return null;
                });
    }

    private static void seat(ServerLevel level, String rawId, BlockPos at) {
        ResourceLocation id = ResourceLocation.parse(rawId);
        ResidentDefinition def = ResidentDefinitions.get(id);
        if (def == null) {
            ExileFrontier.LOG.warn("No resident definition for {}, so the Foundry has no captive there", id);
            return;
        }
        TownspersonEntity captive = CommonsRegistries.TOWNSPERSON.get().spawn(level, at, MobSpawnType.STRUCTURE);
        if (captive != null) {
            captive.bind(id, def);
            captive.setPersistenceRequired();
        }
    }
}
