package com.cybersicilian.exile_legends.factions;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * One faction as data: {@code data/<ns>/legends/factions/<path>.json} (docs/mob-uses-and-factions.md § 4). A faction is
 * an invasion force seen from the town: who its members are, which raid forces and invasions are its, and how a town
 * stands with it ({@link com.cybersicilian.exile.rules.FactionStanding}). No Minecraft types.
 *
 * <pre>{ "name": "The Deep Ones", "requires": ["alexscaves"],
 *   "members": ["alexscaves:deep_one", "alexscaves:deep_one_knight"],
 *   "start": 0, "wants": ["alexscaves:pearl", "#c:foods/raw_fish"], "locked": false,
 *   "forces": [], "invasions": [], "lifted_by": "",
 *   "envoy": { "entity": "alexscaves:deep_one", "resident": "exile_legends:deep_one_envoy", "role": "" },
 *   "recruits": { "entities": ["alexscaves:deep_one_knight"], "max": 4 },
 *   "kin_forms": [] }</pre>
 *
 * @param members   entity ids; killing one near a town lowers standing, gifting one raises it
 * @param start     the standing every town begins with (most are wary, at 0)
 * @param wants     item ids, or {@code #tag} ids, a member accepts as a gift
 * @param locked    always hostile: no standing moves (the Hush, the Gleaning, the Cinder Host)
 * @param forces    raid force ids ({@code legends/raid_forces}) whose bands are this faction's
 * @param invasions invasion ids ({@code legends/invasions}) that are this faction's muster
 * @param liftedBy  an entity whose death lifts every town to at least wary (Umvuthi for the Umvuthana), or empty
 * @param envoy     the member who moves into a friendly town as a resident with a shop (#1281), if any
 * @param recruits  the members an allied town may enlist as units, paid in wants (#1282), if any
 * @param kinForms  Exile Core forms (afflictions) whose bearers count as the faction's own kin, as a kin race does: a
 *                  vampire is kin of the Blood Courts, a werewolf of the Moon Packs (#3058)
 */
public record Faction(String id, String name, List<String> requires, List<String> members, int start, List<String> wants,
                      boolean locked, List<String> forces, List<String> invasions, String liftedBy, Optional<Envoy> envoy,
                      Optional<Recruits> recruits, List<String> kinForms) {
    /**
     * A friendly town's resident from this faction (docs/mob-uses-and-factions.md § 4): one of its members, living as
     * the Commons specialist {@code resident} names ({@code data/<ns>/exile/townsfolk/<path>.json}: its name, its
     * shop of the faction's goods, its arrival kind {@code faction}), and doing an extra town {@code role} if one is
     * given (an Exile Command role, e.g. {@code medic}; empty for none). A {@code work} names a town job of Legends'
     * own instead of a shop: {@link #DELVE} (the kobold delver works the town's Resource Node, {@link Delvers}).
     */
    public record Envoy(String entity, String resident, String role, String work) {
        /** The kobold delver's work (#1283): it draws from the nearest Resource Node into the town's storage. */
        public static final String DELVE = "delve";

        public boolean delves() {
            return DELVE.equals(work);
        }
    }

    /**
     * The faction's fighters an allied town may enlist (docs/mob-uses-and-factions.md § 4): members of these
     * {@code entities}, at most {@code max} at a time per town, each fed one of the faction's wants a day from the
     * town's stores instead of a wage ({@link Enlistment}).
     */
    public record Recruits(List<String> entities, int max) {
        /** At most this many of a faction's fighters serve one town unless the file says otherwise. */
        public static final int MAX = 4;

        public boolean takes(String entity) {
            return entities.contains(entity);
        }
    }

    /** Parses one file; throws {@link IllegalArgumentException} naming what is wrong. */
    public static Faction parse(String id, JsonObject o) {
        List<String> members = strings(o, "members");
        if (members.isEmpty()) throw new IllegalArgumentException(id + ": a faction needs members");
        boolean locked = o.has("locked") && o.get("locked").getAsBoolean();
        List<String> wants = strings(o, "wants");
        if (!locked && wants.isEmpty()) throw new IllegalArgumentException(id + ": an open faction needs wants");
        return new Faction(id, o.has("name") ? o.get("name").getAsString() : id, strings(o, "requires"), members,
                o.has("start") ? o.get("start").getAsInt() : 0, wants, locked, strings(o, "forces"),
                strings(o, "invasions"), o.has("lifted_by") ? o.get("lifted_by").getAsString() : "",
                envoy(id, o, members, locked), recruits(id, o, members, locked), strings(o, "kin_forms"));
    }

    private static Optional<Recruits> recruits(String id, JsonObject o, List<String> members, boolean locked) {
        if (!o.has("recruits")) return Optional.empty();
        if (locked) throw new IllegalArgumentException(id + ": a locked faction has no recruits");
        JsonObject r = o.getAsJsonObject("recruits");
        List<String> entities = strings(r, "entities");
        if (entities.isEmpty()) throw new IllegalArgumentException(id + ": recruits need entities");
        for (String e : entities) {
            if (!members.contains(e)) throw new IllegalArgumentException(id + ": a recruit must be a member, not " + e);
        }
        int max = r.has("max") ? r.get("max").getAsInt() : Recruits.MAX;
        if (max < 1) throw new IllegalArgumentException(id + ": recruits max must be at least 1");
        return Optional.of(new Recruits(entities, max));
    }

    private static Optional<Envoy> envoy(String id, JsonObject o, List<String> members, boolean locked) {
        if (!o.has("envoy")) return Optional.empty();
        if (locked) throw new IllegalArgumentException(id + ": a locked faction sends no envoy");
        JsonObject e = o.getAsJsonObject("envoy");
        String entity = e.has("entity") ? e.get("entity").getAsString() : "";
        if (!members.contains(entity)) throw new IllegalArgumentException(id + ": the envoy must be a member, not " + entity);
        if (!e.has("resident")) throw new IllegalArgumentException(id + ": the envoy needs a resident (its townsfolk file)");
        String work = e.has("work") ? e.get("work").getAsString() : "";
        if (!work.isEmpty() && !Envoy.DELVE.equals(work)) throw new IllegalArgumentException(id + ": no envoy work called " + work);
        return Optional.of(new Envoy(entity, e.get("resident").getAsString(), e.has("role") ? e.get("role").getAsString() : "", work));
    }

    private static List<String> strings(JsonObject o, String key) {
        if (!o.has(key)) return List.of();
        JsonArray a = o.getAsJsonArray(key);
        List<String> out = new ArrayList<>(a.size());
        a.forEach(e -> out.add(e.getAsString()));
        return List.copyOf(out);
    }
}
