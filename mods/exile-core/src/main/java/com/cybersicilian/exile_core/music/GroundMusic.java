package com.cybersicilian.exile_core.music;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Ground layer's track for each player (#1245, {@code docs/music.md} "Wiring"): where they stand picks it, by
 * rules in {@code data/<ns>/exile/ground_music/*.json}, and it is pushed to the music director
 * ({@link ExileMusic#push}, {@link MusicLayer#GROUND}) when it changes. The highest-priority rule whose every condition
 * holds wins:
 * <pre>{ "rules": [ { "priority": 40, "track": "U03", "underground": true, "max_y": -1,
 *     "dimensions": ["minecraft:overworld"], "biomes": ["minecraft:deep_dark", "#exile_core:is_dissonance"],
 *     "rings": ["wake"] } ] }</pre>
 * {@code track} is a track id from the list ({@code "O01"}) or {@code "biome_disc"}: the track of the biome's own
 * music disc ({@link BiomeDiscs#songAt}), so a biome's song file names its ground track once for both. Rings are the
 * globe's ({@link ExileServices#ring}); {@code underground} means under cover and at least {@link #UNDER} blocks below
 * the surface. A track with no sound yet plays nothing on the client and leaves vanilla's music alone, so the rules
 * can name every track before it is cut.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class GroundMusic extends SimpleJsonResourceReloadListener {
    public static final GroundMusic INSTANCE = new GroundMusic();
    private static final ResourceLocation SETTLING = ExileMusic.track("O05");
    private static Predicate<ServerLevel> completedToll = level -> true;

    /** Frontier owns the Ring's world flag. Until its fall only the Settling bed may carry this motif. */
    public static void setCompletedToll(Predicate<ServerLevel> check) {
        completedToll = check;
    }

    /** The director's key for the ground track: one per player, replaced as they move. */
    static final String KEY = "exile_core:ground";
    /** The special track that means the biome's own disc track. */
    static final String BIOME_DISC = "biome_disc";
    /** How often each player's place is read, in ticks. */
    private static final int EVERY = 40;
    /** How far below the surface counts as underground. */
    static final int UNDER = 8;

    /** One rule: a track and the conditions it needs (each empty or absent condition holds everywhere). */
    record Rule(int priority, String track, Set<ResourceLocation> dimensions, Set<ResourceLocation> biomes,
                Set<TagKey<Biome>> tags, Set<String> rings, Optional<Integer> minY, Optional<Integer> maxY,
                Optional<Boolean> underground) {
        boolean holds(ServerLevel level, BlockPos pos, Holder<Biome> biome, Supplier<String> ring) {
            if (!dimensions.isEmpty() && !dimensions.contains(level.dimension().location())) return false;
            if (minY.isPresent() && pos.getY() < minY.get()) return false;
            if (maxY.isPresent() && pos.getY() > maxY.get()) return false;
            if (!biomes.isEmpty() || !tags.isEmpty()) {
                boolean named = biome.unwrapKey().map(k -> biomes.contains(k.location())).orElse(false);
                if (!named && tags.stream().noneMatch(t -> biome.is(t))) return false;
            }
            if (underground.isPresent() && underground.get() != GroundMusic.underground(level, pos)) return false;
            if (rings.isEmpty()) return true;
            String here = ring.get(); // null where the level has no rings; Set.copyOf sets refuse contains(null)
            return here != null && rings.contains(here);
        }
    }

    private volatile List<Rule> rules = List.of();
    /** The track each player was last sent; not saved (a client forgets its tracks on leaving). */
    private static final Map<UUID, ResourceLocation> HEARD = new HashMap<>();

    private GroundMusic() { super(new Gson(), "exile/ground_music"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Rule> out = new ArrayList<>();
        files.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(file -> {
            try {
                for (JsonElement e : GsonHelper.getAsJsonArray(file.getValue().getAsJsonObject(), "rules")) {
                    out.add(rule(e.getAsJsonObject()));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad ground music file {}: {}", file.getKey(), ex.getMessage());
            }
        });
        out.sort(Comparator.comparingInt(Rule::priority).reversed()); // stable: equal priorities keep file order
        rules = List.copyOf(out);
    }

    private static Rule rule(JsonObject o) {
        Set<ResourceLocation> biomes = new HashSet<>();
        Set<TagKey<Biome>> tags = new HashSet<>();
        for (String b : strings(o, "biomes")) {
            if (b.startsWith("#")) tags.add(TagKey.create(Registries.BIOME, ResourceLocation.parse(b.substring(1))));
            else biomes.add(ResourceLocation.parse(b));
        }
        Set<ResourceLocation> dims = new HashSet<>();
        strings(o, "dimensions").forEach(d -> dims.add(ResourceLocation.parse(d)));
        return new Rule(GsonHelper.getAsInt(o, "priority", 0), GsonHelper.getAsString(o, "track"), Set.copyOf(dims),
                Set.copyOf(biomes), Set.copyOf(tags), Set.copyOf(strings(o, "rings")),
                o.has("min_y") ? Optional.of(GsonHelper.getAsInt(o, "min_y")) : Optional.empty(),
                o.has("max_y") ? Optional.of(GsonHelper.getAsInt(o, "max_y")) : Optional.empty(),
                o.has("underground") ? Optional.of(GsonHelper.getAsBoolean(o, "underground")) : Optional.empty());
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (o.has(key)) {
            JsonArray a = GsonHelper.getAsJsonArray(o, key);
            a.forEach(e -> out.add(e.getAsString()));
        }
        return out;
    }

    /** Under cover and at least {@link #UNDER} blocks below the column's surface. */
    static boolean underground(ServerLevel level, BlockPos pos) {
        return !level.canSeeSky(pos)
                && pos.getY() < level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) - UNDER;
    }

    /** The ground track for a player standing at {@code pos}, or empty where no rule holds (vanilla's music plays). */
    public static Optional<ResourceLocation> trackAt(ServerLevel level, BlockPos pos) {
        Holder<Biome> biome = level.getBiome(pos);
        String[] ring = new String[1];
        boolean[] looked = new boolean[1];
        Supplier<String> ringHere = () -> {
            if (!looked[0]) {
                ring[0] = ExileServices.ring(level, pos);
                looked[0] = true;
            }
            return ring[0];
        };
        for (Rule r : INSTANCE.rules) {
            if (!r.holds(level, pos, biome, ringHere)) continue;
            if (!r.track().equals(BIOME_DISC)) return Optional.of(ExileMusic.track(r.track()));
            Optional<ResourceLocation> disc = BiomeDiscs.songAt(level, pos)
                    .map(song -> song.value().soundEvent().value().getLocation());
            if (disc.isPresent()) return disc; // a biome without a disc falls through to the next rule
        }
        return Optional.empty();
    }

    /** Sends each player whose ground track changed the new one, or takes it back where none holds. */
    static void check(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            ResourceLocation want = trackAt(p.serverLevel(), p.blockPosition()).orElse(null);
            if (SETTLING.equals(want) && !completedToll.test(p.serverLevel())) {
                want = ExileMusic.track("a03.loop");
            }
            ResourceLocation had = HEARD.get(p.getUUID());
            if (want == null ? had == null : want.equals(had)) continue;
            if (want == null) {
                HEARD.remove(p.getUUID());
                ExileMusic.pop(p, MusicLayer.GROUND, KEY);
            } else {
                HEARD.put(p.getUUID(), want);
                ExileMusic.push(p, MusicLayer.GROUND, KEY, want);
            }
        }
    }

    @SubscribeEvent
    static void reload(AddReloadListenerEvent e) {
        e.addListener(INSTANCE);
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post e) {
        if (e.getServer().getTickCount() % EVERY == 0) check(e.getServer());
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent e) {
        HEARD.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    static void stopping(ServerStoppingEvent e) {
        HEARD.clear();
    }
}
