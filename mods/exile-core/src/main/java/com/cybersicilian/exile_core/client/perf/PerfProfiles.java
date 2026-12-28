package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile.rules.perf.Detection;
import com.cybersicilian.exile.rules.perf.SpriteBudget;
import com.cybersicilian.exile.rules.perf.PerfTier;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.ParticleStatus;
import net.neoforged.fml.loading.FMLPaths;

/**
 * What each graphics tier sets, and how Auto picks one: {@code assets/exile_core/perf/profiles.json} in the jar, or a
 * pack's {@code config/exile_core/perf-profiles.json} in its place. Read once; a malformed file logs and falls back to
 * the jar's.
 */
public record PerfProfiles(Map<PerfTier, Profile> tiers, Detection detection, SpriteBudget spriteBudget,
                           SpriteBudget compactBundled, SpriteBudget standardBundled) {
    private static final boolean COMPACT = Boolean.getBoolean("exilecraft.compact");

    private static final boolean DISTANCE = launchOption("distance", COMPACT);
    private static final boolean SKIP_SHADERS = launchOption("shaders", COMPACT);

    public static boolean launchOption(String key, boolean fallback) {
        return Boolean.parseBoolean(System.getProperty("exilecraft.optimize." + key, Boolean.toString(fallback)));
    }

    public static boolean compact() { return COMPACT; }
    public static boolean skipShaders() { return SKIP_SHADERS; }

    public Profile compactProfile() { return profile(PerfTier.LOW); }

    public static int capDistance(int chunks) {
        return DISTANCE ? Math.min(chunks, get().compactProfile().renderDistance()) : chunks;
    }

    /** Sodium's three-way quality switches (leaves, weather), named without loading Sodium. */
    public enum SodiumQuality { DEFAULT, FAST, FANCY }

    /** One tier's settings. {@code shaderProfile} is an Exile Lantern profile name, used when {@code shaders}. */
    public record Profile(double floorFps, int renderDistance, int simulationDistance, GraphicsStatus graphics,
                          boolean smoothLighting, int biomeBlend, ParticleStatus particles, double entityDistance,
                          boolean entityShadows, int mipmaps, CloudStatus clouds, SodiumQuality leaves,
                          SodiumQuality weather, boolean shaders, String shaderProfile) {}

    private static final String JAR_PATH = "/assets/exile_core/perf/profiles.json";
    private static PerfProfiles loaded;

    public static synchronized PerfProfiles get() {
        if (loaded == null) loaded = load();
        return loaded;
    }

    public Profile profile(PerfTier tier) {
        return tiers.get(tier);
    }

    private static PerfProfiles load() {
        Path override = FMLPaths.CONFIGDIR.get().resolve(ExileCore.MODID).resolve("perf-profiles.json");
        if (Files.isRegularFile(override)) {
            try (Reader r = Files.newBufferedReader(override, StandardCharsets.UTF_8)) {
                return parse(JsonParser.parseReader(r).getAsJsonObject());
            } catch (IOException | RuntimeException e) {
                ExileCore.LOGGER.error("Graphics profiles: {} is unreadable, using the built-in ones", override, e);
            }
        }
        try (InputStream in = PerfProfiles.class.getResourceAsStream(JAR_PATH)) {
            if (in == null) throw new IOException("missing " + JAR_PATH);
            return parse(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (IOException e) {
            throw new IllegalStateException("Exile Core jar has no graphics profiles", e);
        }
    }

    static PerfProfiles parse(JsonObject root) {
        Map<PerfTier, Profile> tiers = new EnumMap<>(PerfTier.class);
        JsonObject t = root.getAsJsonObject("tiers");
        for (PerfTier tier : PerfTier.values()) {
            JsonObject p = t.getAsJsonObject(tier.id());
            if (p == null) throw new IllegalArgumentException("no tier " + tier.id());
            tiers.put(tier, profile(p));
        }
        JsonObject d = root.getAsJsonObject("detection");
        List<Detection.GpuRule> gpus = new ArrayList<>();
        for (JsonElement e : d.getAsJsonArray("gpus")) {
            JsonObject g = e.getAsJsonObject();
            gpus.add(new Detection.GpuRule(g.get("pattern").getAsString(), tier(g.get("tier").getAsString())));
        }
        JsonObject c = d.getAsJsonObject("caps");
        Detection.Caps caps = c == null ? Detection.Caps.NONE : new Detection.Caps(c.get("high_min_threads").getAsInt(),
                c.get("high_min_heap_mb").getAsLong(), c.get("high_min_ram_mb").getAsLong(), c.get("ultra_max_pixels").getAsLong());
        // Older overrides keep the original Compact policy and full-size Standard sprites.
        SpriteBudget budget = sprites(root, "compact_sprites", new SpriteBudget(256, 32, 2));
        JsonObject bundled = root.getAsJsonObject("bundled_sprites");
        return new PerfProfiles(tiers, new Detection(List.copyOf(gpus), tier(d.get("unknown_gpu").getAsString()), caps),
                budget, sprites(bundled, "compact", budget), sprites(bundled, "standard", null));
    }

    private static SpriteBudget sprites(JsonObject root, String key, SpriteBudget fallback) {
        if (root == null || !root.has(key)) return fallback;
        JsonObject limits = root.getAsJsonObject(key);
        return new SpriteBudget(limits.get("max_edge").getAsInt(), limits.get("min_edge").getAsInt(),
                limits.get("detail_steps").getAsInt());
    }

    private static Profile profile(JsonObject p) {
        return new Profile(p.get("floor_fps").getAsDouble(), p.get("render_distance").getAsInt(),
                p.get("simulation_distance").getAsInt(), named(GraphicsStatus.class, p, "graphics"),
                p.get("smooth_lighting").getAsBoolean(), p.get("biome_blend").getAsInt(),
                named(ParticleStatus.class, p, "particles"), p.get("entity_distance").getAsDouble(),
                p.get("entity_shadows").getAsBoolean(), p.get("mipmaps").getAsInt(), named(CloudStatus.class, p, "clouds"),
                named(SodiumQuality.class, p, "leaves"), named(SodiumQuality.class, p, "weather"),
                p.get("shaders").getAsBoolean(), p.has("shader_profile") ? p.get("shader_profile").getAsString() : "");
    }

    private static PerfTier tier(String id) {
        PerfTier t = PerfTier.byId(id);
        if (t == null) throw new IllegalArgumentException("unknown tier " + id);
        return t;
    }

    private static <E extends Enum<E>> E named(Class<E> type, JsonObject p, String key) {
        E e = Enum.valueOf(type, p.get(key).getAsString().toUpperCase(Locale.ROOT));
        if (e == GraphicsStatus.FABULOUS) throw new IllegalArgumentException("fabulous graphics break Iris");
        return e;
    }
}
