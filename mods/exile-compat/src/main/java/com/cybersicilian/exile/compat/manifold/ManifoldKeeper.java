package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile.rules.sim.SimContract;
import com.cybersicilian.exile.rules.sim.SpacetimeLink;
import com.cybersicilian.exile_core.sim.SimSetup;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import io.github.stainlessstasis.manifold.factory.LineHandOff;
import io.github.stainlessstasis.manifold.factory.LineHandOff.Handed;
import io.github.stainlessstasis.manifold.factory.LineHandOff.Taken;
import io.github.stainlessstasis.manifold.rules.FactoryBelt;
import io.github.stainlessstasis.manifold.rules.FactoryLine;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import org.slf4j.Logger;

/**
 * Manifold's lines nobody is near, run in the server's SpacetimeDB database (#2216, #1757, docs/spacetime.md
 * § Automation's edge): the {@link LineHandOff.Keeper} that calls {@code factory_hand} and {@code factory_take} in the
 * same world the economy pushes ({@code EconomyLink} in Exile Commons, whose identity's token, in
 * {@code <world>/exile/economy-link.json}, it shares), and reads a taken line's {@code factory_store} rows back.
 * Off the server thread, one call at a time; answers come back on the server thread. Installed while a server with a
 * database runs; GameTest servers keep their lines.
 */
