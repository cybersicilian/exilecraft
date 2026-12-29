package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.SkillTable;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.border.DimensionBorders;
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One short-lived World Almanac frame outside the world save. Only the host exporter has network credentials. */
@EventBusSubscriber(modid = ExileWilderness.MODID)
public final class LivePlayerMap {
    private static final boolean ENABLED = "1".equals(System.getenv("EXILECRAFT_LIVE_MAP"));
    private static final Gson JSON = new Gson();
    private static final Pattern TEXTURE = Pattern.compile("https?://textures[.]minecraft[.]net/texture/([a-f0-9]{32,64})");
    private static final Map<ServerPlayer, Optional<String>> SKINS = new WeakHashMap<>();
    private static CompletableFuture<Void> writing = CompletableFuture.completedFuture(null);
    private static Frame previous;
    private static volatile long retryAfter;

    private LivePlayerMap() {}

    record Profile(String character, String species, String role, int level) {}
    record Marker(String name, String layer, int x, int z, Profile profile, String skin) {}
    record Frame(long observed, List<Integer> online, List<Marker> players) {
        boolean due(Frame last) {
            // Coalesce catch-up ticks. The browser orders updates by whole UTC seconds.
            if (last != null && observed == last.observed) return false;
            return last == null || !online.equals(last.online) || !players.equals(last.players)
                    || observed < last.observed || observed - last.observed >= (online.getFirst() == 0 ? 45 : 5);
        }

        void write(Path directory) throws IOException {
            Path temp = Files.createTempFile(directory, ".positions-", ".tmp");
            try {
                Files.writeString(temp, JSON.toJson(this));
                Files.move(temp, directory.resolve("exilecraft-players.json"),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
        }
    }

    // The authenticated game profile already has the Mojang texture. Do not copy the property or account ID.
    static Optional<String> texture(String encoded) {
        if (encoded.length() > 16384) return Optional.empty();
        try {
            String json = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
            var skin = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("textures").getAsJsonObject("SKIN");
            var match = TEXTURE.matcher(skin.get("url").getAsString());
            if (match.matches()) return Optional.of(match.group(1));
        } catch (RuntimeException ignored) {
            // A missing or malformed portrait leaves the account initial.
        }
        return Optional.empty();
    }

    private static Frame capture(MinecraftServer server, long now) {
        List<Marker> markers = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player instanceof FakePlayer || player.isSpectator() || player.isRemoved()) continue;
            var dimension = player.level().dimension();
            if (!dimension.equals(Level.OVERWORLD) && DimensionBorders.onGlobe(dimension.location()).isEmpty()) continue;
            Profile profile = null;
            if (Characters.created(player)) {
                var progress = ExileXp.of(player).progress();
                var species = Characters.species(player);
                var role = progress.background() == null ? null : SkillTable.backgrounds().get(progress.background());
                profile = new Profile(Characters.name(player), species == null ? null : species.name(),
                        role == null ? null : role.name(), progress.characterLevel());
            }
            var skin = SKINS.computeIfAbsent(player, p -> p.getGameProfile().getProperties().get("textures")
                    .stream().findFirst().flatMap(property -> texture(property.value())));
            markers.add(new Marker(player.getGameProfile().getName(), dimension.location().toString(),
                    player.getBlockX(), player.getBlockZ(), profile, skin.orElse(null)));
            if (markers.size() == 12) break;
        }
        markers.sort(Comparator.comparing(Marker::name, String.CASE_INSENSITIVE_ORDER));
        return new Frame(now, List.of(server.getPlayerCount(), server.getMaxPlayers()), List.copyOf(markers));
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!ENABLED || !server.isDedicatedServer() || !server.usesAuthentication()
                || server.getTickCount() % 20 != 0 || !writing.isDone()) return;
        long now = System.currentTimeMillis() / 1000;
        if (now < retryAfter) return;
        try {
            Frame frame = capture(server, now);
            if (!frame.due(previous)) return;
            Path directory = server.getServerDirectory().resolve("logs");
            // No mutable game objects, network or growing work queue on the writer.
            writing = CompletableFuture.runAsync(() -> {
                try {
                    frame.write(directory);
                } catch (IOException ex) {
                    throw new java.io.UncheckedIOException(ex);
                }
            }, Util.ioPool()).exceptionally(error -> {
                ExileWilderness.LOGGER.warn("Could not write World Almanac positions", error);
                retryAfter = now + 30;
                return null;
            });
            previous = frame;
        } catch (RuntimeException error) {
            retryAfter = now + 30;
            ExileWilderness.LOGGER.warn("Could not sample World Almanac positions", error);
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        SKINS.clear();
        previous = null;
        retryAfter = 0;
    }
}
