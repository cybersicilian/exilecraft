package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * A building a town can raise, stage by stage (#2508, #1925): {@code data/<ns>/command_blueprints/<style>/<id>.json},
 * written by {@code tools/millenaire/convert.py} from Millénaire's staged plans or by hand. Each variant is one shape
 * of the building; each stage holds only what it changes (a structure file under {@code structure/}), so stage 1
 * upgrades a finished stage 0 in place. Points are the spots the building's people use (work, stall, store, door).
 * The district says where a town puts it ({@code DistrictKind} ids); trades are Exile Commons trade ids it houses.
 * The icon is an item id the post's template tray draws it by ({@code ""}: none); those under {@code stamp/} are the
 * pack's catalogue a commander stamps from the post ({@link Stamps}, #1925). A wing (Millénaire's sub-building) names
 * the building it is part of in {@code wingOf} ({@code ""}: it stands alone); its plan is laid over that building's, so
 * by itself it has no walls or door of its own.
 */
public record Blueprint(ResourceLocation id, String style, String district, int maxCount, List<String> trades,
                        Set<String> tags, List<Variant> variants, String icon, String wingOf) {

    /** One shape of the building: its facing in the plan (Millénaire's 0-3) and its stages in order. */
    public record Variant(String name, int orientation, Set<String> tags, List<Stage> stages) {
        public Optional<Stage> stage(int n) {
            return n >= 0 && n < stages.size() ? Optional.of(stages.get(n)) : Optional.empty();
        }
    }

    /**
     * One stage: its act (the latest ledger act among its blocks, {@code tools/millenaire/acts.py}; 0 when unstated),
     * structure, size (x, y, z), growth priority, how far below the ground its first layer sits ({@code ground}, usually
     * -1: the floor replaces the topsoil), beds it holds, its tags and conditions, and points.
     */
    public record Stage(int n, int act, ResourceLocation structure, BlockPos size, int priority, int ground, int beds,
                        Set<String> tags, Set<String> clearTags, Set<String> requiredTags,
                        Set<String> forbiddenVillageTags, Set<String> requiredVillageTags, List<Point> points) {
    }

    /** A spot in the plan a building's people use, in plan coordinates. */
    public record Point(String kind, BlockPos pos, String facing) {
    }

    /** Whether it is a building of its own rather than a wing of another. */
    public boolean standsAlone() {
        return wingOf.isEmpty();
    }

    public Optional<Variant> variant(String name) {
        return variants.stream().filter(v -> v.name.equals(name)).findFirst();
    }

    /** The growth trade a storehouse counts as (#3340). */
    public static final String STOREHOUSE = "storehouse";
    /**
     * Each style's buildings that hold its goods: its markets, bazaar and guild house (their plans are mostly stores and
     * stalls), and the pack's own storehouse stamp. By id path, as the converted data names them.
     */
    static final Set<String> STOREHOUSES = Set.of("norman/guildhouse", "byzantines/market", "seljuk/market", "seljuk/gmarket",
            "japanese/japanesemarket", "mayan/mayanmarket", "inuits/market", "indian/bazaar", "stamp/storehouse");

    /** The growth trade a bathhouse counts as (#3340). */
    public static final String BATHHOUSE = "bathhouse";
    /** Each style's buildings whose rooms read as a Bathhouse (the onsen and the hamam, fitted in #3217). */
    static final Set<String> BATHHOUSES = Set.of("japanese/bath", "seljuk/hamambath");

    /** A stage as the growth rules see it. */
    public VillageGrowth.Stage growth(Variant v, Stage s) {
        Set<String> tags = new LinkedHashSet<>(this.tags);
        tags.addAll(v.tags());
        tags.addAll(s.tags());
        Set<String> works = new LinkedHashSet<>(trades);
        // A style's market or warehouse is a storehouse to growth: a town whose stores are full weighs it as it weighs a
        // trade it is short of (#3340; Ian 2026-12-11, physical stockpiles and storehouses).
        if (STOREHOUSES.contains(id.getPath())) works.add(STOREHOUSE);
        // A town grown past a hamlet without baths wants its style's bathhouse the same way (#3340).
        if (BATHHOUSES.contains(id.getPath())) works.add(BATHHOUSE);
        return new VillageGrowth.Stage(id.toString(), v.name(), s.n(), s.priority(), s.beds(), Set.copyOf(works),
                Set.copyOf(tags), s.requiredTags(), s.forbiddenVillageTags(), s.requiredVillageTags());
    }

    /** Reads one blueprint file; throws on a malformed one (the loader logs and skips it). */
    public static Blueprint parse(ResourceLocation id, JsonObject o) {
        List<Variant> variants = new ArrayList<>();
        for (JsonElement ve : o.getAsJsonArray("variants")) {
            JsonObject v = ve.getAsJsonObject();
            List<Stage> stages = new ArrayList<>();
            for (JsonElement se : v.getAsJsonArray("stages")) stages.add(stage(se.getAsJsonObject()));
            stages.sort(java.util.Comparator.comparingInt(Stage::n));
            for (int i = 0; i < stages.size(); i++) {
                if (stages.get(i).n() != i) throw new IllegalArgumentException("stage " + i + " missing in variant " + v.get("variant"));
            }
            variants.add(new Variant(v.get("variant").getAsString(), intOr(v, "orientation", 0), strings(v, "tags"), List.copyOf(stages)));
        }
        if (variants.isEmpty()) throw new IllegalArgumentException("no variants");
        return new Blueprint(id, str(o, "style", id.getNamespace()), str(o, "district", "residential"), intOr(o, "max_count", 0),
                List.copyOf(strings(o, "trades")), strings(o, "tags"), List.copyOf(variants), str(o, "icon", ""), str(o, "sub_of", ""));
    }

    private static Stage stage(JsonObject s) {
        JsonArray size = s.getAsJsonArray("size");
        List<Point> points = new ArrayList<>();
        if (s.has("points")) {
            for (JsonElement pe : s.getAsJsonArray("points")) {
                JsonObject p = pe.getAsJsonObject();
                JsonArray at = p.getAsJsonArray("pos");
                points.add(new Point(p.get("kind").getAsString(), new BlockPos(at.get(0).getAsInt(), at.get(1).getAsInt(), at.get(2).getAsInt()),
                        str(p, "facing", "")));
            }
        }
        return new Stage(s.get("stage").getAsInt(), intOr(s, "act", 0), ResourceLocation.parse(s.get("structure").getAsString()),
                new BlockPos(size.get(0).getAsInt(), size.get(1).getAsInt(), size.get(2).getAsInt()),
                intOr(s, "priority", 1), intOr(s, "ground", 0), intOr(s, "beds", 0), strings(s, "tags"), strings(s, "clear_tags"),
                strings(s, "required_tags"), strings(s, "forbidden_village_tags"), strings(s, "required_village_tags"), List.copyOf(points));
    }

    static Set<String> strings(JsonObject o, String key) {
        Set<String> out = new LinkedHashSet<>();
        if (o.has(key) && o.get(key).isJsonArray()) for (JsonElement e : o.getAsJsonArray(key)) out.add(e.getAsString());
        return Set.copyOf(out);
    }

    static int intOr(JsonObject o, String key, int or) {
        return o.has(key) ? o.get(key).getAsInt() : or;
    }

    static String str(JsonObject o, String key, String or) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : or;
    }
}
