package com.cybersicilian.exile_legends.record;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** The Founding Record (Living world idea 7): the sixty years before the Wake, written once per world. */
public final class RecordInit {
    private RecordInit() {}

    public static void init(IEventBus modBus) {
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((AddReloadListenerEvent e) -> {
            e.addListener(RecordResources.SITES);
        });
        // LOWEST, so Frontier's own server-start listener has built the Foundry first; RecordJob retries if not.
        game.addListener(EventPriority.LOWEST, (ServerStartedEvent e) -> {
            RecordShelves.install(e.getServer());   // this world's books for Exile Core, or none yet
            RecordJob.serverStarted(e);
        });
        game.addListener((ServerTickEvent.Post e) -> {
            RecordJob.serverTick(e);
            RecordSites.serverTick(e);
            RecordShelves.serverTick(e);
        });
        game.addListener((ServerStoppedEvent e) -> {
            RecordJob.serverStopped();
            RecordSites.serverStopped();
            RecordShelves.serverStopped();
        });
        game.addListener((ChunkEvent.Load e) -> RecordSites.chunkLoaded(e));
        game.addListener((RegisterCommandsEvent e) -> RecordCommand.register(e.getDispatcher()));
    }
}
