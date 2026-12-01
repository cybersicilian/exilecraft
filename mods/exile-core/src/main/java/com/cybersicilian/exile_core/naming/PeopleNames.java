package com.cybersicilian.exile_core.naming;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The pack's peoples and how they name (docs/naming.md; the engine is libs/exile-rules' {@code names}): read from
 * {@code data/<ns>/exile/naming/peoples.json} and {@code cultures/<id>.json}. Exile Core's own files load first, so a
 * data pack's population replaces ours and its cultures join or replace ours by id. Until the first reload, and if a
 * reload's data is broken, the copy in this jar answers, so any thread can always draw a name.
 */
public final class PeopleNames extends SimpleJsonResourceReloadListener {
    public static final PeopleNames INSTANCE = new PeopleNames();
    private static final String JAR = "/data/exile_core/exile/naming/";
    private static volatile Peoples peoples = fromJar();

    private PeopleNames() {
        super(new Gson(), "exile/naming");
    }

    /** The peoples now loaded; immutable, safe from any thread. */
    public static Peoples peoples() {
        return peoples;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<String> main = new ArrayList<>();
        Map<String, String> cultures = new TreeMap<>();
        files.entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<ResourceLocation, JsonElement> e) -> !e.getKey().getNamespace().equals(ExileCore.MODID))
                        .thenComparing(e -> e.getKey().toString()))
                .forEach(e -> {
                    String path = e.getKey().getPath();
                    if (path.equals("peoples")) main.add(e.getValue().toString());
                    else if (path.startsWith("cultures/")) cultures.put(path.substring("cultures/".length()), e.getValue().toString());
                });
        if (main.isEmpty()) {
            ExileCore.LOGGER.error("No exile/naming/peoples.json in any data pack; keeping the names already loaded");
            return;
        }
        try {
            peoples = Peoples.parse(main, cultures);
            ExileCore.LOGGER.info("Naming: {} cultures, {} populations", cultures.size(), peoples.populations().size());
        } catch (RuntimeException ex) {
            ExileCore.LOGGER.error("Bad naming data under exile/naming, keeping the names already loaded: {}", ex.getMessage());
        }
    }

    private static Peoples fromJar() {
        try {
            return Peoples.read(PeopleNames::jarFile);
        } catch (RuntimeException ex) {
            ExileCore.LOGGER.error("Exile Core's own naming data failed to load: {}", ex.getMessage());
            return Peoples.EMPTY;
        }
    }

    private static String jarFile(String name) {
        try (InputStream in = PeopleNames.class.getResourceAsStream(JAR + name)) {
            if (in == null) throw new IllegalArgumentException("missing " + JAR + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
