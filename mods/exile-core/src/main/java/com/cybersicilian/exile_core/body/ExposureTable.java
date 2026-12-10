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
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Where sickness exposure comes from (Design tab: Sickness): {@code data/<ns>/exile/exposure/*.json}, each
 * <pre>{ "sources": [ { "sickness": "lung_sickness", "trigger": "near", "blocks": "#exile_core:exposure/smoke",
 *     "radius": 8, "amount": 0.0015, "protected_by": "#exile_core:respirators", "protection": 0.9 } ] }</pre>
 * Triggers: {@code near} adds {@code amount} each second while a matching block entity is within {@code radius}
 * (machines and furnaces are block entities; plain blocks are not scanned); {@code breaking} adds it per block broken,
 * only out of the sky when {@code underground} is true (mining dust); {@code using} adds it per right-click on a
 * matching block (working an Arcana machine); {@code radiating} treats {@code amount} as a source's activity: each
 * matching block entity within {@code radius} adds a dose each second that falls with the square of the distance and
 * halves through every block between (three times through {@code #exile_core:radiation_shielding} blocks; rule
 * {@code Radiation}, #875); {@code area} adds it each second while the player stands in a place, matched by biome tag,
 * dimension, depth band, light, pollution, the open sky under a storm and a roof overhead ({@link AreaExposure}, #1169;
 * it names no {@code blocks}); {@code carried} adds it each second for every item of the {@code items} tag the player
 * carries, counted to a stack (64), so a pocket of enriched uranium doses its bearer (#2523; it names no {@code blocks}).
 * A {@code carried} source may name a {@code "state"}: an id registered with {@link SicknessSources#carriedState}, a
 * measure of the stack's own state from 0 to 1 that weighs each item, so a spent fuel rod doses more than a fresh one
 * (#2821). A state nobody registered weighs nothing: the row sleeps without its mod.
 * {@code effect} stands the body's exposure in for another mod's status effect (#2953): each effect of the
 * {@code effects} tag that would have reached the player doses {@code amount} each second per level for as long as it
 * would have lasted ({@link EffectExposure}; it names no {@code blocks}). List the tag in
 * {@code #exile_core:exposure/redirected} too, so the effect itself never lands on a player and never shows.
 * Worn armour in {@code protected_by} cuts it by {@code protection}.
 */
public final class ExposureTable extends SimpleJsonResourceReloadListener {
    public static final ExposureTable INSTANCE = new ExposureTable();

    public enum Trigger { NEAR, BREAKING, USING, RADIATING, AREA, CARRIED, EFFECT }

    /**
     * One exposure source; {@code blocks} is null for an {@code area}, {@code carried} or {@code effect} source,
     * {@code where} for every source but {@code area}, {@code items} for every source but {@code carried}, and
     * {@code effects} for every source but {@code effect}; {@code state} is null unless a {@code carried} source weighs
     * its items by their state (#2821).
     */
    public record Source(Sickness sickness, Trigger trigger, TagKey<Block> blocks, int radius, double amount,
                         boolean underground, TagKey<Item> protectedBy, double protection, AreaExposure.Where where,
                         TagKey<Item> items, ResourceLocation state, TagKey<MobEffect> effects) {
        /** A source that stands in for no status effect (every trigger but {@code effect}). */
        public Source(Sickness sickness, Trigger trigger, TagKey<Block> blocks, int radius, double amount,
                      boolean underground, TagKey<Item> protectedBy, double protection, AreaExposure.Where where,
                      TagKey<Item> items, ResourceLocation state) {
            this(sickness, trigger, blocks, radius, amount, underground, protectedBy, protection, where, items, state, null);
        }

        /** A source that weighs every item alike (no {@code state}). */
        public Source(Sickness sickness, Trigger trigger, TagKey<Block> blocks, int radius, double amount,
                      boolean underground, TagKey<Item> protectedBy, double protection, AreaExposure.Where where,
                      TagKey<Item> items) {
            this(sickness, trigger, blocks, radius, amount, underground, protectedBy, protection, where, items, null);
        }
    }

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
        boolean area = t == Trigger.AREA;
        boolean carried = t == Trigger.CARRIED;
        boolean effect = t == Trigger.EFFECT;
        TagKey<Block> blocks = area || carried || effect ? null : TagKey.create(Registries.BLOCK, tagId(GsonHelper.getAsString(o, "blocks")));
        TagKey<Item> items = carried ? TagKey.create(Registries.ITEM, tagId(GsonHelper.getAsString(o, "items"))) : null;
        TagKey<MobEffect> effects = effect ? TagKey.create(Registries.MOB_EFFECT, tagId(GsonHelper.getAsString(o, "effects"))) : null;
        return new Source(s, t, blocks, GsonHelper.getAsInt(o, "radius", 0), GsonHelper.getAsDouble(o, "amount"),
                GsonHelper.getAsBoolean(o, "underground", false), shield, GsonHelper.getAsDouble(o, "protection", 0),
                area ? AreaExposure.parse(o) : null, items,
                carried && o.has("state") ? ResourceLocation.parse(GsonHelper.getAsString(o, "state")) : null, effects);
    }

    static ResourceLocation tagId(String s) {
        if (!s.startsWith("#")) throw new IllegalArgumentException("expected a #tag, got " + s);
        return ResourceLocation.parse(s.substring(1));
    }

    public List<Source> sources(Trigger trigger) {
        List<Source> out = new ArrayList<>();
        for (Source s : sources) if (s.trigger() == trigger) out.add(s);
        return out;
    }

    /** The largest {@code near} radius, so the scan looks no further than it must. */
    public int maxRadius() { return maxRadius(Trigger.NEAR); }

    /** The largest radius of a scanning trigger's sources. */
    public int maxRadius(Trigger trigger) {
        int r = 0;
        for (Source s : sources) if (s.trigger() == trigger) r = Math.max(r, s.radius());
        return r;
    }
}
