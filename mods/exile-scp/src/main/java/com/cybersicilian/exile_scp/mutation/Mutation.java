package com.cybersicilian.exile_scp.mutation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * A mutated form, read from {@code data/<namespace>/exile/mutations/<id>.json}: the world a specimen came from shows
 * in a texture, a Systema epithet and one or more rule changes from {@link MutationRule}.
 *
 * <p>Where it appears is data too: a specimen spawning in one of {@code biomes} (ids, or {@code #tags}) or inside one
 * of {@code structures}, or standing on (or clinging to) a block in {@code ground}, takes the mutation.
 * {@code specimens} limits it to some entity ids (empty: any specimen).
 * Among several matches, {@code weight} decides. {@code extra_loot} names a loot table rolled on death beside the
 * specimen's own. The record holds plain strings so it can be tested and reused without Minecraft.
 *
 * @param id         the mutation's id, {@code namespace:path}
 * @param epithet    the Systema subspecies epithet, e.g. {@code fungicola}
 * @param rules      the rule changes
 * @param biomes     biome ids or {@code #tag} ids it appears in
 * @param structures structure ids it appears in
 * @param ground     block ids or {@code #tag} ids it appears on (the block under it or the ceiling it grips)
 * @param specimens  entity ids that can carry it; empty means any specimen
 * @param weight     its share among several matching mutations, at least 1
 * @param extraLoot  a loot table id rolled on death, or null
 */
public record Mutation(String id, String epithet, Set<MutationRule> rules, List<String> biomes, List<String> structures,
                       List<String> ground, List<String> specimens, int weight, String extraLoot) {

    public Mutation {
        rules = rules.isEmpty() ? EnumSet.noneOf(MutationRule.class) : EnumSet.copyOf(rules);
        biomes = List.copyOf(biomes);
        structures = List.copyOf(structures);
        ground = List.copyOf(ground);
        specimens = List.copyOf(specimens);
        if (weight < 1) throw new IllegalArgumentException("weight must be at least 1");
    }

    public boolean has(MutationRule rule) { return rules.contains(rule); }

    /** Whether a specimen of this entity id may carry the mutation. */
    public boolean fits(String specimen) { return specimens.isEmpty() || specimens.contains(specimen); }

    /** The path part of the id, which names the mutated texture ({@code <specimen>_<path>.png}). */
    public String path() {
        int colon = id.indexOf(':');
        return colon < 0 ? id : id.substring(colon + 1);
    }

    /** Parses one mutation file. Throws {@link IllegalArgumentException} on an unknown rule or a missing epithet. */
    public static Mutation parse(String id, JsonObject o) {
        if (!o.has("epithet")) throw new IllegalArgumentException("mutation " + id + " has no epithet");
        Set<MutationRule> rules = EnumSet.noneOf(MutationRule.class);
        for (String r : strings(o, "rules")) {
            rules.add(MutationRule.byId(r).orElseThrow(() -> new IllegalArgumentException("unknown rule " + r)));
        }
        int weight = o.has("weight") ? o.get("weight").getAsInt() : 1;
        String loot = o.has("extra_loot") ? o.get("extra_loot").getAsString() : null;
        return new Mutation(id, o.get("epithet").getAsString(), rules, strings(o, "biomes"), strings(o, "structures"),
                strings(o, "ground"), strings(o, "specimens"), weight, loot);
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (!o.has(key)) return out;
        JsonElement e = o.get(key);
        if (e.isJsonArray()) {
            JsonArray a = e.getAsJsonArray();
            for (JsonElement x : a) out.add(x.getAsString());
        } else {
            out.add(e.getAsString());
        }
        return out;
    }
}
