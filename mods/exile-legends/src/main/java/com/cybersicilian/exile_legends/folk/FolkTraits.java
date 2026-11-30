package com.cybersicilian.exile_legends.folk;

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
 * later pack replaces one), and the likes pools and name lists add up.
 */
public final class FolkTraits extends SimplePreparableReloadListener<TraitBook> {
    public static final FolkTraits INSTANCE = new FolkTraits();
    private static volatile TraitBook book = TraitBook.EMPTY;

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
        List<String> given = new ArrayList<>();
        List<String> female = new ArrayList<>(), male = new ArrayList<>();
        List<String> family = new ArrayList<>();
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
                JsonObject names = root.has("names") ? root.getAsJsonObject("names") : new JsonObject();
                if (names.has("given")) names.getAsJsonArray("given").forEach(j -> given.add(j.getAsString()));
                if (names.has("female")) names.getAsJsonArray("female").forEach(j -> female.add(j.getAsString()));
                if (names.has("male")) names.getAsJsonArray("male").forEach(j -> male.add(j.getAsString()));
                if (names.has("family")) names.getAsJsonArray("family").forEach(j -> family.add(j.getAsString()));
            } catch (Exception e) {
                ExileLegends.LOG.error("Bad legends/traits.json in {}", ns, e);
            }
        }
        return new TraitBook(new ArrayList<>(traits.values()), materials, foods, rooms, given, female, male, family);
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
