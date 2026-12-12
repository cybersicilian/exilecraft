package com.cybersicilian.exile_core.tongue;

import com.cybersicilian.exile.rules.names.ConlangCulture;
import com.cybersicilian.exile.rules.names.TownVoice;
import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * In-game loader for the conlang tool's culture register files ({@code data/<ns>/exile/tongue_cultures/<tongue>.json}
 * and direct {@code .conlang} zip bundles under the same folder, #3418).
 *
 * <p>Allows in-game tongues and townsfolk speech to share the exact {@code culture/culture.json} registers, social
 * classes, address terms, and sayings exported by {@code tools/conlang/sections/culture.py}.
 */
public final class TongueCultures extends SimplePreparableReloadListener<Map<String, ConlangCulture>> {
    public static final String FOLDER = "exile/tongue_cultures";
    public static final TongueCultures INSTANCE = new TongueCultures();

    private static volatile Map<String, ConlangCulture> all = Map.of();

    private TongueCultures() {}

    public static Map<String, ConlangCulture> all() {
        return all;
    }

    public static Optional<ConlangCulture> get(String tongueId) {
        return tongueId == null ? Optional.empty() : Optional.ofNullable(all.get(tongueId));
    }

    /** Resolves a tongue's loaded register level matching {@code register}, if that tongue ships a culture file. */
    public static Optional<ConlangCulture.Level> level(String tongueId, TownVoice.Register register) {
        return get(tongueId).flatMap(c -> c.forRegister(register));
    }

    /** Dresses {@code line} with {@code tongueId}'s register level for {@code register}, or leaves it unchanged. */
    public static String dress(String tongueId, TownVoice.Register register, String line) {
        return level(tongueId, register).map(lv -> lv.dress(line)).orElse(line);
    }

    /** Sayings of {@code kind} (e.g. {@code "idiom"}, {@code "oath"}) usable by {@code klass} in {@code tongueId}. */
    public static List<ConlangCulture.Saying> sayings(String tongueId, String kind, String klass) {
        return get(tongueId).map(c -> c.sayingsOf(kind, klass)).orElse(List.of());
    }

    @Override
    protected Map<String, ConlangCulture> prepare(ResourceManager rm, ProfilerFiller profiler) {
        Map<String, ConlangCulture> loaded = new TreeMap<>();
        Map<ResourceLocation, Resource> found = rm.listResources(FOLDER,
                loc -> loc.getPath().endsWith(".json") || loc.getPath().endsWith(".conlang"));
        found.forEach((loc, resource) -> {
            String path = loc.getPath();
            String prefix = FOLDER + "/";
            if (!path.startsWith(prefix)) return;
            String file = path.substring(prefix.length());
            boolean bundle = file.endsWith(".conlang");
            String id = file.substring(0, file.length() - (bundle ? ".conlang".length() : ".json".length()));
            try (InputStream in = resource.open()) {
                if (bundle) {
                    ConlangCulture.fromBundle(in).ifPresent(c -> loaded.put(id, c));
                } else {
                    String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    loaded.put(id, ConlangCulture.parse(text));
                }
            } catch (IOException | RuntimeException ex) {
                ExileCore.LOGGER.error("Bad tongue culture {}: {}", loc, ex.getMessage());
            }
        });
        return loaded;
    }

    @Override
    protected void apply(Map<String, ConlangCulture> prepared, ResourceManager rm, ProfilerFiller profiler) {
        all = Map.copyOf(prepared);
        ExileCore.LOGGER.info("TongueCultures: {}", all.keySet());
    }
}
