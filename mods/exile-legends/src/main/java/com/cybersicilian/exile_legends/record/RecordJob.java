package com.cybersicilian.exile_legends.record;

import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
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
 * Writes the Founding Record once per world (#3277): on the first server start, as soon as Frontier has built the
 * Foundry (and after {@code RealmHistory} / {@code RealmSitesShown} have installed the ledger's {@link SiteAccount}s),
 * the Record is built from those ledger accounts on a background thread, then applied on the main thread: the ledger
 * cast, site slots and account-rendered books go into {@link RecordData}, the authored Starfall spine into the
 * Chronicle, and then the Wake itself (docs/calendar.md).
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
        List<SiteAccount> accounts = ExileServices.realmSites().sites().stream()
                .flatMap(p -> p.account().stream()).toList();
        String urun = tongueFile(server);
        CompletableFuture.supplyAsync(() -> {
            FoundingRecord.Result r = FoundingRecord.fromLedger(seed, accounts);
            List<LoreBooks.Book> books = new java.util.ArrayList<>(LoreBooks.write(r));
            LoreBooks.grove(r).ifPresent(books::add);   // the Grove of Einhar's per-world book (#2138)
            LoreBooks.groveTally(r, urun).ifPresent(books::add);   // and its tally of the road, in Urun (#3462)
            return new Done(r, books);
        }, Util.backgroundExecutor()).whenCompleteAsync((done, error) -> {
            running = false;
            if (error != null) {
                ExileLegends.LOG.error("The Founding Record failed to generate", error);
            } else {
                apply(server, done);
            }
        }, server);
    }

    /** The Urun tongue file Exile Core ships, as text; "" when it cannot be read (the tally is then not written). */
    private static String tongueFile(MinecraftServer server) {
        net.minecraft.resources.ResourceLocation at =
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_core", "exile/tongues/urun.json");
        try {
            var file = server.getResourceManager().getResource(at);
            if (file.isEmpty()) return "";
            try (java.io.InputStream in = file.get().open()) {
                return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (java.io.IOException | RuntimeException e) {
            ExileLegends.LOG.warn("The Urun tongue file could not be read; the Grove's tally is not written: {}", e.toString());
            return "";
        }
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
        ExileLegends.LOG.info("The Founding Record is written from the ledger: {} figures, {} sites, {} books",
                done.record().figures().size(), done.record().sites().size(), done.books().size());
        RecordSites.drainPending(server);
        RecordShelves.install(server);
    }
}
