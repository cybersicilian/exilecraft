package com.cybersicilian.exile_core.world.locality;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;

/**
 * What a place can build with, as data (Ian, 2026-12-19: "Structures should generate with materials that are reasonably
 * accessible to where the structure is, unless it is a particularly wealthy structure and can bring in more 'exotic'
 * materials"; docs/material-locality.md). Plain Java (Gson only), so the tests run without Minecraft.
 *
 * <ul>
 *   <li><b>Families</b>: a material and its cuts, each under a shape key ({@code block}, {@code stairs},
 *   {@code polished_slab}, {@code planks}, {@code fence} ...). A wood family is written as its stem
 *   ({@code "minecraft:spruce"}) and its cuts are named from it; a stone family lists its members. A family is
 *   {@code anywhere} (cobblestone, fired brick) or local only to the regions that list it; a {@code luxury} family
 *   (quartz, purpur, prismarine, precious blocks) comes only to a wealthy builder. {@code becomes} sends a family to
 *   the other kind when it is replaced (copper cladding becomes timber).</li>
 *   <li><b>Regions</b>, matched in file order against the biome ({@code #tag} or id): the woods and stones found there,
 *   most used first.</li>
 *   <li><b>Wealth</b> tiers: how much of a piece a non-local family may make and still stay (an accent), and whether
 *   luxury may come at all. The bulk is always local.</li>
 *   <li><b>Templates</b>: which structures are judged (template id prefixes; the longest wins) and their wealth.</li>
 *   <li><b>Traditions</b>: the regions each Wayworks building tradition is at home in.</li>
 * </ul>
 */
