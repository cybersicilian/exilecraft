package com.cybersicilian.exile_core.world.prep;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Vanilla's own steps of making a world as {@link WorldPrep} stages: opening it (data packs, the overworld), choosing a
 * new world's start (vanilla's {@code setInitialSpawn}, which generates whole chunks to find standing room unless a mod
 * names the spawn), the other dimensions, the spawn area (both in {@code mixin.world.PrepareLevelsMixin}) and the start-up work every mod does once the
 * server is up, where the slow ones (the Sunken Foundry, MineTorio's patches) live. Other mods' stages fall between.
 */
public final class PrepLifecycle {
    public static final WorldPrep.Stage OPEN = WorldPrep.declare("exile_core:open", 0, 20, "Opening the world").openEnded();
    public static final WorldPrep.Stage START = WorldPrep.declare("exile_core:start", 15, 5, "Choosing where you start");
    public static final WorldPrep.Stage LAYERS = WorldPrep.declare("exile_core:layers", 20, 12, "Opening the other dimensions").openEnded();
    public static final WorldPrep.Stage SPAWN = WorldPrep.declare("exile_core:spawn", 30, 10, "Preparing the spawn area");
    public static final WorldPrep.Stage WAKING = WorldPrep.declare("exile_core:waking", 50, 20, "Waking the world's systems");

    private PrepLifecycle() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (ServerAboutToStartEvent e) -> {
            WorldPrep.start();
            OPEN.begin();
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PrepLifecycle::onLevelLoad);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (ServerStartedEvent e) -> WAKING.begin());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ServerStartedEvent e) -> WorldPrep.finish());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> WorldPrep.stop());
    }

    /** For the mixin: a new world's overworld is made and looks for its spawn (an old world skips this). */
    public static void startChoosing() {
        START.begin();
    }

    public static void startChosen() {
        START.end();
    }

    /** For the mixin: every level is made; the spawn area is next. */
    public static void spawnStarting(MinecraftServer server) {
        SPAWN.begin();
        WorldPrep.runBeforeSpawn(server);
    }

    public static void spawnReady() {
        SPAWN.end();
    }

    private static void onLevelLoad(LevelEvent.Load event) {
        if (!WorldPrep.running() || !(event.getLevel() instanceof ServerLevel level) || level.dimension() == Level.OVERWORLD) {
            return;
        }
        LAYERS.begin();
        LAYERS.detail(Component.literal(level.dimension().location().toString()));
    }
}
