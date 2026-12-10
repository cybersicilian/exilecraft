package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile.rules.names.PersonNamer;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Loads data/&lt;ns&gt;/legends/traits.json from every namespace into one {@link TraitBook}: traits merge by id (a
 * later pack replaces one), and the likes pools add up. Names come from Exile Core's peoples (population
 * {@code townsfolk}, docs/naming.md), read when someone is named, so a reload of either takes effect at once.
 */
public final class FolkTraits extends SimplePreparableReloadListener<TraitBook> {
    public static final FolkTraits INSTANCE = new FolkTraits();
    private static volatile TraitBook book = TraitBook.EMPTY;

    /** Townsfolk names: the peoples loaded now, population {@code townsfolk}. */
    static final PersonNamer TOWNSFOLK = townsfolk(null);

    /**
     * Townsfolk names for a town in a globe ring ({@code wake} ... {@code outlands}, null for none): the peoples'
     * {@code townsfolk_<ring>} where they hold one, else {@code townsfolk} (#1542), read when someone is named.
     */
    static PersonNamer townsfolk(String ring) {
        return new PersonNamer() {
            @Override
            public String name(com.cybersicilian.exile.rules.names.Sex sex, java.util.random.RandomGenerator r) {
                com.cybersicilian.exile.rules.names.Peoples p = PeopleNames.peoples();
                return p.person(p.local("townsfolk", ring), sex, r);
            }

            @Override
            public com.cybersicilian.exile.rules.names.Peoples.Named named(com.cybersicilian.exile.rules.names.Sex sex,
                    java.util.random.RandomGenerator r, Map<String, String> fixed) {
                com.cybersicilian.exile.rules.names.Peoples p = PeopleNames.peoples();
                return p.named(p.local("townsfolk", ring), sex, r, fixed);
            }
        };
    }

    private FolkTraits() {}

    public static TraitBook book() {
        return book;
    }

    @Override
    protected TraitBook prepare(ResourceManager rm, ProfilerFiller profiler) {
        Map<String, Trait> traits = new LinkedHashMap<>();
        List<Likes.Material> materials = new ArrayList<>();
        List<Likes.Food> foods = new ArrayList<>();
        List<String> rooms = new ArrayList<>();
        for (String ns : rm.getNamespaces()) {
            Optional<Resource> res = rm.getResource(ResourceLocation.fromNamespaceAndPath(ns, "legends/traits.json"));
            if (res.isEmpty()) continue;
            try (Reader reader = res.get().openAsReader()) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                if (root.has("traits")) {
                    for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("traits").entrySet()) {
                        traits.put(e.getKey(), trait(e.getKey(), e.getValue().getAsJsonObject()));
                    }
                }
                JsonObject likes = root.has("likes") ? root.getAsJsonObject("likes") : new JsonObject();
                if (likes.has("materials")) likes.getAsJsonArray("materials").forEach(j -> {
                    JsonObject o = j.getAsJsonObject();
                    materials.add(new Likes.Material(o.get("tag").getAsString(), o.get("name").getAsString()));
                });
                if (likes.has("foods")) likes.getAsJsonArray("foods").forEach(j -> {
                    JsonObject o = j.getAsJsonObject();
                    foods.add(new Likes.Food(o.get("item").getAsString(), o.get("name").getAsString(),
                            o.get("commodity").getAsString()));
                });
                if (likes.has("rooms")) likes.getAsJsonArray("rooms").forEach(j -> rooms.add(j.getAsString()));
            } catch (Exception e) {
                ExileLegends.LOG.error("Bad legends/traits.json in {}", ns, e);
            }
        }
        return new TraitBook(new ArrayList<>(traits.values()), materials, foods, rooms, TOWNSFOLK);
    }

    private static Trait trait(String id, JsonObject o) {
        Map<String, Double> weights = new HashMap<>();
        if (o.has("weights")) o.getAsJsonObject("weights").entrySet()
                .forEach(e -> weights.put(e.getKey(), e.getValue().getAsDouble()));
        Set<String> clashes = new HashSet<>();
        if (o.has("clashes")) o.getAsJsonArray("clashes").forEach(j -> clashes.add(j.getAsString()));
        return new Trait(id, weights, str(o, "room"), str(o, "material"), str(o, "black_mood"),
                o.has("warmth") ? o.get("warmth").getAsDouble() : 0, clashes);
    }

    private static String str(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsString() : "";
    }

    @Override
    protected void apply(TraitBook loaded, ResourceManager rm, ProfilerFiller profiler) {
        book = loaded;
    }
}
