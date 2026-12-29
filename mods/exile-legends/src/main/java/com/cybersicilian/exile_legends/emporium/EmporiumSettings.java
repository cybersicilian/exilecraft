package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.skills.SkillLevels;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.emporium.Oddments.PoolItem;
import com.cybersicilian.exile_legends.emporium.Oddments.Tables;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The Emporium's data, under {@code exile/emporium/}: {@code settings.json} (how likely a door is, from which act,
 * how long a ban lasts, Rhev's markup), {@code oddments.json} (the quirk tables) and {@code pool.json} (every
 * obtainable item and its act, written from the progression ledger by {@code tools/emporium/pool.py}).
 */
public final class EmporiumSettings extends SimpleJsonResourceReloadListener {
    public static final EmporiumSettings INSTANCE = new EmporiumSettings();

    /** The numbers; the defaults stand when a file is missing. */
    public record Settings(double chancePerDoor, double flamingoFactor, double flamingoRange, int firstAct,
                           int banDays, double markup, long floorCopper, int curiosPerVisit, long curioCopper,
                           List<String> curios) {
        static final Settings DEFAULT = new Settings(0.02, 4.0, 32, 1, 90, 3.0, 5, 1, 450,
                List.of("exile_legends:lawn_flamingo", "exile_legends:disco_ball", "exile_legends:kazoo"));
    }

    private volatile Map<String, String> prices = Map.of();

    static String price(String id, String fallback) { return INSTANCE.prices.getOrDefault(id, fallback); }

    private volatile Settings settings = Settings.DEFAULT;
    private volatile Tables tables = Tables.EMPTY;
    private volatile List<PoolItem> pool = List.of();
    private volatile Map<String, Integer> firstActs = Map.of();

    private EmporiumSettings() { super(new Gson(), "exile/emporium"); }

    public static Settings settings() { return INSTANCE.settings; }

    public static Tables tables() { return INSTANCE.tables; }

    public static List<PoolItem> pool() { return INSTANCE.pool; }

    /** Act from the generated progression ledger. New equipment with no entry joins the final act. */
    public static int firstAct(ResourceLocation item) {
        return INSTANCE.firstActs.getOrDefault(item.toString(), 10);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, String> cards = new java.util.HashMap<>();
        Settings s = Settings.DEFAULT;
        Tables t = Tables.EMPTY;
        List<PoolItem> p = new ArrayList<>();
        List<String> excluded = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> f : files.entrySet()) {
            JsonObject o = f.getValue().getAsJsonObject();
            switch (f.getKey().getPath()) {
                case "prices" -> o.entrySet().forEach(e -> cards.put(e.getKey(), e.getValue().getAsString()));
                case "settings" -> s = settings(o);
                case "oddments" -> {
                    t = tables(o);
                    if (o.has("exclude")) excluded.addAll(strings(o.getAsJsonArray("exclude")));
                }
                case "pool" -> o.entrySet().forEach(e -> p.add(new PoolItem(e.getKey(), e.getValue().getAsInt())));
                default -> { }
            }
        }
        prices = Map.copyOf(cards);
        settings = s;
        tables = t;
        pool = Oddments.stock(p, excluded);
        firstActs = p.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                PoolItem::id, PoolItem::act, Math::min));
        ExileLegends.LOG.info("Emporium: {} oddments in the pool, {} quirk names", pool.size(), t.names().size());
    }

    private static Settings settings(JsonObject o) {
        Settings d = Settings.DEFAULT;
        return new Settings(GsonHelper.getAsDouble(o, "chance_per_door", d.chancePerDoor()),
                GsonHelper.getAsDouble(o, "flamingo_factor", d.flamingoFactor()),
                GsonHelper.getAsDouble(o, "flamingo_range", d.flamingoRange()),
                GsonHelper.getAsInt(o, "first_act", d.firstAct()),
                GsonHelper.getAsInt(o, "ban_days", d.banDays()),
                GsonHelper.getAsDouble(o, "markup", d.markup()),
                GsonHelper.getAsLong(o, "floor_copper", d.floorCopper()),
                GsonHelper.getAsInt(o, "curios_per_visit", d.curiosPerVisit()),
                GsonHelper.getAsLong(o, "curio_copper", d.curioCopper()),
                o.has("curios") ? strings(o.getAsJsonArray("curios")) : d.curios());
    }

    private static Tables tables(JsonObject o) {
        Tables d = Tables.EMPTY;
        List<Integer> counts = new ArrayList<>();
        if (o.has("odd_counts")) o.getAsJsonArray("odd_counts").forEach(e -> counts.add(e.getAsInt()));
        return new Tables(GsonHelper.getAsInt(o, "lots", d.lots()),
                GsonHelper.getAsDouble(o, "enchant_chance", d.enchantChance()),
                GsonHelper.getAsDouble(o, "name_chance", d.nameChance()),
                GsonHelper.getAsDouble(o, "provenance_chance", d.provenanceChance()),
                GsonHelper.getAsDouble(o, "next_act_chance", d.nextActChance()),
                GsonHelper.getAsInt(o, "max_enchant_level", d.maxEnchantLevel()),
                o.has("enchantments") ? strings(o.getAsJsonArray("enchantments")) : d.enchantments(),
                o.has("names") ? strings(o.getAsJsonArray("names")) : d.names(),
                o.has("owners") ? strings(o.getAsJsonArray("owners")) : d.owners(),
                o.has("places") ? strings(o.getAsJsonArray("places")) : d.places(),
                o.has("provenances") ? strings(o.getAsJsonArray("provenances")) : d.provenances(),
                counts.isEmpty() ? d.oddCounts() : List.copyOf(counts),
                GsonHelper.getAsDouble(o, "knack_chance", d.knackChance()),
                GsonHelper.getAsInt(o, "max_knack_levels", d.maxKnackLevels()),
                o.has("skills") ? strings(o.getAsJsonArray("skills")) : SkillLevels.skills());
    }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        a.forEach(e -> out.add(e.getAsString()));
        return List.copyOf(out);
    }
}
