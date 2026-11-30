package com.cybersicilian.exile_command.role;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Which role a unit starts with: {@code data/<ns>/command_roles/*.json}, each
 * {@code {"entity": "<id>", "default": "<role>", "by_profession": {"<profession>": "<role>"}}}. Files merge in load
 * order, later ones winning per entity and profession. An entity with no file is a civilian.
 */
public final class RoleDefaults extends SimpleJsonResourceReloadListener {
    public static final RoleDefaults INSTANCE = new RoleDefaults();
    private static final Logger LOG = LogUtils.getLogger();

    /** One entity's defaults. */
    public record Entry(RoleKind fallback, Map<String, RoleKind> byProfession) {
        public RoleKind of(Optional<String> profession) {
            return profession.map(p -> byProfession.getOrDefault(p, fallback)).orElse(fallback);
        }
    }

    private volatile Map<String, Entry> byEntity = Map.of();

    private RoleDefaults() {
        super(new com.google.gson.Gson(), "command_roles");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, RoleKind> fallbacks = new HashMap<>();
        Map<String, Map<String, RoleKind>> professions = new HashMap<>();
        files.forEach((rl, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                String entity = o.get("entity").getAsString();
                if (o.has("default")) fallbacks.put(entity, parse(o.get("default").getAsString(), rl));
                if (o.has("by_profession")) {
                    Map<String, RoleKind> m = professions.computeIfAbsent(entity, k -> new HashMap<>());
                    o.getAsJsonObject("by_profession").entrySet()
                            .forEach(e -> m.put(e.getKey(), parse(e.getValue().getAsString(), rl)));
                }
            } catch (RuntimeException e) {
                LOG.error("Command roles {} skipped: {}", rl, e.getMessage());
            }
        });
        Map<String, Entry> next = new HashMap<>();
        for (String entity : union(fallbacks, professions)) {
            next.put(entity, new Entry(fallbacks.getOrDefault(entity, RoleKind.CIVILIAN),
                    Map.copyOf(professions.getOrDefault(entity, Map.of()))));
        }
        byEntity = Map.copyOf(next);
    }

    private static RoleKind parse(String name, ResourceLocation file) {
        RoleKind r = RoleKind.byName(name, null);
        if (r == null) throw new IllegalArgumentException("unknown role " + name + " in " + file);
        return r;
    }

    private static java.util.Set<String> union(Map<String, ?> a, Map<String, ?> b) {
        java.util.Set<String> s = new java.util.HashSet<>(a.keySet());
        s.addAll(b.keySet());
        return s;
    }

    /** The starting role for an entity type id with this profession (empty when it has none). */
    public RoleKind of(String entity, Optional<String> profession) {
        Entry e = byEntity.get(entity);
        return e == null ? RoleKind.CIVILIAN : e.of(profession);
    }
}
