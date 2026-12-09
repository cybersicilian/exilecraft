package com.cybersicilian.exile_core.explosive;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * The charges' numbers from {@code data/<ns>/exile/explosives/*.json}: {@code {"charges": {"<id>": {"fuse": ticks,
 * "size": n, "speed": n}}}}, any field left out keeping {@link ChargeKind}'s default. Later files win per charge.
 */
public final class ChargeTable extends SimpleJsonResourceReloadListener {
    public static final ChargeTable LISTENER = new ChargeTable();
    private static final Logger LOG = LogUtils.getLogger();

    private record Tune(int fuse, float size, float speed) {}

    private static volatile Map<ChargeKind, Tune> tunes = Map.of();

    private ChargeTable() {
        super(new Gson(), "exile/explosives");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ChargeKind, Tune> out = new EnumMap<>(ChargeKind.class);
        files.forEach((file, json) -> {
            JsonObject charges = GsonHelper.getAsJsonObject(json.getAsJsonObject(), "charges", new JsonObject());
            for (var e : charges.entrySet()) {
                ChargeKind k = ChargeKind.byId(e.getKey());
                if (k == null || !e.getValue().isJsonObject()) {
                    LOG.warn("{}: no charge called {}", file, e.getKey());
                    continue;
                }
                JsonObject o = e.getValue().getAsJsonObject();
                out.put(k, new Tune(Math.max(1, GsonHelper.getAsInt(o, "fuse", k.fuse)),
                        Math.max(0, GsonHelper.getAsFloat(o, "size", k.size)), GsonHelper.getAsFloat(o, "speed", k.speed)));
            }
        });
        tunes = out;
    }

    public static int fuse(ChargeKind k) {
        Tune t = tunes.get(k);
        return t == null ? k.fuse : t.fuse();
    }

    public static float size(ChargeKind k) {
        Tune t = tunes.get(k);
        return t == null ? k.size : t.size();
    }

    public static float speed(ChargeKind k) {
        Tune t = tunes.get(k);
        return t == null ? k.speed : t.speed();
    }
}
