package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.Comparator;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Builds the Sunken Foundry the first time a world starts, makes its Wake Hall the world spawn, and seats its
 * two captives; then builds the Nether landing below it once its chunks have generated in the background.
 */
public final class FoundryWorld {
    private FoundryWorld() {
    }

    /** Holds the Nether landing's chunks loaded while they generate in the background; dropped once it's built. */
    private static final TicketType<ChunkPos> LANDING_TICKET =
            TicketType.create("exile_frontier_nether_landing", Comparator.comparingLong(ChunkPos::toLong));
    private static final int LANDING_HALF = 4;
    /** The landing's centre chunk while its ticket is held; main thread only. */
    @Nullable
    private static ChunkPos pendingLanding;

    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        FoundryData town = FoundryData.get(server);
        if (!town.foundryBuilt()) {
            buildFoundry(server, town);
        }
        prepareNetherLanding(server, town);
    }

    private static void buildFoundry(MinecraftServer server, FoundryData town) {
        ServerLevel overworld = server.overworld();
        long started = Util.getMillis();
        ExileFrontier.LOG.info("Building the Sunken Foundry at the world's center");
        overworld.getChunk(0, 0); // make sure the center is generated before reading its height
        FoundryBuilder.Layout layout = new FoundryBuilder(overworld).build();
        town.recordFoundry(layout.keeper(), layout.descent());
        town.recordSeals(layout.seals(), layout.top(), layout.bottom());
        CryoData.get(server).recordPods(layout.pods());
        // The Wake Hall is where the world starts and where you come back to without a bed.
        overworld.setDefaultSpawnPos(layout.spawn(), 180.0F);
        overworld.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(0, server);
        seat(overworld, BoundCaptives.ARCHIVIST, layout.archivist());
        seat(overworld, BoundCaptives.MECHANIST, layout.mechanist());
        WakeGrove.ensure(overworld, new BlockPos(0, layout.spawn().getY(), FoundryBuilder.WAKE_R));
        ExileFrontier.LOG.info("Built the Sunken Foundry in {} ms", Util.getMillis() - started);
    }

    /**
     * Builds the Nether landing ahead of the first trip down without stalling the server (#424). Asking for the
     * chunks on the main thread, even through {@code getChunkFuture}, blocks until they're generated, and the pack's
     * Nether takes longer than the watchdog allows. So a region ticket loads them in the background while the server
     * ticks, and {@link #serverTick} builds the landing once all of them are loaded. If someone reaches the Descent
     * first, DescentGateBlock still builds it on the spot.
     */
    private static void prepareNetherLanding(MinecraftServer server, FoundryData town) {
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (nether == null || town.netherLanding() != null) {
            return;
        }
        pendingLanding = new ChunkPos(DescentGateBlock.LANDING);
        nether.getChunkSource().addRegionTicket(LANDING_TICKET, pendingLanding, 1, pendingLanding);
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        ChunkPos centre = pendingLanding;
        if (centre == null) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (nether == null) {
            pendingLanding = null;
            return;
        }
        BlockPos at = DescentGateBlock.LANDING;
        for (int cx = (at.getX() - LANDING_HALF) >> 4; cx <= (at.getX() + LANDING_HALF) >> 4; cx++) {
            for (int cz = (at.getZ() - LANDING_HALF) >> 4; cz <= (at.getZ() + LANDING_HALF) >> 4; cz++) {
                if (nether.getChunkSource().getChunkNow(cx, cz) == null) {
                    return;
                }
            }
        }
        FoundryData town = FoundryData.get(server);
        if (town.netherLanding() == null) {
            town.recordNetherLanding(FoundryBuilder.buildNetherLanding(nether, at));
            ExileFrontier.LOG.info("Built the Nether landing at {}", at);
        }
        nether.getChunkSource().removeRegionTicket(LANDING_TICKET, centre, 1, centre);
        pendingLanding = null;
    }

    @SubscribeEvent
    public static void serverStopped(ServerStoppedEvent event) {
        pendingLanding = null;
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
