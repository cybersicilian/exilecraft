package com.cybersicilian.exile.compat.unload;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/**
 * The blocks and items the progression ledger cuts inside mods the pack keeps, left out of the registries so they
 * cost no heap (#1106, Ian 2026-11-30: "every kept mod"). Most mods have no switch that skips registration, only one
 * that hides, so {@code mixin.unload.RegisterEventUnloadMixin} refuses these ids at NeoForge's {@code RegisterEvent}.
 *
 * <p>Read once, at the first registration, from {@code config/exile_compat/unload.json}:
 * <pre>{"enabled": ["tfmg", ...], "keep": ["tfmg:path", ...], "cut": {"tfmg": ["path", ...], ...},
 *  "crops": ["mysticalagriculture:zombie", ...]}</pre>
 * {@code cut} and {@code crops} are generated from the ledger by {@code tools/progression/unload.py}; {@code enabled}
 * and {@code keep} are kept by hand and survive regeneration.
 * A namespace is pruned only once it is listed in {@code enabled}. A mod whose own code reaches a refused id (a block
 * entity type naming the block, a block item, a creative tab) fails with "Trying to access unbound value", so such ids
 * go in {@code keep}: they stay registered, still cut from recipes and hidden (#1297). {@link CutAudit} finds them in
 * one run instead of a boot per id. Without the file nothing is refused.
 */
public final class CutIds {
    public static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("exile_compat/unload.json");
    private static final Logger LOG = LogUtils.getLogger();
    private static volatile Table table;
    private static final AtomicInteger REFUSED = new AtomicInteger();

    private CutIds() {}

    /**
     * True when {@code id} is a cut block or item of an enabled namespace; counts each refusal. Under {@link CutAudit}
     * nothing is refused, so the audit sees which of them the mods' own code reaches.
     */
    public static boolean refuse(ResourceKey<? extends Registry<?>> registry, ResourceLocation id) {
        if (CutAudit.on() || !isCut(registry, id)) return false;
        int n = REFUSED.incrementAndGet();
        if (n == 1 || n % 500 == 0) LOG.info("Exile Compat: {} cut ids left unregistered so far ({})", n, FILE);
        return true;
    }

    /** Whether {@code id} is a block or item that pruning leaves unregistered (enabled, cut and not kept). */
    public static boolean isCut(ResourceKey<? extends Registry<?>> registry, ResourceLocation id) {
        if (!registry.equals(Registries.BLOCK) && !registry.equals(Registries.ITEM)) return false;
        Set<String> paths = cut().get(id.getNamespace());
        return paths != null && paths.contains(id.getPath());
    }

    /** Whether a namespace is pruned (for hooks that remove whole entries, as {@link CutCrops} does). */
    public static boolean enabled(String namespace) {
        return !CutAudit.on() && table().cut().containsKey(namespace);
    }

    /** Mystical Agriculture crops whose crop block, essence and seeds are all cut ({@link CutCrops}). */
    public static Set<ResourceLocation> crops() {
        return table().crops();
    }

    private static Map<String, Set<String>> cut() {
        return table().cut();
    }

    private static Table table() {
        Table t = table;
        if (t == null) {
            synchronized (CutIds.class) {
                if (table == null) table = load(FILE);
                t = table;
            }
        }
        return t;
    }

    /** The enabled namespaces' cut paths less the kept ones, and the cut crops. */
    record Table(Map<String, Set<String>> cut, Set<ResourceLocation> crops) {
        static final Table EMPTY = new Table(Map.of(), Set.of());
    }

    static Table load(Path file) {
        return load(file, CutAudit.on());
    }

    // A diagnostic boot must be able to see candidates even with an empty enabled list.
    // Both refusal and crop removal are disabled in this mode. Never mutate the source file.
    static Table load(Path file, boolean audit) {
        Map<String, Set<String>> out = new HashMap<>();
        Set<ResourceLocation> crops = new HashSet<>();
        if (!Files.isRegularFile(file)) return Table.EMPTY;
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
            Set<String> enabled = new HashSet<>();
            for (JsonElement e : root.getAsJsonArray("enabled")) enabled.add(e.getAsString());
            JsonObject table = root.getAsJsonObject("cut");
            if (audit) enabled.addAll(table.keySet());
            for (String ns : enabled) {
                Set<String> paths = new HashSet<>();
                if (table.has(ns)) for (JsonElement e : table.getAsJsonArray(ns)) paths.add(e.getAsString());
                out.put(ns, paths);
            }
            int kept = 0;
            if (root.has("keep")) for (JsonElement e : root.getAsJsonArray("keep")) {
                ResourceLocation id = ResourceLocation.parse(e.getAsString());
                Set<String> paths = out.get(id.getNamespace());
                if (paths != null && paths.remove(id.getPath())) kept++;
            }
            if (root.has("crops")) for (JsonElement e : root.getAsJsonArray("crops")) crops.add(ResourceLocation.parse(e.getAsString()));
            LOG.info("Exile Compat: pruning cut ids of {} namespaces ({} kept registered{}): {}", out.size(), kept,
                    audit ? "; audit on, nothing refused" : "", audit ? "all candidates" : enabled);
        } catch (IOException | RuntimeException e) {
            LOG.warn("Exile Compat: could not read {}; nothing is pruned", file, e);
            return Table.EMPTY;
        }
        return new Table(out, crops);
    }
}
