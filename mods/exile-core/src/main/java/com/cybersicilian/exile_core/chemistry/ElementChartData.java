package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.alchemy.AlchemyIngredient;
import com.cybersicilian.exile.rules.alchemy.Vec2;
import com.cybersicilian.exile.rules.chemistry.ElementChart;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyTables;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/**
 * The Chemist's Chart as data ({@code exile/element_chart/*.json}, #1122): for each element, the items that isolate
 * it, the dusts the bench flame names it from, the items that only glimpse it, its flame and its brew-map salt. Item
 * keys are ids or {@code #tags}, as the alchemy tables write them; keys naming nothing simply never match, so an element
 * whose items aren't registered yet (Starglass, #948) waits without an error. Later files add or replace elements.
 */
public final class ElementChartData extends SimpleJsonResourceReloadListener {
    public static final ElementChartData INSTANCE = new ElementChartData();

    /**
     * One element's data.
     *
     * @param flame its flame as particles: a coloured dust, or a plain particle for a flame with no colour
     * @param skills what isolating it and its first flame train
     */
    public record Entry(String symbol, Keys canonical, Keys flameItems, Keys glimpse, ParticleOptions flame, List<Skill> skills) {
        public boolean isolates(ItemStack s) { return canonical.matches(s); }

        /** Whether the flame reads this element from {@code s}: a flame dust, a canonical form, or a glimpse item. */
        public boolean burns(ItemStack s) { return isolates(s) || flameItems.matches(s) || glimpse.matches(s); }
    }

    /** Item keys parsed once: ids and {@code #tags}. A key naming nothing never matches. */
    public record Keys(Set<ResourceLocation> ids, List<TagKey<Item>> tags) {
        static Keys of(List<String> keys) {
            Set<ResourceLocation> ids = new HashSet<>();
            List<TagKey<Item>> tags = new ArrayList<>();
            for (String k : keys) {
                ResourceLocation id = ResourceLocation.tryParse(k.startsWith("#") ? k.substring(1) : k);
                if (id == null) throw new IllegalArgumentException("bad item key " + k);
                if (k.startsWith("#")) tags.add(TagKey.create(Registries.ITEM, id));
                else ids.add(id);
            }
            return new Keys(Set.copyOf(ids), List.copyOf(tags));
        }

        public boolean matches(ItemStack s) {
            if (s.isEmpty()) return false;
            if (!ids.isEmpty() && ids.contains(BuiltInRegistries.ITEM.getKey(s.getItem()))) return true;
            for (TagKey<Item> t : tags) if (s.is(t)) return true;
            return false;
        }
    }

    private static volatile ElementChart chart = new ElementChart(List.of());
    private static volatile Map<String, Entry> entries = Map.of();
    private static volatile double isolateXp = 50, flameXp = 8, patchRadius = 2.5;

    private ElementChartData() { super(new Gson(), "exile/element_chart"); }

    public static ElementChart chart() { return chart; }

    public static Map<String, Entry> entries() { return entries; }

    public static double isolateXp() { return isolateXp; }

    public static double flameXp() { return flameXp; }

    public static double patchRadius() { return patchRadius; }

    /** The element whose flame {@code s} shows, first in Chart order, or null. */
    @Nullable
    public static Entry flameOf(ItemStack s) {
        if (s.isEmpty()) return null;
        for (Entry e : entries.values()) if (e.burns(s)) return e;
        return null;
    }

    /**
     * Where a salt ingredient lands on the plan, fully ground from the centre, or null when the brew tables don't have
     * it. Fog clears by plan position, so a salt's rise or sink (#1219) doesn't move its patch.
     */
    @Nullable
    public static Vec2 landing(String salt) {
        AlchemyIngredient i = AlchemyTables.ingredient(salt);
        return i == null ? null : i.end().flat();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, Entry> es = new LinkedHashMap<>();
        Map<String, ElementChart.Element> els = new LinkedHashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                if (o.has("isolate_xp")) isolateXp = o.get("isolate_xp").getAsDouble();
                if (o.has("flame_xp")) flameXp = o.get("flame_xp").getAsDouble();
                if (o.has("patch_radius")) patchRadius = o.get("patch_radius").getAsDouble();
                for (Map.Entry<String, JsonElement> en : o.getAsJsonObject("elements").entrySet()) {
                    JsonObject e = en.getValue().getAsJsonObject();
                    String sym = en.getKey();
                    List<Skill> skills = new ArrayList<>();
                    JsonElement sk = e.get("skill");
                    if (sk == null) skills.add(Skill.named("chemistry"));
                    else if (sk.isJsonArray()) sk.getAsJsonArray().forEach(x -> skills.add(Skill.named(x.getAsString())));
                    else skills.add(Skill.named(sk.getAsString()));
                    es.put(sym, new Entry(sym, Keys.of(strings(e, "canonical")), Keys.of(strings(e, "flame")), Keys.of(strings(e, "glimpse")),
                            flame(e), List.copyOf(skills)));
                    els.put(sym, new ElementChart.Element(sym, e.has("fantasy") && e.get("fantasy").getAsBoolean(),
                            e.has("salt") ? e.get("salt").getAsString() : null));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.warn("Element chart {}: {}", file, ex.getMessage());
            }
        });
        entries = Collections.unmodifiableMap(es);
        chart = new ElementChart(els.values());
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (o.has(key)) for (JsonElement e : o.getAsJsonArray(key)) out.add(e.getAsString());
        return List.copyOf(out);
    }

    /** A coloured dust for {@code "colour": "RRGGBB"}, else the named plain particle, else a plain flame. */
    private static ParticleOptions flame(JsonObject e) {
        if (e.has("colour")) {
            int c = Integer.parseInt(e.get("colour").getAsString(), 16);
            return new DustParticleOptions(new Vector3f((c >> 16 & 0xFF) / 255f, (c >> 8 & 0xFF) / 255f, (c & 0xFF) / 255f), 1.0f);
        }
        if (e.has("particle")) {
            ResourceLocation id = ResourceLocation.tryParse(e.get("particle").getAsString());
            if (id != null && BuiltInRegistries.PARTICLE_TYPE.get(id) instanceof SimpleParticleType p) return p;
        }
        return ParticleTypes.FLAME;
    }
}
