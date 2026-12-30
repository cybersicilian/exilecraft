package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.sim.SimContract;
import com.cybersicilian.exile.rules.sim.SpacetimeLink;
import com.cybersicilian.exile.rules.economy.Provisioning;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.sim.SimSetup;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The game's half of the live economy (docs/economy.md § What runs where, #1920, #2127). The economy's database on
 * Maincloud runs every town at full fidelity, near a player or not; a loaded town is its view. Every half minute this
 * sends what players changed in each town since it last read them ({@code econ_sync}), the world's shape when it
 * changed ({@code econ_push}, else the clock alone, {@code econ_beat}), then reads the towns' stores, treasuries and
 * purses back ({@link EconomySync}), and the price level the database stepped at its dawn (#2323). A town read back is the database's to run ({@link Settlement#SIMULATED}): it no
 * longer makes, buys, pays or trades on its own here. If the link fails, every town goes back to running here until it
 * works again. Off the server thread; one round at a time. GameTest servers never link.
 *
 * <p>The database is the server's own world database, {@code exile-<uuid>}, which also holds its worlds' history: Exile
 * Core's {@link SimSetup#target()} names it, and with none named the economy runs here. A world new to it needs the
 * server's key ({@link SimSetup#key()}), shown with {@code admit} once a link is made. The economy speaks as the
 * world's one identity, the realm's ({@link SimSetup#identity()}, #2320), so the database joins the world's realm,
 * economy and factory rows by owner; whoever has the world's save writes that world. Each world keeps
 * {@code <world>/exile/economy-link.json}: {@code live} (true; false stops it), and {@code token}, the economy's own
 * identity from before #2320, whose world moves to the world's identity on the first link ({@code econ_rekey}).
 */
@EventBusSubscriber(modid = ExileCommons.MOD_ID)
public final class EconomyLink {
    /** Ticks between rounds: half a minute. */
    static final int EVERY = 600;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ExecutorService OUT = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "exile-economy-link");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicBoolean BUSY = new AtomicBoolean();
    /** Towns the database runs, and the figures each last took from it (server thread). */
    private static final Set<UUID> RUN = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, EconomySync.Figures> BASE = new HashMap<>();
    /** Towns whose day past the market the database runs too (#2324): needs, bedrooms and migrants (server thread). */
    private static final Set<UUID> DAY = ConcurrentHashMap.newKeySet();
    private static volatile Settings settings;
    private static volatile SpacetimeLink link;
    private static volatile int lastSent;
    private static volatile boolean warned;
    /** Whether this link has caught the world up with the database's clock ({@link #onLink}); reset when it drops. */
    private static volatile boolean caughtUp;
    /** The last round found the link off (not live, or no target): rounds only re-read the setting, building nothing (#2261). */
    private static volatile boolean idle;
    /** Why the database refused this game's contract ({@link SimContract}): the economy runs here until the server stops. */
    private static volatile String refused;

    static {
        Settlement.SIMULATED = s -> RUN.contains(s.id);
        Settlement.DAY_RUN = s -> DAY.contains(s.id);
    }

    /** What {@code economy-link.json} holds. */
    static final class Settings {
        boolean live = true;
        /** The economy's own identity from before #2320; blank once its world has moved to the world's identity. */
        String token = "";
    }

    private static final FinanceAccess.Session custody=new FinanceAccess.Session();

    static FinanceAccess financeAccess() {
        if(custody.hosted()) return FinanceAccess.HOSTED;
        return custody.observe(SimSetup.target().isPresent(),SimSetup.annalEnabled(),SimSetup.annal().isPresent(),BUSY.get());
    }

    static void hostedSelected() {
        custody.observe(true,false,false,false);
    }

    static boolean financeBusy() {
        return SimSetup.annalEnabled() && BUSY.get();
    }

    private EconomyLink() {
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server instanceof GameTestServer) return;
        // Recover ownership promptly on reopen, then use the same cadence as the hosted link.
        if (server.getTickCount() % EVERY != 0 && !(SimSetup.annalEnabled() && (server.getTickCount() == 1
                || RUN.isEmpty() && server.getTickCount() % 100 == 0))) return;
        if (BUSY.get() || refused != null) return;   // last round still out: don't build a snapshot it can't send (#2261)
        if (idle) {
            recheck(server);
            return;
        }
        long day = server.overworld().getDayTime() / 24_000L;
        var data=SettlementData.get(server);
        if(SimSetup.annalEnabled()) day=DawnSchedule.reportDay(day,data.lastDay());
        push(server, EconomyExport.snapshot(server, data, day));
    }

    /** With the link off, only whether it has been switched on since is read, off the server thread. */
    private static void recheck(MinecraftServer server) {
        if (!BUSY.compareAndSet(false, true)) return;
        Path file = server.getWorldPath(LevelResource.ROOT).resolve("exile").resolve("economy-link.json");
        OUT.execute(() -> {
            try {
                idle = !settings(file).live || SimSetup.target().isEmpty();
            } catch (IOException | RuntimeException ex) {
                idle = true;
            } finally {
                BUSY.set(false);
            }
        });
    }

    /** Bind this world before any player can sign or a town can close.
     * An empty target after restart is not a transfer of ownership. */
    @SubscribeEvent
    static void onStarting(ServerStartingEvent e) {
        var server=e.getServer();
        custody.restore(SimSetup.savedSource(server),SettlementData.get(server).annalCheckpoint);
        if(custody.hosted()) return;
        // Before #2320 a separate economy identity could be the only mark
        // of a hosted world. Never initialise or rewrite settings to check it.
        var path=server.getWorldPath(LevelResource.ROOT).resolve("exile").resolve("economy-link.json");
        if(legacyHosted(path)) hostedSelected();
    }

    static boolean legacyHosted(Path path) {
        try(InputStream input=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes=input.readNBytes(65537);
            if(bytes.length>65536) return true;
            var old=GSON.fromJson(new String(bytes,StandardCharsets.UTF_8),Settings.class);
            return old==null || old.token!=null && !old.token.isBlank();
        } catch(NoSuchFileException missing) {
            return false;
        } catch(IOException | RuntimeException uncertain) {
            // No token, file contents or path in a log, even on parse errors.
            return true;
        }
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent e) {
        custody.stopped();
        if (SimSetup.annalEnabled()) BUSY.set(false);
        SpacetimeLink l = link;
        link = null;
        settings = null;
        lastSent = 0;
        idle = false;
        refused = null;
        caughtUp = false;
        RUN.clear();
        DAY.clear();
        BASE.clear();
        Caravans.clear();
        if (l != null) l.close();
    }

    /** One round (server thread): deltas and the snapshot go up, the towns' figures come back. */
    static void push(MinecraftServer server, JsonObject snapshot) {
        if (server instanceof GameTestServer || !BUSY.compareAndSet(false, true)) return;
        long now=server.overworld().getDayTime();
        long time=SimSetup.annalEnabled()?DawnSchedule.checkpointTime(now,snapshot.get("day").getAsLong()):now;
        snapshot.addProperty("time", time);
        SettlementData data = SettlementData.get(server);
        Map<UUID, EconomySync.Figures> captured = new HashMap<>();
        data.towns().forEach(t -> captured.put(t.settlement.id, EconomySync.Figures.of(t.settlement)));
        if (SimSetup.annalEnabled()) {
            localRound(server, data, snapshot, captured);
            return;
        }
        SimSetup.Target at = SimSetup.target().orElse(null);
        if (at != null) hostedSelected();
        String deltas = EconomySync.deltas(captured, BASE).toString();
        String name = server.getWorldData().getLevelName();
        Path file = server.getWorldPath(LevelResource.ROOT).resolve("exile").resolve("economy-link.json");
        OUT.execute(() -> {
            try {
                Settings s = settings(file);
                if (!s.live || at == null || refused != null) {
                    idle = true;
                    server.execute(() -> standDown(server));
                    return;
                }
                idle = false;
                // The snapshot is this round's own: shaped, hashed and written out here, off the server thread.
                JsonObject shape = snapshot.deepCopy();
                shape.remove("time");
                int hash = shape.toString().hashCode();
                String json = snapshot.toString();
                SpacetimeLink l = link(at, s, file, name);
                if (!caughtUp) onLink(server, l, key(l.token(), name));
                if (!deltas.equals("{}")) l.call("econ_sync", List.of(name, deltas));
                String refused = hash != lastSent ? l.call("econ_push", List.of(name, json)).refusal()
                        : l.call("econ_beat", List.of(name, time)).refusal();
                if (!refused.isEmpty()) throw new IOException(refused);
                lastSent = hash;
                Caravans.send(l, name);   // cargo lost on the road (#2212)
                Read sim = read(l, key(l.token(), name), time);
                server.execute(() -> take(server, data, sim, captured));
                warned = false;
            } catch (IOException | RuntimeException ex) {
                if (!warned) ExileCommons.LOG.warn("Economy link: could not reach the economy's database: {}", ex.getMessage());
                warned = true;
                lastSent = 0;
                server.execute(() -> standDown(server));
            } finally {
                BUSY.set(false);
            }
        });
    }

    // A full capture includes local player trades. Replace the export's rounded stock with
    // exact quantities, including tiny balances left out of the viewer.
    private static void localRound(MinecraftServer server, SettlementData data, JsonObject snapshot,
                                   Map<UUID, EconomySync.Figures> captured) {
        var wire = SimSetup.annal().orElse(null);
        if (wire == null || captured.isEmpty()) {
            BUSY.set(false);
            return;
        }
        long previous = data.annalCheckpoint;
        OUT.execute(() -> {
            try {
                for (var element : snapshot.getAsJsonArray("towns")) {
                    var town = element.getAsJsonObject();
                    var stock = new HashMap<>(captured.get(UUID.fromString(town.get("id").getAsString())).stock());
                    var market = town.getAsJsonArray("market");
                    for (var entry : market) {
                        var m = entry.getAsJsonObject();
                        Double amount = stock.remove(m.get("good").getAsString());
                        m.addProperty("stock", amount == null ? 0.0 : amount);
                    }
                    stock.forEach((id, amount) -> {
                        JsonObject m = new JsonObject();
                        m.addProperty("good", id);
                        m.addProperty("stock", amount);
                        market.add(m);
                    });
                }
                var result = wire.towns(previous, snapshot.toString());
                var figures = EconomySync.read(rows(result, "towns"), rows(result, "markets"), rows(result, "people"));
                long time = EconomySync.num(result.get("time")).longValue();
                long next = EconomySync.num(result.get("checkpoint")).longValue();
                double level = EconomySync.num(result.get("level")).doubleValue();
                if (next <= previous || time < 0 || !figures.keySet().equals(captured.keySet())) {
                    throw new IllegalStateException("Annal returned a stale checkpoint or a different town register");
                }
                var passages = FreightView.read(result.get("crossings"), time, captured.keySet());
                var production = HarvestReceipts.production(result.get("production"), time, captured.keySet());
                server.execute(() -> {
                    if (SimSetup.annal().orElse(null) != wire) return;
                    try {
                        if (!currentRound(financeAccess(), data.annalCheckpoint, previous, next)) return;
                        take(server, data, new Read(figures, List.of(), level, Map.of(), time / 24000, Map.of(), List.of()), captured);
                        production.forEach((id, made) -> data.town(id).ifPresent(t ->
                                t.finance.harvests.receive(t.finance.day, time / 24_000 - 1, made)));
                        data.annalCheckpoint = next;
                        FreightView.applied(data, passages);
                        ExileCommons.LOG.debug("Annal economy at {} ticks, {} towns, checkpoint {} -> {}",
                                time, figures.size(), previous, next);
                    } finally {
                        BUSY.set(false);
                    }
                });
            } catch (RuntimeException ex) {
                if (SimSetup.annal().orElse(null) != wire) return;
                ExileCommons.LOG.error("Annal economy round failed at checkpoint {}", previous, ex);
                BUSY.set(false);
            }
        });
    }

    static boolean currentRound(FinanceAccess access, long saved, long previous, long next) {
        return access == FinanceAccess.CHECKPOINT && saved == previous && next > previous;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> rows(Map<String, Object> response, String name) {
        return (List<Map<String, Object>>) response.get(name);
    }

    /**
     * The one catch-up when a link comes up (#2364, #2196): the database ran the world's towns and clock while the
     * server was off, so the overworld's day moves forward to the database's time, never back, as one skip: the day
     * ledger takes it as a single step, not a day at a time (the database already lived those days), and so do the
     * season clock and the calendar ({@link WorldCalendar#skipped}), so the season outside matches the database's.
     * Markets, treasuries and purses then come down with the round's own read ({@link #take}), before any day runs
     * here. Off the server thread; the world is changed on it.
     */
    private static void onLink(MinecraftServer server, SpacetimeLink l, String key) throws IOException {
        Map<String, Object> w = world(l, key);
        long db = w == null ? 0 : EconomySync.num(w.get("time")).longValue();
        server.execute(() -> {
            var overworld = server.overworld();
            long now = overworld.getDayTime(), t = CatchUp.dayTime(now, db);
            if (t > now) {
                overworld.setDayTime(t);
                SettlementData.get(server).setLastDay(t / 24_000L);
                WorldCalendar.skipped(server, now, t);   // the season clock and the calendar take the same jump
                ExileCommons.LOG.info("Economy link: the world caught up {} ticks with the economy's database", t - now);
            }
        });
        caughtUp = true;
    }

    /**
     * Buries the database's dead, then sets each town to its figures, and its people's day as the database lived it
     * (server thread).
     */
    private static void take(MinecraftServer server, SettlementData data, Read sim, Map<UUID, EconomySync.Figures> captured) {
        bury(server, data, sim.gone());
        moved(server, data, sim.moved());
        if (sim.level() > 0 && Double.isFinite(sim.level())) {
            data.economy().fromDatabase(sim.level());   // the database's dawn stepped it (#2323)
            Market.setPriceLevel(sim.level());
        }
        sim.figures().forEach((id, figures) -> data.town(id).ifPresent(t -> {
            EconomySync.Figures was = captured.get(id);
            if (was != null) {
                var materials = t.shelves.beforeWork(t.settlement.market.stockView(), DailyTick.goods.workshops()::uses);
                EconomySync.apply(t.settlement, figures, was);
                t.shelves.afterWork(materials, t.settlement.market.stockView());
            }
            met(t.settlement, figures, sim.day());
            BASE.put(id, figures);
            RUN.add(id);
            if (EconomySync.settle(t.settlement, sim.days())) DAY.add(id);   // its dawn settled their needs (#2324)
            else DAY.remove(id);
        }));
        grown(data, sim.links());
        data.setDirty();
    }

    /**
     * How far the database's builders have got on each link between two towns it runs (#2326): the kind finished, the
     * kind under way and the blocks of it laid, which {@link RoadWorks} paves. A better kind the game has (a road a
     * player charted since the push) stands until the next push carries it up.
     */
    private static void grown(SettlementData data, Map<String, Grown> links) {
        for (Transport.Link link : data.links()) {
            Grown g = links.get(TownLinks.key(link.a, link.b));
            if (g == null || !RUN.contains(link.a) || !RUN.contains(link.b) || g.built().ordinal() < link.built.ordinal()) {
                continue;
            }
            link.built = g.built();
            link.building = g.building();
            link.laid = g.laid();
        }
    }

    /** A link as the database grew it. */
    private record Grown(Transport.Kind built, Transport.Kind building, double laid) {
    }

    /** The database's links by {@link TownLinks#key}; one of a kind this game doesn't know is left out. */
    private static Map<String, Grown> grown(List<Map<String, Object>> roads) {
        Map<String, Grown> out = new HashMap<>();
        Transport.Kind[] kinds = Transport.Kind.values();
        for (Map<String, Object> r : roads) {
            Object built = r.get("kind"), building = r.get("building"), laid = r.get("laid");
            if (built == null || building == null || laid == null) continue;   // a module from before #2326
            Transport.Kind k = null;
            for (Transport.Kind x : kinds) if (x.name().equalsIgnoreCase(String.valueOf(built))) k = x;
            int under = EconomySync.num(building).intValue();
            if (k == null) continue;
            out.put(TownLinks.key(EconomySync.id(r.get("a")), EconomySync.id(r.get("b"))),
                    new Grown(k, under >= 0 && under < kinds.length ? kinds[under] : null, EconomySync.num(laid).doubleValue()));
        }
        return out;
    }

    /**
     * The dead of a season off-screen (#2321: a siege, a beast raid, a flood): off their town's ledger, heard by everyone
     * who listens (Legends records and grieves), and a body of theirs that stands in a loaded world is gone. Once each:
     * the next push leaves them out, and the database forgets them.
     */
    private static void bury(MinecraftServer server, SettlementData data, List<EconomySync.Gone> gone) {
        for (EconomySync.Gone g : gone) {
            data.town(g.town()).ifPresent(t -> t.settlement.remove(g.person()).ifPresent(p -> {
                TownEvents.died(t.settlement, p, g.how());
                for (ServerLevel level : server.getAllLevels()) {
                    Entity body = level.getEntity(g.person());
                    if (body != null) body.discard();
                }
            }));
        }
    }

    /**
     * The database's dawn moved someone to a happier town with no body loaded (#2324): their ledger entry follows now,
     * told as a setting out and a leaving, and their body walks after it when it is next awake
     * ({@code TownspersonEntity.followLedger}). Once each: the next push has them in the new town, and the database
     * forgets the move.
     */
    private static void moved(MinecraftServer server, SettlementData data, List<EconomySync.Moved> moved) {
        for (EconomySync.Moved m : moved) {
            SettlementData.Town to = data.town(m.to()).orElse(null);
            if (to == null || to.settlement.person(m.person()).isPresent()) continue;
            for (SettlementData.Town from : data.towns()) {
                var person = from.settlement.person(m.person());
                if (person.isEmpty()) continue;
                DailyTick.level(server, from.dimension).ifPresent(l -> TownTongues.ensurePerson(l, from, person.get()));
                TownEvents.setsOut(from.settlement, person.get(), to.settlement);
                EconomySync.move(from.settlement, to.settlement, m.person())
                        .ifPresent(p -> TownEvents.left(from.settlement, p, "migrated"));
                break;
            }
        }
    }

    /**
     * Each person's day in the database moves their mood here, and the town's fed share is the database's (#2208); what
     * its last full day met of each good is the town's last day here, with its shortage streaks (#2862).
     */
    private static void met(Settlement s, EconomySync.Figures figures, long day) {
        Map<UUID, EconomySync.Met> met = figures.met();
        if (met.isEmpty()) {
            TownWants.fromSim(s, Map.of(), figures.goods(), day);
            return;
        }
        Map<UUID, Provisioning.Content> content = new HashMap<>();
        double fed = 0;
        for (var e : met.entrySet()) {
            EconomySync.Met m = e.getValue();
            content.put(e.getKey(), new Provisioning.Content(m.needs(), Math.max(0, m.wants()), m.wants() >= 0));
            fed += m.fed();
        }
        TownWants.fromSim(s, content, figures.goods(), day);
        s.simFed = fed / met.size();
    }

    /** Every town runs here again, and the price level steps here again; the next link catches up afresh. */
    private static void standDown(MinecraftServer server) {
        RUN.clear();
        DAY.clear();
        BASE.clear();
        caughtUp = false;
        SettlementData.get(server).economy().release();
    }

    /**
     * What a round reads back: each town's figures, the database's dead (#2321), its price level (0: none, #2323), its
     * links' growth (#2326), and its day, which a town's shortage streaks count (#2862).
     */
    private record Read(Map<UUID, EconomySync.Figures> figures, List<EconomySync.Gone> gone, double level,
                        Map<String, Grown> links, long day, Map<UUID, EconomySync.Day> days, List<EconomySync.Moved> moved) {
    }

    /** The towns' figures, the dead, and the caravans on the move with their times on the game's clock ({@code time} sent). */
    private static Read read(SpacetimeLink l, String key, long time) throws IOException {
        Map<String, Object> world = world(l, key);
        if (world == null) return new Read(Map.of(), List.of(), 0, Map.of(), 0, Map.of(), List.of());
        Object w = world.get("id");
        String mine = " WHERE world = " + (w instanceof Number n ? n.longValue() : w);
        Caravans.read(l.rows("econ_caravan" + mine), EconomySync.num(world.get("time")).longValue() - time);
        List<Map<String, Object>> people = l.rows("econ_person" + mine);
        Map<UUID, EconomySync.Figures> figures =
                EconomySync.read(l.rows("econ_town" + mine), l.rows("econ_market" + mine), people);
        List<EconomySync.Moved> moved;
        try {
            moved = EconomySync.moved(l.rows("econ_move" + mine));
        } catch (IOException e) {
            moved = List.of();   // a module from before #2324 has no econ_move, and moves no one
        }
        List<EconomySync.Gone> gone;
        try {
            gone = EconomySync.gone(l.rows("econ_gone" + mine));
        } catch (IOException e) {
            gone = List.of();   // a module from before #2321 has no econ_gone, and kills no one
        }
        // The database steps the level from the census this game pushes (#2323); a contract-3 module always does.
        Object level = world.get("price_level");
        Object day = world.get("day");
        return new Read(figures, gone, level == null ? 0 : EconomySync.num(level).doubleValue(),
                grown(l.rows("econ_road" + mine)), day == null ? 0 : EconomySync.num(day).longValue(),
                EconomySync.days(people), moved);
    }

    /** The world's {@code econ_world} row, or null before its first push. */
    private static Map<String, Object> world(SpacetimeLink l, String key) throws IOException {
        List<Map<String, Object>> worlds = l.rows("econ_world WHERE key = '" + key.replace("'", "''") + "'");
        return worlds.isEmpty() ? null : worlds.get(0);
    }

    /** The world's key in the database: the identity's hex (from the token's claims) and the world's name. */
    static String key(String token, String name) {
        return hex(token) + ":" + name;
    }

    /** The identity a token stands for, as lower-case hex (from the token's claims). */
    static String hex(String token) {
        String[] parts = token.split("\\.");
        if (parts.length < 2) throw new IllegalStateException("not a SpacetimeDB token");
        String claims = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        JsonObject o = GSON.fromJson(claims, JsonObject.class);
        return o.get("hex_identity").getAsString().toLowerCase(Locale.ROOT);
    }

    private static Settings settings(Path file) throws IOException {
        Settings s = settings;
        if (s != null) return s;
        if (Files.exists(file)) {
            s = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Settings.class);
        }
        if (s == null) s = new Settings();
        save(file, s);
        settings = s;
        return s;
    }

    private static SpacetimeLink link(SimSetup.Target at, Settings s, Path file, String name) throws IOException {
        SpacetimeLink l = link;
        if (l != null) return l;
        String token = SimSetup.identity();
        if (token.isEmpty()) throw new IOException("the world has no identity in its database yet");
        l = new SpacetimeLink(at.url(), at.database(), token);
        Optional<String> no = SimContract.speak(l);   // once a link: a refusal stands the economy down here (#2319)
        if (no.isPresent()) {
            refused = no.get();
            l.close();
            throw new IOException("the database does not serve this game, so the towns run here: " + refused);
        }
        String key = SimSetup.key();
        if (!key.isEmpty()) {
            String gate = l.call("admit", List.of(key)).refusal();
            if (!gate.isEmpty()) throw new IOException("the database refused the server's key: " + gate);
        }
        try {
            rekey(at, s, file, name, token);
        } catch (IOException | RuntimeException e) {
            l.close();
            throw e;
        }
        link = l;
        return l;
    }

    /**
     * Once (#2320): a world pushed under the economy's own identity, from before the world had one identity, moves whole
     * to the world's ({@code econ_rekey}, called as the old identity), its people, stores, caravans and factory lines
     * with it. A database too old to move it forgets it instead, and the next push brings the world in again from the
     * game's figures. One never pushed has nothing to move.
     */
    private static void rekey(SimSetup.Target at, Settings s, Path file, String name, String token) throws IOException {
        if (s.token == null || s.token.isBlank() || s.token.equals(token)) return;
        try (SpacetimeLink old = new SpacetimeLink(at.url(), at.database(), s.token)) {
            if (!old.call("econ_rekey", List.of(name, hex(token))).done()) old.call("econ_forget", List.of(name));
        }
        ExileCommons.LOG.info("Economy link: the world's economy now speaks as the world's identity");
        s.token = "";
        save(file, s);
    }

    private static void save(Path file, Settings s) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, GSON.toJson(s), StandardCharsets.UTF_8);
    }
}