public record LocalityTable(String defaultRegion, String defaultWealth, Map<String, Region> regions,
                            Map<String, Family> families, Map<String, Wealth> wealth, List<TemplateRule> templates,
                            Map<String, List<String>> traditions, Map<String, Member> members) {

    public static final LocalityTable EMPTY = new LocalityTable("", "", Map.of(), Map.of(), Map.of(), List.of(), Map.of(), Map.of());

    public enum Kind { WOOD, STONE }

    /** A region: the biome matchers that place it and its local families, most used first. */
    public record Region(String name, List<String> biomes, List<String> woods, List<String> stones, Set<String> also,
                         int rockAt) {
        /** A region with no country rock slot. */
        public Region(String name, List<String> biomes, List<String> woods, List<String> stones, Set<String> also) {
            this(name, biomes, woods, stones, also, -1);
        }

        /**
         * This region on its country rock: {@code family} moved to place {@link #rockAt} in its stones (#3632), so a
         * town builds with the rock under it. Unchanged where the region takes no rock ({@code rock_at} -1, the deep,
         * the Nether) or the rock is null.
         */
        public Region withRock(@Nullable String family) {
            if (family == null || rockAt < 0) return this;
            int existing = stones.indexOf(family);
            if (existing >= 0 && existing <= rockAt) return this;
            List<String> out = new ArrayList<>(stones);
            out.remove(family);
            out.add(Math.min(rockAt, out.size()), family);
            return new Region(name, biomes, woods, List.copyOf(out), also, rockAt);
        }

        public boolean local(Family f) {
            return f.anywhere() || woods.contains(f.name()) || stones.contains(f.name()) || also.contains(f.name());
        }

        public List<String> of(Kind kind) {
            return kind == Kind.WOOD ? woods : stones;
        }
    }

    /** A family: its kind, cuts by shape key, and what it is to a builder. */
    public record Family(String name, Kind kind, boolean anywhere, boolean luxury, Kind becomes, Map<String, String> cuts) {
        /** The ids cut to shape {@code key} (its own spelling, then any {@code key~...}), in file order. */
        public List<String> ids(String key) {
            List<String> out = new ArrayList<>();
            cuts.forEach((k, id) -> {
                if (base(k).equals(key)) out.add(id);
            });
            return out;
        }
    }

    /** A cut's shape key without its spelling ({@code cut~oxidized_} is {@code cut}). */
    public static String base(String key) {
        int at = key.indexOf('~');
        return at < 0 ? key : key.substring(0, at);
    }

    /** Exact furnishing replacements take precedence over wood species and the budget for imported accents. */
    public record Wealth(String name, double accentShare, boolean luxury, Map<String, String> furnishings) {
        public Wealth(String name, double accentShare, boolean luxury) {
            this(name, accentShare, luxury, Map.of());
        }

        public @Nullable String furnishing(String source, Predicate<String> available) {
            String target = furnishings.get(source);
            return target != null && available.test(target) ? target : null;
        }
    }

    /** Templates whose id starts with {@code prefix} are judged, at {@code wealth} (null: the default). */
    public record TemplateRule(String prefix, @Nullable String wealth) {
    }

    /** A block as a cut of a family. */
    public record Member(String family, String key) {
    }

    /**
     * The cuts of a wood stem: shape key, then its id from the stem's namespace and name. A key after {@code ~} is a
     * second spelling of the same shape (a nether stem's {@code _stem} for {@code _log}).
     */
    private static final String[][] WOOD_CUTS = {
            {"planks", "%s:%s_planks"}, {"log", "%s:%s_log"}, {"log~stem", "%s:%s_stem"}, {"wood", "%s:%s_wood"},
            {"wood~hyphae", "%s:%s_hyphae"}, {"stripped_log", "%s:stripped_%s_log"},
            {"stripped_log~stem", "%s:stripped_%s_stem"}, {"stripped_wood", "%s:stripped_%s_wood"},
            {"stripped_wood~hyphae", "%s:stripped_%s_hyphae"}, {"stairs", "%s:%s_stairs"}, {"slab", "%s:%s_slab"},
            {"fence", "%s:%s_fence"}, {"fence_gate", "%s:%s_fence_gate"}, {"door", "%s:%s_door"},
            {"trapdoor", "%s:%s_trapdoor"}, {"pressure_plate", "%s:%s_pressure_plate"}, {"button", "%s:%s_button"}};

    public static LocalityTable parse(List<JsonObject> files) {
        String defaultRegion = "", defaultWealth = "";
        Map<String, Region> regions = new LinkedHashMap<>();
        Map<String, Family> families = new LinkedHashMap<>();
        Map<String, Wealth> wealth = new LinkedHashMap<>();
        List<TemplateRule> templates = new ArrayList<>();
        Map<String, List<String>> traditions = new LinkedHashMap<>();
        for (JsonObject o : files) {
            if (o.has("default_region")) defaultRegion = o.get("default_region").getAsString();
            if (o.has("default_wealth")) defaultWealth = o.get("default_wealth").getAsString();
            if (o.has("woods")) o.getAsJsonObject("woods").entrySet().forEach(e -> families.put(e.getKey(), wood(e.getKey(), e.getValue())));
            if (o.has("stones")) o.getAsJsonObject("stones").entrySet().forEach(e -> families.put(e.getKey(), stone(e.getKey(), e.getValue().getAsJsonObject())));
            if (o.has("regions")) o.getAsJsonObject("regions").entrySet().forEach(e -> {
                JsonObject r = e.getValue().getAsJsonObject();
                regions.put(e.getKey(), new Region(e.getKey(), strings(r, "biomes"), strings(r, "woods"), strings(r, "stones"),
                        Set.copyOf(strings(r, "also")), r.has("rock_at") ? r.get("rock_at").getAsInt() : 0));
            });
            if (o.has("wealth")) o.getAsJsonObject("wealth").entrySet().forEach(e -> {
                JsonObject w = e.getValue().getAsJsonObject();
                Map<String, String> furnishings = new HashMap<>();
                if (w.has("furnishings")) {
                    JsonObject groups = w.getAsJsonObject("furnishings");
                    for (String target : groups.keySet()) {
                        for (String source : strings(groups, target)) {
                            if (furnishings.put(source, target) != null)
                                throw new IllegalArgumentException("Duplicate furnishing " + source + " in " + e.getKey());
                        }
                    }
                }
                wealth.put(e.getKey(), new Wealth(e.getKey(), w.has("accent_share") ? w.get("accent_share").getAsDouble() : 0,
                        w.has("luxury") && w.get("luxury").getAsBoolean(), Map.copyOf(furnishings)));
            });
            if (o.has("templates")) for (JsonElement t : o.getAsJsonArray("templates")) {
                JsonObject r = t.getAsJsonObject();
                templates.add(new TemplateRule(r.get("prefix").getAsString(), r.has("wealth") ? r.get("wealth").getAsString() : null));
            }
            if (o.has("traditions")) o.getAsJsonObject("traditions").entrySet().forEach(e -> {
                List<String> homes = new ArrayList<>();
                e.getValue().getAsJsonArray().forEach(h -> homes.add(h.getAsString()));
                traditions.put(e.getKey(), List.copyOf(homes));
            });
        }
        Map<String, Member> members = new HashMap<>();
        families.values().forEach(f -> f.cuts().forEach((key, id) -> members.putIfAbsent(id, new Member(f.name(), key))));
        return new LocalityTable(defaultRegion, defaultWealth, unmodifiable(regions), unmodifiable(families),
                unmodifiable(wealth), List.copyOf(templates), unmodifiable(traditions), Map.copyOf(members));
    }

    private static <K, V> Map<K, V> unmodifiable(Map<K, V> m) {
        return java.util.Collections.unmodifiableMap(new LinkedHashMap<>(m));   // kept in file order
    }

    private static Family wood(String stem, JsonElement spec) {
        JsonObject o = spec.isJsonObject() ? spec.getAsJsonObject() : new JsonObject();
        int colon = stem.indexOf(':');
        String ns = stem.substring(0, colon), name = stem.substring(colon + 1);
        Map<String, String> cuts = new LinkedHashMap<>();
        for (String[] cut : WOOD_CUTS) cuts.put(cut[0], String.format(cut[1], ns, name));
        if (o.has("cuts")) o.getAsJsonObject("cuts").entrySet().forEach(e -> cuts.put(e.getKey(), e.getValue().getAsString()));
        return new Family(stem, Kind.WOOD, flag(o, "anywhere"), flag(o, "luxury"), kind(o, Kind.WOOD), unmodifiable(cuts));
    }

    private static Family stone(String name, JsonObject o) {
        Map<String, String> cuts = new LinkedHashMap<>();
        List<String> prefixes = o.has("prefixes") ? strings(o, "prefixes") : List.of("");
        o.getAsJsonObject("cuts").entrySet().forEach(e -> {
            String id = e.getValue().getAsString();
            int colon = id.indexOf(':');
            for (String p : prefixes) {
                String key = p.isEmpty() ? e.getKey() : e.getKey() + "~" + p;   // a weathered cut is the same shape
                cuts.put(key, id.substring(0, colon + 1) + p + id.substring(colon + 1));
            }
        });
        return new Family(name, Kind.STONE, flag(o, "anywhere"), flag(o, "luxury"), kind(o, Kind.STONE), unmodifiable(cuts));
    }

    private static boolean flag(JsonObject o, String key) {
        return o.has(key) && o.get(key).getAsBoolean();
    }

    private static Kind kind(JsonObject o, Kind otherwise) {
        return o.has("becomes") ? Kind.valueOf(o.get("becomes").getAsString().toUpperCase(java.util.Locale.ROOT)) : otherwise;
    }

    private static List<String> strings(JsonObject o, String key) {
        if (!o.has(key)) return List.of();
        List<String> out = new ArrayList<>();
        JsonArray a = o.getAsJsonArray(key);
        a.forEach(e -> out.add(e.getAsString()));
        return List.copyOf(out);
    }

    // ---- Reads ----

    /** The cut a block id is, or null for a block no family names. */
    public @Nullable Member member(String id) {
        return members.get(id);
    }

    /** The stone family a country rock block is a cut of ({@code minecraft:smooth_basalt} is basalt); null for none. */
    public @Nullable String rockFamily(@Nullable String blockId) {
        Member m = blockId == null ? null : members.get(blockId);
        Family f = m == null ? null : families.get(m.family());
        return f != null && f.kind() == Kind.STONE && !f.anywhere() && !f.luxury() ? f.name() : null;
    }

    /** The first region one of whose biome matchers {@code matches} accepts; the default region otherwise. */
    public @Nullable Region region(Predicate<String> matches) {
        for (Region r : regions.values()) {
            for (String b : r.biomes()) {
                if (matches.test(b)) return r;
            }
        }
        return regions.get(defaultRegion);
    }

    /** The rule for a template: the longest matching prefix, or null when the template is not judged. */
    public @Nullable TemplateRule rule(String templateId) {
        TemplateRule best = null;
        for (TemplateRule t : templates) {
            if (templateId.startsWith(t.prefix()) && (best == null || t.prefix().length() > best.prefix().length())) best = t;
        }
        return best;
    }

    /** A rule's wealth tier, the default where it names none or an unknown one. */
    public Wealth wealth(@Nullable TemplateRule rule) {
        Wealth w = rule == null || rule.wealth() == null ? null : wealth.get(rule.wealth());
        return w != null ? w : wealth.getOrDefault(defaultWealth, new Wealth("none", 0, false));
    }

    /** The traditions at home in {@code region}, among {@code all}, in that order; all of them when none is. */
    public List<String> traditionsIn(String region, String[] all) {
        List<String> out = new ArrayList<>();
        for (String t : all) {
            if (traditions.getOrDefault(t, List.of()).contains(region)) out.add(t);
        }
        return out.isEmpty() ? List.of(all) : out;
    }
}
