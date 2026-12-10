package com.cybersicilian.exile_legends.record;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import com.cybersicilian.exile_legends.world.ChronicleTemplates;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Writes the Founding Record once per world: on the first server start, as soon as Frontier has built the Foundry,
 * the simulation runs on a background thread (it takes milliseconds), then its result is applied on the main thread:
 * the cast and books go into {@link RecordData}, the events into the Chronicle dated in years 1 to 60 of the Fall, and
 * then the Wake itself (docs/calendar.md).
 *
 * <p>Every prehistory entry is placed at the Foundry (where the order's archive was kept); its {@code site} arg names
 * the Record slot it happened at, which {@link RecordData#siteAt} resolves once that slot binds to a real place.
 */
public final class RecordJob {
    private static volatile boolean running;
    private static boolean waitingForFoundry;

    private RecordJob() {}

    private record Done(FoundingRecord.Result record, List<LoreBooks.Book> books) {}

    static void serverStarted(ServerStartedEvent event) {
        tryStart(event.getServer());
    }

    /** Retries once a second while the Foundry is not built yet (Frontier builds it on the same server-start event). */
    static void serverTick(ServerTickEvent.Post event) {
        if (waitingForFoundry && event.getServer().getTickCount() % 20 == 0) tryStart(event.getServer());
    }

    static void serverStopped() {
        waitingForFoundry = false;
    }

    private static void tryStart(MinecraftServer server) {
        RecordData data = RecordData.get(server);
        if (data.written || running) {
            waitingForFoundry = false;
            return;
        }
        if (!FoundryData.get(server).foundryBuilt()) {
            waitingForFoundry = true;
            return;
        }
        waitingForFoundry = false;
        running = true;
        long seed = server.overworld().getSeed();
        Peoples peoples = PeopleNames.peoples();
        Map<String, String> templates = ChronicleTemplates.INSTANCE.templates();
        CompletableFuture.supplyAsync(() -> {
            FoundingRecord.Result r = FoundingRecord.generate(seed, peoples);
            return new Done(r, LoreBooks.write(r, templates));
        }, Util.backgroundExecutor()).whenCompleteAsync((done, error) -> {
            running = false;
            if (error != null) {
                ExileLegends.LOG.error("The Founding Record failed to generate", error);
            } else {
                apply(server, done);
            }
        }, server);
    }

    private static void apply(MinecraftServer server, Done done) {
        RecordData data = RecordData.get(server);
        if (data.written) return;
        data.accept(done.record(), done.books());
        BlockPos keeper = FoundryData.get(server).keeperPos();
        BlockPos foundry = keeper != null ? keeper : new BlockPos(0, server.overworld().getSeaLevel(), 0);
        String overworld = Level.OVERWORLD.location().toString();
        data.bind(FoundingRecord.SiteKind.FOUNDRY, overworld, foundry);
        for (FoundingRecord.Event e : done.record().events()) {
            List<UUID> people = new ArrayList<>();
            for (int id : e.figures()) people.add(done.record().figure(id).uuid(done.record().seed()));
            ChronicleData.recordOn(server, e.day(), e.kind(), overworld, foundry, e.args(), people, e.major());
        }
        // The Chronicle's first line of the players' years: the pods opened on the day this world began.
        ChronicleData.recordOn(server, WorldCalendar.wakeDay(server), "the_wake", overworld,
                server.overworld().getSharedSpawnPos(), Map.of(), List.of(), true);
        ExileLegends.LOG.info("The Founding Record is written: {} figures, {} events, {} books",
                done.record().figures().size(), done.record().events().size(), done.books().size());
        RecordSites.drainPending(server);
        RecordShelves.install(server);
    }
}
