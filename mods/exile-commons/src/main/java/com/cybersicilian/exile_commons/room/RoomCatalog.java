package com.cybersicilian.exile_commons.room;

import com.cybersicilian.exile.rules.RoomSummary;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The room types written as data (Ian, 2026-12-10: "a long list of rooms to flesh out room options"): for each, the
 * fixtures it needs, what rules it out, how its pieces weigh, its act and what it opens for townsfolk. Read once from
 * the mod jar ({@link #PATH}); {@link RoomTypeRules} scores these types from here and keeps its own code for the rest.
 *
 * <p>A room scores nothing unless every one of its {@code requires} groups is met (a group is met by any one of its
 * conditions), none of its {@code forbids} is, and it is within its {@code limits}. Then it scores its {@code bonus}
 * plus its weights, so a room that has the fixture outranks the parent type its furniture also fits.
 */
public final class RoomCatalog {
    public static final String PATH = "/data/exile_commons/exile/room_types.json";

    /** Conditions on a room, any one of which holds: furniture by category, work-block id fragments, traits, wall materials, shape. */
    public record Probe(Map<String, Integer> furniture, List<String> work, Map<String, Integer> traits,
                        Map<String, Integer> materials, Map<String, Integer> shape) {
        public boolean any(RoomSummary room) {
            for (Map.Entry<String, Integer> e : furniture.entrySet()) if (room.count(e.getKey()) >= e.getValue()) return true;
            for (String w : work) if (room.hasAnyWork(w)) return true;
            for (Map.Entry<String, Integer> e : traits.entrySet()) if (room.trait(e.getKey()) >= e.getValue()) return true;
            for (Map.Entry<String, Integer> e : materials.entrySet()) if (room.materials().getOrDefault(e.getKey(), 0) >= e.getValue()) return true;
            for (Map.Entry<String, Integer> e : shape.entrySet()) if (RoomCatalog.figure(room, e.getKey()) >= e.getValue()) return true;
            return false;
        }

        boolean empty() {
            return furniture.isEmpty() && work.isEmpty() && traits.isEmpty() && materials.isEmpty() && shape.isEmpty();
        }
    }

    /** One line of a room's checklist: the lang id {@code exile_commons.room_need.<need>} and what meets it. */
    public record Requirement(String need, Probe probe) {}

    /** What a room weighs: per furniture piece, per distinct work block holding the fragment, per trait count (capped). */
    public record Weights(Map<String, Double> furniture, Map<String, Double> work, Map<String, Double> traits) {}

    /**
     * What a verb does in the town's books (#3198), read by {@code town/RoomVerbs}. A place kind works while the room
     * stands; every other kind also needs its {@code who} living in town.
     */
    public enum Does {
        /** Each bed in the room is a home for one hand, so a town grows past its bedrooms. */
        LODGE(true),
        /** The town's Community need is lifted by {@code amount} while it stands (rest, music, worship). */
        COMMUNITY(false),
        /** A festival lifts Community {@code amount} more. */
        FESTIVAL(false),
        /** Somewhere to feast: the town can hold a festival with it, as with a tavern. */
        FEAST(true),
        /** {@code good} ({@code *}: every good) spoils at {@code amount} of its rate. */
        KEEP(false),
        /** {@code trade} makes {@code amount} times its day's work. */
        YIELD(false),
        /** Each of {@code trade}'s workers makes {@code amount} of {@code good} a day from {@code from}, per unit. */
        MAKE(false),
        /** {@code amount} more guards stand the watch, per room. */
        GUARDS(false),
        /** The town is {@code amount} safer. */
        SAFETY(false),
        /** {@code amount} copper a day into the treasury, per room. */
        COIN(false),
        /** Workers reach level {@code amount} in their trade's skill. */
        TEACH(false),
        /** Errands reach towns {@code amount} times as far. */
        ERRANDS(false),
        /** Workers count as tooled even when the town is short of tools. */
        TOOLS(false),
        /** A death on the town's ground shakes its safety {@code amount} as much. */
        MOURN(false),
        /** Worked through the parent the room counts as (a Prison Block is a Cell to the watch). */
        COUNTS_AS(true);

        private final boolean place;

        Does(boolean place) { this.place = place; }

        /** Whether the room alone does it, with nobody in particular living in town. */
        public boolean place() { return place; }

        public static Does of(String id) {
            return valueOf(id.toUpperCase(java.util.Locale.ROOT));
        }
    }

    /**
     * What a room opens for townsfolk: who ({@code hands}, a trade, a specialist, {@code watch}, {@code town}), the
     * verb, and what it does ({@link Does}): the trade it works on (defaults to who), the good, an amount, the inputs.
     */
    public record Unlock(String who, String verb, Does does, String trade, String good, double amount, Map<String, Double> from) {}

    public record Entry(RoomType type, int act, String group, double bonus, List<Requirement> requires, Probe forbids,
                        Map<String, Integer> limits, Weights weights, List<Unlock> unlocks) {
        /** Whether the room is this type's at all: every group met, nothing forbidden, nothing over its limit. */
        public boolean admits(RoomSummary room) {
            for (Requirement r : requires) if (!r.probe().any(room)) return false;
            if (!forbids.empty() && forbids.any(room)) return false;
            for (Map.Entry<String, Integer> e : limits.entrySet()) if (RoomCatalog.figure(room, e.getKey()) > e.getValue()) return false;
            return true;
        }

        /** The type's score, 0 when it doesn't admit the room. */
        public double score(RoomSummary room) {
            if (!admits(room)) return 0;
            double s = bonus;
            for (Map.Entry<String, Double> w : weights.furniture().entrySet()) s += room.count(w.getKey()) * w.getValue();
            for (Map.Entry<String, Double> w : weights.work().entrySet()) {
                for (String block : room.workBlocks()) if (block.contains(w.getKey())) s += w.getValue();
            }
            for (Map.Entry<String, Double> w : weights.traits().entrySet()) {
                s += Math.min(room.trait(w.getKey()), RoomTypeRules.TRAIT_CAP) * w.getValue();
            }
            return s + room.hints().getOrDefault(type.id(), 0) * RoomTypeRules.HINT_WEIGHT;
        }

        /** The checklist lines, each tested on the room. */
        public List<Map.Entry<String, Predicate<RoomSummary>>> needs() {
            List<Map.Entry<String, Predicate<RoomSummary>>> out = new ArrayList<>();
            for (Requirement r : requires) {
                Predicate<RoomSummary> met = r.probe()::any;
                out.add(Map.entry(r.need(), met));
            }
            return out;
        }
    }

    /** A room's shape figure by name: volume, windows, crops, light, doors. */
    static int figure(RoomSummary room, String key) {
        return switch (key) {
            case "volume" -> room.volume();
            case "windows" -> room.windows();
            case "crops" -> room.crops();
            case "light" -> room.light();
            case "doors" -> room.doors();
            default -> throw new IllegalArgumentException("room shape " + key);
        };
    }

    private static final Map<RoomType, Entry> ENTRIES = load();

    private RoomCatalog() {}

    public static Entry get(RoomType type) { return ENTRIES.get(type); }

    public static boolean has(RoomType type) { return ENTRIES.containsKey(type); }

    public static Set<RoomType> types() { return Collections.unmodifiableSet(ENTRIES.keySet()); }

    private static Map<RoomType, Entry> load() {
        JsonObject root;
        try (InputStream in = RoomCatalog.class.getResourceAsStream(PATH)) {
            if (in == null) throw new IllegalStateException("missing " + PATH);
            try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                root = JsonParser.parseReader(r).getAsJsonObject();
            }
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("could not read " + PATH, ex);
        }
        Map<RoomType, Entry> out = new EnumMap<>(RoomType.class);
        for (Map.Entry<String, JsonElement> e : root.entrySet()) {
            if (e.getKey().startsWith("_")) continue;
            RoomType type = RoomType.byId(e.getKey());
            if (type == null) throw new IllegalStateException(PATH + ": no room type " + e.getKey());
            out.put(type, entry(type, e.getValue().getAsJsonObject()));
        }
        return out;
    }

    private static Entry entry(RoomType type, JsonObject o) {
        List<Requirement> requires = new ArrayList<>();
        for (JsonElement g : o.getAsJsonArray("requires")) {
            JsonObject group = g.getAsJsonObject();
            requires.add(new Requirement(group.get("need").getAsString(), probe(group)));
        }
        JsonObject w = o.has("weights") ? o.getAsJsonObject("weights") : new JsonObject();
        List<Unlock> unlocks = new ArrayList<>();
        if (o.has("unlocks")) for (JsonElement u : o.getAsJsonArray("unlocks")) unlocks.add(unlock(u.getAsJsonObject()));
        return new Entry(type, o.get("act").getAsInt(), o.get("group").getAsString(),
                o.has("bonus") ? o.get("bonus").getAsDouble() : 0, List.copyOf(requires),
                o.has("forbids") ? probe(o.getAsJsonObject("forbids")) : probe(new JsonObject()), ints(o, "limits"),
                new Weights(doubles(w, "furniture"), doubles(w, "work"), doubles(w, "traits")), List.copyOf(unlocks));
    }

    private static Unlock unlock(JsonObject u) {
        String who = u.get("who").getAsString();
        return new Unlock(who, u.get("verb").getAsString(), Does.of(u.get("does").getAsString()),
                u.has("trade") ? u.get("trade").getAsString() : who, u.has("good") ? u.get("good").getAsString() : "",
                u.has("amount") ? u.get("amount").getAsDouble() : 0, Map.copyOf(doubles(u, "from")));
    }

    private static Probe probe(JsonObject o) {
        List<String> work = new ArrayList<>();
        if (o.has("work")) for (JsonElement f : o.getAsJsonArray("work")) work.add(f.getAsString());
        Map<String, Integer> shape = ints(o, "shape");
        shape.keySet().forEach(k -> figure(new RoomSummary(0, Map.of(), Map.of(), Map.of(), Set.of(), 0, 0, 0, 0), k));
        return new Probe(ints(o, "furniture"), List.copyOf(work), ints(o, "traits"), ints(o, "materials"), shape);
    }

    private static Map<String, Integer> ints(JsonObject o, String key) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (o.has(key)) o.getAsJsonObject(key).entrySet().forEach(e -> out.put(e.getKey(), e.getValue().getAsInt()));
        return out;
    }

    private static Map<String, Double> doubles(JsonObject o, String key) {
        Map<String, Double> out = new LinkedHashMap<>();
        if (o.has(key)) o.getAsJsonObject(key).entrySet().forEach(e -> out.put(e.getKey(), e.getValue().getAsDouble()));
        return out;
    }
}