public final class ManifoldKeeper implements LineHandOff.Keeper {
    private static final Gson GSON = new Gson();
    private static final Logger LOG = LogUtils.getLogger();
    private final MinecraftServer server;
    private final SimSetup.Target at;
    private final ExecutorService out = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Exile factory keeper");
        t.setDaemon(true);
        return t;
    });
    private SpacetimeLink link;
    /** Why the database refused this game's contract ({@link SimContract}): every line stays in the game till the server stops. */
    private String refused;

    private ManifoldKeeper(MinecraftServer server, SimSetup.Target at) {
        this.server = server;
        this.at = at;
    }

    /** Installs a keeper for this server if it has a database; call when the server has started. */
    public static void start(MinecraftServer server) {
        if (server instanceof GameTestServer) return;
        SimSetup.target().ifPresent(at -> LineHandOff.setKeeper(new ManifoldKeeper(server, at)));
    }

    public static void stop() {
        LineHandOff.setKeeper(null);
    }

    private String name() {
        return server.getWorldData().getLevelName();
    }

    @Override
    public void hand(String lineId, long seq, GlobalPos pos, FactoryLine line, Consumer<Handed> done) {
        JsonObject hand = new JsonObject();
        hand.add("line", GSON.toJsonTree(line));
        hand.addProperty("name", lineId);
        hand.addProperty("dimension", pos.dimension().location().toString());
        hand.addProperty("x", pos.pos().getX());
        hand.addProperty("z", pos.pos().getZ());
        String name = name(), json = hand.toString();
        out.execute(() -> {
            Handed handed;
            try {
                String refused = link().call("factory_hand", List.of(name, seq, json)).refusal();
                handed = refused.isEmpty() ? Handed.HELD : Handed.REFUSED;
            } catch (ConnectException | UnknownHostException | NoLink e) {
                handed = Handed.REFUSED; // never sent
            } catch (IOException | RuntimeException e) {
                handed = Handed.UNKNOWN; // sent; the answer was lost
            }
            Handed answer = handed;
            server.execute(() -> done.accept(answer));
        });
    }

    @Override
    public void take(String lineId, long seq, Consumer<Taken> done) {
        String name = name();
        out.execute(() -> {
            Taken taken;
            try {
                SpacetimeLink l = link();
                l.call("factory_take", List.of(name, lineId, seq)); // refused when already taken: its rows still stand
                taken = read(l, name, lineId, seq);
            } catch (IOException | RuntimeException e) {
                taken = Taken.UNREACHABLE;
            }
            Taken answer = taken;
            server.execute(() -> done.accept(answer));
        });
    }

    /** The line's stores as the database left them, if it holds the line under {@code seq}. */
    private static Taken read(SpacetimeLink l, String name, String lineId, long seq) throws IOException {
        List<Map<String, Object>> worlds = l.rows("econ_world WHERE key = '" + quote(key(l.token(), name)) + "'");
        if (worlds.isEmpty()) return Taken.ABSENT;
        List<Map<String, Object>> lines = l.rows("factory_line WHERE world = " + num(worlds.get(0).get("id")).longValue()
                + " AND line = '" + quote(lineId) + "'");
        if (lines.isEmpty() || num(lines.get(0).get("seq")).longValue() != seq) return Taken.ABSENT;
        FactoryLine line = new FactoryLine(lineId, num(lines.get(0).get("time")).longValue());
        List<Map<String, Object>> stores = l.rows("factory_store WHERE line = " + num(lines.get(0).get("id")).longValue());
        stores.sort((a, b) -> Long.compare(num(a.get("index")).longValue(), num(b.get("index")).longValue()));
        for (Map<String, Object> s : stores) {
            line.stores.add(new FactoryLine.Store(String.valueOf(s.get("store")), String.valueOf(s.get("good")),
                    num(s.get("amount")).doubleValue(), num(s.get("capacity")).doubleValue(), Boolean.TRUE.equals(s.get("whole"))));
        }
        List<Map<String, Object>> belts = l.rows("factory_belt WHERE line = " + num(lines.get(0).get("id")).longValue());
        belts.sort((a, b) -> Long.compare(num(a.get("index")).longValue(), num(b.get("index")).longValue()));
        for (Map<String, Object> b : belts) line.belts.add(belt(b)); // their cargo as the engine left it (#2400)
        return new Taken(line, false);
    }

    private static final java.lang.reflect.Type LANES = new TypeToken<List<FactoryBelt.Lane>>() {}.getType();

    /** A {@code factory_belt} row: its body, drive and lanes are JSON text. */
    private static FactoryBelt belt(Map<String, Object> row) {
        FactoryBelt.Drive drive = GSON.fromJson(String.valueOf(row.get("drive")), FactoryBelt.Drive.class);
        FactoryBelt belt = new FactoryBelt(String.valueOf(row.get("belt")), num(row.get("length")).intValue(),
                GSON.fromJson(String.valueOf(row.get("body")), String.class), drive);
        List<FactoryBelt.Lane> lanes = GSON.fromJson(String.valueOf(row.get("lanes")), LANES);
        if (lanes != null) belt.lanes.addAll(lanes);
        belt.dark = num(row.get("dark")).longValue();
        return belt;
    }

    /** Thrown when there is no identity yet: the economy has not pushed this world. */
    private static final class NoLink extends IOException {
        NoLink(String why) {
            super(why);
        }
    }

    private SpacetimeLink link() throws IOException {
        if (link != null) return link;
        if (refused != null) throw new NoLink(refused);
        Path file = server.getWorldPath(LevelResource.ROOT).resolve("exile").resolve("economy-link.json");
        if (!Files.exists(file)) throw new NoLink("the economy has not linked this world yet");
        JsonObject settings = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), JsonObject.class);
        if (settings == null || !settings.has("token") || settings.get("token").isJsonNull()) throw new NoLink("no identity yet");
        SpacetimeLink l = new SpacetimeLink(at.url(), at.database(), settings.get("token").getAsString());
        Optional<String> no = SimContract.speak(l);   // once a link (#2319)
        if (no.isPresent()) {
            refused = "the database does not serve this game: " + no.get();
            LOG.warn("Factory keeper: {}; lines stay in the game", refused);
            l.close();
            throw new NoLink(refused);
        }
        link = l;
        return link;
    }

    /** The world's key in the database: the identity's hex and the world's name (as {@code EconomyLink.key}). */
    private static String key(String token, String name) {
        String[] parts = token.split("\\.");
        if (parts.length < 2) throw new IllegalStateException("not a SpacetimeDB token");
        JsonObject claims = GSON.fromJson(new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8), JsonObject.class);
        return claims.get("hex_identity").getAsString().toLowerCase(Locale.ROOT) + ":" + name;
    }

    private static String quote(String s) {
        return s.replace("'", "''");
    }

    private static Number num(Object o) {
        return o instanceof Number n ? n : Double.parseDouble(String.valueOf(o));
    }
}
