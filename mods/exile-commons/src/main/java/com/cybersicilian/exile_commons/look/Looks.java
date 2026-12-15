package com.cybersicilian.exile_commons.look;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.character.Appearance.Pick;
import com.cybersicilian.exile.rules.look.Casting;
import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile.rules.look.LookKit;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * How people in the world look, built from the same kit as a player's character (Exile Core's look kit,
 * docs/characters.md): a body and features cast from their id ({@link Casting}: plain hair and colours common, a
 * mohawk rare, no beards on women or children), the outfit of their role (a profession, "merchant", "" for common
 * folk), clothes from the catalogue worn over it by role, and an accent by the vanilla village type their town was
 * founded from (a desert headscarf, a snowy fur mantle; #453). A named person (a specialist) has a look of their own.
 * Every choice is seeded by the person's id, so they always look the same.
 *
 * <p>Tables come from {@code assets/<ns>/exile_looks/*.json} and merge: roles and what they wear append. Written by
 * tools/skins/build.py. No Minecraft types; ids are strings.
 */
public record Looks(Casting casting, Map<String, Role> roles, Map<String, Map<String, List<Garb>>> accents,
                    Map<String, Person> people) {
    public static final Looks EMPTY = new Looks(Casting.EMPTY, Map.of(), Map.of(), Map.of());
    /** The kit's slot an outfit fills. */
    private static final String OUTFIT = "outfit";

    /** Weights for each sex. */
    private interface Weighed {
        Casting.Weight weight();

        default int on(boolean slender) { return slender ? weight().slender() : weight().broad(); }
    }

    /** An outfit, by its part's id in the kit. */
    public record Outfit(String part, Casting.Weight weight) implements Weighed {}

    /**
     * Something worn over the outfit: its boxes ({@code exile_shapes}), the place it goes, its texture's layers and
     * whether it hides the crown of the head. One with no layers is nothing: that place left bare.
     */
    public record Garb(String shape, String place, boolean covers, Layers wide, Layers slim, Casting.Weight weight)
            implements Weighed {
        public Layers layers(boolean slimArms) { return slimArms ? slim : wide; }

        boolean isBare() { return wide.over().isEmpty(); }
    }

    /** What people of a role wear: one outfit, and one thing in each place. */
    public record Role(List<Outfit> outfits, Map<String, List<Garb>> wears) {
        static final Role NONE = new Role(List.of(), Map.of());

        Role merge(Role o) { return new Role(join(outfits, o.outfits), joinLists(wears, o.wears)); }
    }

    /** A named person's own look and what they wear over it. */
    public record Person(Appearance look, Map<String, List<Garb>> wears) {}

    /** Who a look is for. {@code person} is a named person's id, "" for anyone else; {@code village} may be "" too. */
    public record Who(UUID id, boolean slender, boolean child, String species, String person, String role, String village) {
        /** A grown townsperson, broad or slender by their id. */
        public static Who grown(UUID id, String role, String village) {
            return new Who(id, female(id), false, HUMAN, "", role, village);
        }
    }

    /** One person's look: what the kit draws, and what is worn over it. */
    public record Look(Appearance body, List<Garb> wears) {
        public boolean crowned() { return wears.stream().anyMatch(Garb::covers); }
    }

    public static final String HUMAN = "human";

    /**
     * The species of someone the world keeps no record of (another mod's wandering vampire or hunter, #3059), from their
     * id alone so every client agrees: human half the time, else any species the kit has its own tones for.
     */
    public static String anyone(LookKit kit, UUID id) {
        List<String> species = kit.tones().stream().flatMap(t -> t.species().stream()).distinct().sorted().toList();
        long roll = mix(id, 6);
        if (species.isEmpty() || (roll & 1L) == 0) return HUMAN;
        return species.get((int) ((roll >>> 1) % species.size()));
    }

    /** A person's sex, from their id alone, so every mod that draws or names them agrees. */
    public static boolean female(UUID id) {
        return (mix(id, 0x5EED) & 1L) == 1L;
    }

    public Look pick(LookKit kit, Who who) {
        Person named = people.get(who.person);
        if (named != null) return new Look(named.look.withSlender(who.slender), worn(named.wears, Map.of(), who));
        Role role = roles.getOrDefault(who.role, roles.getOrDefault("", Role.NONE));
        Appearance body = casting.cast(kit, who.species, who.slender, who.child, mix(who.id, 1));
        Outfit outfit = Casting.choose(role.outfits, o -> o.on(who.slender), mix(who.id, 4));
        if (outfit != null && !body.own()) body = body.with(OUTFIT, new Pick(outfit.part, ""));
        return new Look(body, worn(role.wears, accents.getOrDefault(who.village, Map.of()), who));
    }

    /** One thing in each place: the role's, or the village accent's where the role leaves it bare. */
    private static List<Garb> worn(Map<String, List<Garb>> role, Map<String, List<Garb>> accent, Who who) {
        Set<String> places = new HashSet<>(role.keySet());
        places.addAll(accent.keySet());
        List<Garb> out = new ArrayList<>();
        places.stream().sorted().forEach(place -> {
            Garb own = garb(role, place, who);
            Garb g = own == null || own.isBare() ? garb(accent, place, who) : own;
            if (g != null && !g.isBare()) out.add(g);
        });
        return List.copyOf(out);
    }

    private static Garb garb(Map<String, List<Garb>> wears, String place, Who who) {
        return Casting.choose(wears.getOrDefault(place, List.of()), g -> g.on(who.slender), Casting.mix(mix(who.id, 5), place));
    }

    public Looks merge(Looks o) {
        Map<String, Role> allRoles = new LinkedHashMap<>(roles);
        o.roles.forEach((k, v) -> allRoles.merge(k, v, Role::merge));
        Map<String, Map<String, List<Garb>>> allAccents = new LinkedHashMap<>(accents);
        o.accents.forEach((k, v) -> allAccents.merge(k, v, Looks::joinLists));
        Map<String, Person> allPeople = new LinkedHashMap<>(people);
        allPeople.putAll(o.people);
        return new Looks(casting.merge(o.casting), allRoles, allAccents, allPeople);
    }

    // --- reading

    public static Looks parse(JsonObject json) {
        return new Looks(casting(object(json, "casting")),
                map(json, "roles", o -> new Role(list(o, "outfits", Looks::outfit), wears(o))),
                map(json, "accents", Looks::wears),
                map(json, "people", o -> new Person(appearance(o.getAsJsonObject("look")), wears(o))));
    }

    private static Casting casting(JsonObject o) {
        return new Casting(weights(o, "tones"), weights(o, "eyes"),
                map(o, "slots", s -> new Casting.Slot(weight(s), map(s, "parts", Looks::weight), weights(s, "colours"))),
                Set.copyOf(list(o, "grown", JsonElement::getAsString)));
    }

    private static Appearance appearance(JsonObject o) {
        Map<String, Pick> picks = new HashMap<>();
        object(o, "picks").entrySet().forEach(e -> {
            JsonObject p = e.getValue().getAsJsonObject();
            picks.put(e.getKey(), new Pick(text(p, "part"), text(p, "colour")));
        });
        return new Appearance(false, false, text(o, "tone"), text(o, "eyes"), picks);
    }

    private static Outfit outfit(JsonElement el) { return new Outfit(text(el.getAsJsonObject(), "part"), weight(el.getAsJsonObject())); }

    private static Map<String, List<Garb>> wears(JsonObject o) {
        Map<String, List<Garb>> out = new LinkedHashMap<>();
        object(o, "wears").entrySet().forEach(e -> out.put(e.getKey(), list(e.getValue().getAsJsonArray(), g -> garb(g, e.getKey()))));
        return out;
    }

    private static Garb garb(JsonElement el, String place) {
        JsonObject o = el.getAsJsonObject();
        return new Garb(text(o, "shape"), place, o.has("covers") && o.get("covers").getAsBoolean(), layers(o, false),
                layers(o, true), weight(o));
    }

    private static Layers layers(JsonObject garb, boolean slim) {
        return new Layers("", list(garb, "layers", el -> {
            JsonObject l = el.getAsJsonObject();
            return new Layers.Layer(text(l, slim && l.has("slim") ? "slim" : "texture"), l.has("tint") ? rgb(text(l, "tint")) : Layers.NO_TINT);
        }));
    }

    /** {@code weight} for both, or {@code female} and {@code male}; 1 when it says none. */
    private static Casting.Weight weight(JsonObject o) {
        int both = o.has("weight") ? o.get("weight").getAsInt() : 1;
        return new Casting.Weight(o.has("female") ? o.get("female").getAsInt() : both, o.has("male") ? o.get("male").getAsInt() : both);
    }

    private static Map<String, Integer> weights(JsonObject o, String key) {
        Map<String, Integer> out = new HashMap<>();
        object(o, key).entrySet().forEach(e -> out.put(e.getKey(), e.getValue().getAsInt()));
        return out;
    }

    private static int rgb(String hex) { return Integer.parseInt(hex.replace("#", ""), 16); }

    private static String text(JsonObject o, String key) { return o.has(key) ? o.get(key).getAsString() : ""; }

    private static JsonObject object(JsonObject o, String key) { return o.has(key) ? o.getAsJsonObject(key) : new JsonObject(); }

    private static <T> Map<String, T> map(JsonObject o, String key, Function<JsonObject, T> read) {
        Map<String, T> out = new LinkedHashMap<>();
        object(o, key).entrySet().forEach(e -> out.put(e.getKey(), read.apply(e.getValue().getAsJsonObject())));
        return out;
    }

    private static <T> List<T> list(JsonObject o, String key, Function<JsonElement, T> read) {
        return o.has(key) ? list(o.getAsJsonArray(key), read) : List.of();
    }

    private static <T> List<T> list(JsonArray array, Function<JsonElement, T> read) {
        List<T> out = new ArrayList<>();
        array.forEach(el -> out.add(read.apply(el)));
        return List.copyOf(out);
    }

    private static <T> Map<String, List<T>> joinLists(Map<String, List<T>> a, Map<String, List<T>> b) {
        Map<String, List<T>> out = new LinkedHashMap<>(a);
        b.forEach((k, v) -> out.merge(k, v, Looks::join));
        return out;
    }

    private static <T> List<T> join(List<T> a, List<T> b) {
        List<T> out = new ArrayList<>(a);
        out.addAll(b);
        return List.copyOf(out);
    }

    /** A well-mixed number from an id and a slot (SplitMix64 finaliser), so slots don't move together. */
    static long mix(UUID id, long slot) {
        long z = id.getMostSignificantBits() * 31 + id.getLeastSignificantBits() + slot * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return (z ^ (z >>> 31)) >>> 1;
    }
}
