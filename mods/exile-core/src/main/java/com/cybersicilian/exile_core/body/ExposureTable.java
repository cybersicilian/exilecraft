package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Where sickness exposure comes from (Design tab: Sickness): {@code data/<ns>/exile/exposure/*.json}, each
 * <pre>{ "sources": [ { "sickness": "lung_sickness", "trigger": "near", "blocks": "#exile_core:exposure/smoke",
 *     "radius": 8, "amount": 0.0015, "protected_by": "#exile_core:respirators", "protection": 0.9 } ] }</pre>
 * Triggers: {@code near} adds {@code amount} each second while a matching block entity is within {@code radius}
 * (machines and furnaces are block entities; plain blocks are not scanned); {@code breaking} adds it per block broken,
 * only out of the sky when {@code underground} is true (mining dust); {@code using} adds it per right-click on a
 * matching block (working an Arcana machine). Worn armour in {@code protected_by} cuts it by {@code protection}.
 */
public final class ExposureTable extends SimpleJsonResourceReloadListener {
    public static final ExposureTable INSTANCE = new ExposureTable();

    public enum Trigger { NEAR, BREAKING, USING }

    public record Source(Sickness sickness, Trigger trigger, TagKey<Block> blocks, int radius, double amount,
                         boolean underground, TagKey<Item> protectedBy, double protection) {}

    private final List<Source> sources = new ArrayList<>();

    private ExposureTable() { super(new Gson(), "exile/exposure"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        sources.clear();
        files.forEach((file, json) -> {
            for (JsonElement e : GsonHelper.getAsJsonArray(json.getAsJsonObject(), "sources")) {
                try {
                    sources.add(parse(e.getAsJsonObject()));
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad exposure source in {}: {}", file, ex.getMessage());
                }
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} sickness exposure sources", sources.size());
    }

    static Source parse(JsonObject o) {
        String id = GsonHelper.getAsString(o, "sickness");
        Sickness s = Sickness.byId(id).orElseThrow(() -> new IllegalArgumentException("unknown sickness " + id));
        Trigger t = Trigger.valueOf(GsonHelper.getAsString(o, "trigger").toUpperCase(Locale.ROOT));
        TagKey<Item> shield = o.has("protected_by") ? TagKey.create(Registries.ITEM, tagId(GsonHelper.getAsString(o, "protected_by"))) : null;
        return new Source(s, t, TagKey.create(Registries.BLOCK, tagId(GsonHelper.getAsString(o, "blocks"))),
                GsonHelper.getAsInt(o, "radius", 0), GsonHelper.getAsDouble(o, "amount"),
                GsonHelper.getAsBoolean(o, "underground", false), shield, GsonHelper.getAsDouble(o, "protection", 0));
    }

    private static ResourceLocation tagId(String s) {
        if (!s.startsWith("#")) throw new IllegalArgumentException("expected a #tag, got " + s);
        return ResourceLocation.parse(s.substring(1));
    }

    public List<Source> sources(Trigger trigger) {
        List<Source> out = new ArrayList<>();
        for (Source s : sources) if (s.trigger() == trigger) out.add(s);
        return out;
    }

    /** The largest {@code near} radius, so the scan looks no further than it must. */
    public int maxRadius() {
        int r = 0;
        for (Source s : sources) if (s.trigger() == Trigger.NEAR) r = Math.max(r, s.radius());
        return r;
    }
}
