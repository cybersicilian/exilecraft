package com.cybersicilian.exile_core.history;

import com.cybersicilian.exile.rules.annals.Event;
import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_core.net.ToClient;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Historians' lines for the loading screen (Ian, 2026-12-08: lore drops told by historians in place of tips).
 *
 * <p>The loading screen shows while the game starts, before any world exists, so it reads a file the client keeps:
 * {@code config/exile_core/loading_lore.txt}, one line each, picked at random by the FancyMenu overlay. The server
 * sends the Chronicle entries the character has learned, each credited to a historian of that world; the client
 * writes them over the file, so the next start quotes the last world played. Before any world has been played the file
 * holds the canon lines shipped in the jar ({@code assets/exile_core/lore/loading_canon.txt}). Only learned entries
 * are sent: the screen never tells what the character has yet to find.
 */
public record LoreDrops(List<String> lines) implements CustomPacketPayload {
    public static final Type<LoreDrops> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "lore_drops"));
    public static final StreamCodec<FriendlyByteBuf, LoreDrops> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), LoreDrops::lines, LoreDrops::new).cast();

    /** The most lines kept; majors first, then the newest. */
    static final int MAX_LINES = 32;
    /** Lines longer than this overrun the loading screen's one line, so they are left out. */
    static final int MAX_CHARS = 150;
    /** How often a player's lines are looked at again, when they have learned something since. */
    static final int RESEND_EVERY = 6000;
    /** Fewer world lines than this and the canon lines fill out the file. */
    static final int CANON_BELOW = 6;
    static final String FILE = "exile_core/loading_lore.txt";
    static final String CANON = "/assets/exile_core/lore/loading_canon.txt";

    /** Each player's known count when their lines were last sent. */
    private static final Map<UUID, Integer> SENT = new ConcurrentHashMap<>();

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional().playToClient(TYPE, CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> write(msg.lines()))));
        if (FMLEnvironment.dist.isClient()) seedCanon();
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) send(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % RESEND_EVERY == 0
                    && p.getData(History.ANNALS).knownCount() != SENT.getOrDefault(p.getUUID(), -1)) send(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    static void send(ServerPlayer p) {
        Annals annals = p.getData(History.ANNALS);
        SENT.put(p.getUUID(), annals.knownCount());
        List<String> lines = lines(p.server, annals);
        if (!lines.isEmpty()) ToClient.send(p, new LoreDrops(lines));
    }

    /** The learned entries written out and credited, majors first, then the newest. */
    static List<String> lines(MinecraftServer server, Annals annals) {
        List<? extends Event> all = ExileServices.chronicle().events(server);
        List<Event> known = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0; i--) if (annals.knows(all.get(i).id())) known.add(all.get(i));
        known.sort((a, b) -> Boolean.compare(b.major(), a.major()));
        long seed = server.overworld().getSeed();
        List<String> out = new ArrayList<>();
        for (Event e : known) {
            if (out.size() >= MAX_LINES) break;
            String line = ExileServices.chronicle().line(server, e).strip();
            if (line.isEmpty()) continue;
            String credited = line + " — " + historian(seed, e.id());
            if (credited.length() <= MAX_CHARS) out.add(credited);
        }
        return out;
    }

    /** The world's historian for an entry: the same one each time, named by the Peoples (docs/naming.md). */
    static String historian(long worldSeed, long eventId) {
        SplittableRandom r = new SplittableRandom(worldSeed ^ (eventId * 0x9E3779B97F4A7C15L));
        Peoples peoples = PeopleNames.peoples();
        List<String> populations = new ArrayList<>(peoples.populations().keySet());
        if (populations.isEmpty()) return "the Chronicle";
        String population = populations.get(r.nextInt(populations.size()));
        return peoples.person(population, Sex.of(r.nextBoolean()), r) + ", historian";
    }

    /** Client: the lines from the world just joined, with the canon lines when there are few. */
    static void write(List<String> lines) {
        List<String> out = new ArrayList<>(lines);
        if (out.size() < CANON_BELOW) out.addAll(canon());
        try {
            Path file = FMLPaths.CONFIGDIR.get().resolve(FILE);
            Files.createDirectories(file.getParent());
            Files.write(file, out, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            ExileCore.LOGGER.warn("Could not write the loading screen's lore lines: {}", ex.getMessage());
        }
    }

    /** Client, at start: the canon lines, when no world has written the file yet. */
    static void seedCanon() {
        Path file = FMLPaths.CONFIGDIR.get().resolve(FILE);
        if (Files.exists(file)) return;
        write(List.of());
    }

    static List<String> canon() {
        try (InputStream in = LoreDrops.class.getResourceAsStream(CANON)) {
            if (in == null) return List.of();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(s -> !s.isBlank()).toList();
        } catch (IOException ex) {
            return List.of();
        }
    }
}
