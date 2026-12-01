package com.cybersicilian.exile_legends.factions;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/**
 * One faction as data: {@code data/<ns>/legends/factions/<path>.json} (docs/mob-uses-and-factions.md § 4). A faction is
 * an invasion force seen from the town: who its members are, which raid forces and invasions are its, and how a town
 * stands with it ({@link com.cybersicilian.exile.rules.FactionStanding}). No Minecraft types.
 *
 * <pre>{ "name": "The Deep Ones", "requires": ["alexscaves"],
 *   "members": ["alexscaves:deep_one", "alexscaves:deep_one_knight"],
 *   "start": 0, "wants": ["alexscaves:pearl", "#c:foods/raw_fish"], "locked": false,
 *   "forces": [], "invasions": [], "lifted_by": "" }</pre>
 *
 * @param members   entity ids; killing one near a town lowers standing, gifting one raises it
 * @param start     the standing every town begins with (most are wary, at 0)
 * @param wants     item ids, or {@code #tag} ids, a member accepts as a gift
 * @param locked    always hostile: no standing moves (the Hush, the Gleaning, the Cinder Host)
 * @param forces    raid force ids ({@code legends/raid_forces}) whose bands are this faction's
 * @param invasions invasion ids ({@code legends/invasions}) that are this faction's muster
 * @param liftedBy  an entity whose death lifts every town to at least wary (Umvuthi for the Umvuthana), or empty
 */
public record Faction(String id, String name, List<String> requires, List<String> members, int start, List<String> wants,
                      boolean locked, List<String> forces, List<String> invasions, String liftedBy) {
    /** Parses one file; throws {@link IllegalArgumentException} naming what is wrong. */
    public static Faction parse(String id, JsonObject o) {
        List<String> members = strings(o, "members");
        if (members.isEmpty()) throw new IllegalArgumentException(id + ": a faction needs members");
        boolean locked = o.has("locked") && o.get("locked").getAsBoolean();
        List<String> wants = strings(o, "wants");
        if (!locked && wants.isEmpty()) throw new IllegalArgumentException(id + ": an open faction needs wants");
        return new Faction(id, o.has("name") ? o.get("name").getAsString() : id, strings(o, "requires"), members,
                o.has("start") ? o.get("start").getAsInt() : 0, wants, locked, strings(o, "forces"),
                strings(o, "invasions"), o.has("lifted_by") ? o.get("lifted_by").getAsString() : "");
    }

    private static List<String> strings(JsonObject o, String key) {
        if (!o.has(key)) return List.of();
        JsonArray a = o.getAsJsonArray(key);
        List<String> out = new ArrayList<>(a.size());
        a.forEach(e -> out.add(e.getAsString()));
        return List.copyOf(out);
    }
}
