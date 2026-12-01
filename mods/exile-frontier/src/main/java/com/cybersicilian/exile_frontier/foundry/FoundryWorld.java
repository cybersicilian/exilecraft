package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.world.DropFreeBuild;
import java.util.Comparator;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
 * On a dedicated server the Foundry waits for its own chunks the same way, so neither build runs into the
 * watchdog (#833).
 */
public final class FoundryWorld {
    private FoundryWorld() {
    }

    /** Holds the Nether landing's chunks loaded while they generate in the background; dropped once it's built. */
    private static final TicketType<ChunkPos> LANDING_TICKET =
            TicketType.create("exile_frontier_nether_landing", Comparator.comparingLong(ChunkPos::toLong));
    private static final int LANDING_HALF = 4;
    /** Holds the Foundry's chunks loaded while they generate in the background, on a dedicated server's first start. */
    private static final TicketType<ChunkPos> FOUNDRY_TICKET =
            TicketType.create("exile_frontier_foundry", Comparator.comparingLong(ChunkPos::toLong));
    /** Chunks out from the centre the build writes into: the labyrinth's stone block, the Wake Hall and its grove. */
    private static final int FOUNDRY_CHUNKS = (Math.max(FoundryLabyrinth.SPAN, FoundryBuilder.WAKE_R + WakeGrove.REACH) >> 4) + 1;
    private static final ChunkPos CENTRE = new ChunkPos(0, 0);
    /** True while the Foundry's ticket is held and it waits to be built; main thread only. */
    private static boolean pendingFoundry;
    /** The landing's centre chunk while its ticket is held; main thread only. */
    @Nullable
    private static ChunkPos pendingLanding;

    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        FoundryData town = FoundryData.get(server);
        if (!town.foundryBuilt()) {
            if (server.isDedicatedServer()) {
                // Generating some eighty chunks and building in them on this tick, beside every other mod's
                // start-up work, passed the watchdog's 60 s on the full pack (#833). Load them in the background
                // and build on the tick they're all in; a player who logs in first wakes in a pod once it's built.
                pendingFoundry = true;
                server.overworld().getChunkSource().addRegionTicket(FOUNDRY_TICKET, CENTRE, FOUNDRY_CHUNKS, CENTRE);
            } else {
                // Single player and the GameTest server have no watchdog, and their first player or test wants it.
                buildFoundry(server, town);
            }
        }
        WakeDevices.retrofit(server, town); // a hall built before the Specimen Glass and the Reckoning Board
        prepareNetherLanding(server, town);
    }

    private static void buildPendingFoundry(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        if (!allLoaded(overworld, -FOUNDRY_CHUNKS, FOUNDRY_CHUNKS, -FOUNDRY_CHUNKS, FOUNDRY_CHUNKS)) {
            return;
        }
        FoundryData town = FoundryData.get(server);
        if (!town.foundryBuilt()) {
            buildFoundry(server, town);
            CryoData cryo = CryoData.get(server);
            for (ServerPlayer player : overworld.players()) {
                if (!player.isSpectator() && cryo.iteration(player.getUUID()) == 0) {
                    CryoWake.wake(player); // logged in before there was a pod to wake in
                }
            }
        }
        overworld.getChunkSource().removeRegionTicket(FOUNDRY_TICKET, CENTRE, FOUNDRY_CHUNKS, CENTRE);
        pendingFoundry = false;
    }

    /** Whether every chunk from (minX, minZ) to (maxX, maxZ), inclusive, is loaded and full. */
    private static boolean allLoaded(ServerLevel level, int minX, int maxX, int minZ, int maxZ) {
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void buildFoundry(MinecraftServer server, FoundryData town) {
        ServerLevel overworld = server.overworld();
        long started = Util.getMillis();
        ExileFrontier.LOG.info("Building the Sunken Foundry at the world's center");
        overworld.getChunk(0, 0); // make sure the center is generated before reading its height
        // Carving the hall and its grove breaks the plants around them; none of that may litter the spawn.
        FoundryBuilder.Layout layout = DropFreeBuild.run(overworld, () -> new FoundryBuilder(overworld).build());
        town.recordFoundry(layout.keeper(), layout.descent());
        town.recordSeals(layout.seals(), layout.top(), layout.bottom());
        CryoData.get(server).recordPods(layout.pods());
        WakeDevices.built(town);
        // The Wake Hall is where the world starts and where you come back to without a bed.
        overworld.setDefaultSpawnPos(layout.spawn(), 180.0F);
        overworld.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(0, server);
        seat(overworld, BoundCaptives.ARCHIVIST, layout.archivist());
        seat(overworld, BoundCaptives.MECHANIST, layout.mechanist());
        DropFreeBuild.run(overworld,
                () -> WakeGrove.ensure(overworld, new BlockPos(0, layout.spawn().getY(), FoundryBuilder.WAKE_R)));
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
        MinecraftServer server = event.getServer();
        if (pendingFoundry) {
            buildPendingFoundry(server);
        }
        ChunkPos centre = pendingLanding;
        if (centre == null) {
            return;
        }
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (nether == null) {
            pendingLanding = null;
            return;
        }
        BlockPos at = DescentGateBlock.LANDING;
        if (!allLoaded(nether, (at.getX() - LANDING_HALF) >> 4, (at.getX() + LANDING_HALF) >> 4,
                (at.getZ() - LANDING_HALF) >> 4, (at.getZ() + LANDING_HALF) >> 4)) {
            return;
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
        pendingFoundry = false;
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
