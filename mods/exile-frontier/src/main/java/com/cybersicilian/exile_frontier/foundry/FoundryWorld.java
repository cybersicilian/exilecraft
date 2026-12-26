package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.world.DropFreeBuild;
import com.cybersicilian.exile_core.world.prep.WorldPrep;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.Sleepers;
import java.util.Comparator;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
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
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Builds the Sunken Foundry the first time a world starts, makes its Wake Hall the world spawn, and seats its
 * two captives; then builds the landing in the layer below ({@link Below}) once its chunks have generated in the
 * background. A world whose landing is in another layer (the Nether, before #1573) gets a new one the same way, so
 * its Descent is re-pointed on start. On a dedicated server the Foundry waits for its own chunks the same way, so
 * neither build runs into the watchdog (#833).
 */
public final class FoundryWorld {
    private FoundryWorld() {
    }

    /** Holds the landing's chunks loaded while they generate in the background; dropped once it's built. */
    private static final TicketType<ChunkPos> LANDING_TICKET =
            TicketType.create("exile_frontier_landing", Comparator.comparingLong(ChunkPos::toLong));
    private static final int LANDING_HALF = 4;
    /** Holds the Foundry's chunks loaded while they generate in the background, on a dedicated server's first start. */
    private static final TicketType<ChunkPos> FOUNDRY_TICKET =
            TicketType.create("exile_frontier_foundry", Comparator.comparingLong(ChunkPos::toLong));
    /** Chunks out from the centre the build writes into: the labyrinth's stone block, the Wake Hall, its grove and lodge. */
    private static final int FOUNDRY_CHUNKS = (Math.max(Math.max(FoundryLabyrinth.SPAN, WakeLibrary.SOUTH + WakeGrove.REACH),
            WakeLodge.EAST + 3 + WakeGround.REACH) >> 4) + 1;   // the lodge's graded ground reaches furthest east
    /**
     * Chunks out from the centre generated before the build: one ring past those it writes into. A chunk's features
     * spill into its neighbours, placed by the land as that chunk's own generation saw it; a ring left undecorated
     * beside the build later laid its crops and flowers at the old ground's height over the cuttings, hanging in the air
     * (Ian, 2026-12-10). With every neighbour of a written chunk decorated first, nothing generates into them after.
     */
    private static final int LOADED_CHUNKS = FOUNDRY_CHUNKS + 1;
    private static final ChunkPos CENTRE = new ChunkPos(0, 0);
    /** Building it, as a stage of making the world: its chunks counted, then the build. */
    private static final WorldPrep.Stage STAGE = WorldPrep.declare("exile_frontier:foundry", 60, 10, "Building the Sunken Foundry");
    /** True while the Foundry's ticket is held and it waits to be built; main thread only. */
    private static boolean pendingFoundry;
    /** The landing's centre chunk while its ticket is held, and the layer it's held in; main thread only. */
    @Nullable
    private static ChunkPos pendingLanding;
    @Nullable
    private static ResourceKey<Level> pendingLayer;

    /**
     * A new world starts at the Foundry, whose Wake Hall becomes the spawn once it's built. Vanilla would hunt for a
     * spawn by climate and then prepare the spawn area there, chunks nobody may ever visit; here the spawn area is the
     * Foundry's own ground, so the build finds a good part of it ready.
     */
    @SubscribeEvent
    public static void createSpawn(LevelEvent.CreateSpawnPosition event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            event.getSettings().setSpawn(new BlockPos(0, level.getChunkSource().getGenerator().getSeaLevel() + 1, 0), 180.0F);
            event.setCanceled(true);
        }
    }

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
                server.overworld().getChunkSource().addRegionTicket(FOUNDRY_TICKET, CENTRE, LOADED_CHUNKS, CENTRE);
            } else {
                // Single player and the GameTest server have no watchdog, and their first player or test wants it.
                STAGE.begin(foundryChunks());
                loadFoundryChunks(server.overworld());
                buildFoundry(server, town);
                server.overworld().getChunkSource().removeRegionTicket(FOUNDRY_TICKET, CENTRE, LOADED_CHUNKS, CENTRE);
                STAGE.end();
            }
        }
        WakeDevices.retrofit(server, town); // a hall built before the Specimen Glass and the Reckoning Board
        ColdRoom.retrofit(server, town); // a Foundry built before the Cold Room (#3221)
        prepareLanding(server, town);
    }

    private static void buildPendingFoundry(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        if (!allLoaded(overworld, -LOADED_CHUNKS, LOADED_CHUNKS, -LOADED_CHUNKS, LOADED_CHUNKS)) {
            return;
        }
        FoundryData town = FoundryData.get(server);
        if (!town.foundryBuilt()) {
            buildFoundry(server, town);
            CryoData cryo = CryoData.get(server);
            for (ServerPlayer player : overworld.players()) {
                if (!player.isSpectator() && cryo.iteration(Characters.id(player)) == 0 && !Sleepers.awaitingCreation(player)) {
                    CryoWake.wake(player); // logged in before there was a pod to wake in
                }
            }
        }
        overworld.getChunkSource().removeRegionTicket(FOUNDRY_TICKET, CENTRE, LOADED_CHUNKS, CENTRE);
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

    private static int foundryChunks() {
        int side = 2 * LOADED_CHUNKS + 1;
        return side * side;
    }

    /**
     * Loads every chunk the build writes into, together: a region ticket puts them all in the queue, so their noise
     * fills side by side on the worker threads while this waits on each in turn (asked one at a time, as the build
     * reached them, they generated one after another: 30 s of a new world's start). Counts them off for the screen.
     */
    private static void loadFoundryChunks(ServerLevel overworld) {
        STAGE.detail(Component.literal("Raising the ground round the Wake Hall"));
        overworld.getChunkSource().addRegionTicket(FOUNDRY_TICKET, CENTRE, LOADED_CHUNKS, CENTRE);
        int n = 0;
        int total = foundryChunks();
        for (int cx = -LOADED_CHUNKS; cx <= LOADED_CHUNKS; cx++) {
            for (int cz = -LOADED_CHUNKS; cz <= LOADED_CHUNKS; cz++) {
                overworld.getChunk(cx, cz);
                STAGE.progress(++n, total);
            }
        }
        STAGE.detail(Component.literal("Carving the labyrinth and the Wake Hall"));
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
        town.recordLodge(layout.spawn().getY() - 1); // the lodge shares the hall's floor
        CryoData.get(server).recordPods(layout.pods());
        WakeDevices.built(town);
        ColdRoom.built(town);
        // The Wake Hall is where the world starts and where you come back to without a bed.
        overworld.setDefaultSpawnPos(layout.spawn(), 180.0F);
        overworld.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(0, server);
        seat(overworld, BoundCaptives.ARCHIVIST, layout.archivist());
        seat(overworld, BoundCaptives.MECHANIST, layout.mechanist());
        DropFreeBuild.run(overworld, () -> {
            BlockPos door = new BlockPos(0, layout.spawn().getY(), WakeLibrary.SOUTH);
            WakeGrove.ensure(overworld, door);
            WakeRoad.lay(overworld, layout.spawn().getY() - 1); // the cart road down from the door, and its ruins
            WakeStair.ensure(overworld, layout.spawn().getY() - 1, layout.keeper().getY() - 1); // out past the grove
            EinharsGrove.build(overworld, BlockPos.ZERO); // the oak, the lodge, the hearth and the name stone
            WakeGrove.Survey left = WakeGrove.afterBuilding(overworld, door);
            if (left.grass() < WakeGrove.MIN_GRASS) {
                ExileFrontier.LOG.warn("Wake Hall after construction: only {} fibre plants off the road", left.grass());
            }
        });
        ExileFrontier.LOG.info("Built the Sunken Foundry in {} ms", Util.getMillis() - started);
    }

    /**
     * Builds the landing ahead of the first trip down without stalling the server (#424). Asking for the chunks on
     * the main thread, even through {@code getChunkFuture}, blocks until they're generated, and the pack's lower
     * layers take longer than the watchdog allows. So a region ticket loads them in the background while the server
     * ticks, and {@link #serverTick} builds the landing once all of them are loaded. If someone reaches the Descent
     * first, DescentGateBlock still builds it on the spot. A landing recorded in another layer counts as none.
     */
    private static void prepareLanding(MinecraftServer server, FoundryData town) {
        ServerLevel below = Below.level(server);
        if (below == null || town.landingIn(below.dimension()) != null) {
            return;
        }
        pendingLanding = new ChunkPos(Below.LANDING);
        pendingLayer = below.dimension();
        below.getChunkSource().addRegionTicket(LANDING_TICKET, pendingLanding, 1, pendingLanding);
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (pendingFoundry) {
            buildPendingFoundry(server);
        }
        ChunkPos centre = pendingLanding;
        ResourceKey<Level> layer = pendingLayer;
        if (centre == null || layer == null) {
            return;
        }
        ServerLevel below = server.getLevel(layer);
        if (below == null) {
            pendingLanding = null;
            pendingLayer = null;
            return;
        }
        BlockPos at = Below.LANDING;
        if (!allLoaded(below, (at.getX() - LANDING_HALF) >> 4, (at.getX() + LANDING_HALF) >> 4,
                (at.getZ() - LANDING_HALF) >> 4, (at.getZ() + LANDING_HALF) >> 4)) {
            return;
        }
        FoundryData town = FoundryData.get(server);
        if (town.landingIn(layer) == null) {
            town.recordLanding(layer, FoundryBuilder.buildLanding(below, at));
            ExileFrontier.LOG.info("Built the Descent's landing at {} in {}", at, layer.location());
        }
        below.getChunkSource().removeRegionTicket(LANDING_TICKET, centre, 1, centre);
        pendingLanding = null;
        pendingLayer = null;
    }

    @SubscribeEvent
    public static void serverStopped(ServerStoppedEvent event) {
        pendingLanding = null;
        pendingLayer = null;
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
