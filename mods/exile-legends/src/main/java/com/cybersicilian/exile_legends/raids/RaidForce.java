package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * A force a nightly band can come from instead of the generic one (docs/invasions-and-defense.md, "each band belongs
 * to a force"): {@code data/<ns>/legends/raid_forces/<path>.json}. A town draws it when its air pressure is at least
 * {@code min_pollution} and a player near it has reached the act of the force's first fighter. The band's size stays
 * the raid pressure's ({@link RaidDirector#bandSize}, which already holds the town's air and the level's evolution),
 * so a force only says who comes and what they march on. No Minecraft types.
 *
 * <pre>{ "name": "Biters", "requires": ["minetorio"], "min_pollution": 0.1, "target": "polluter",
 *   "leader": [{"entity": "minetorio:small_biter", "act": 3}, {"entity": "minetorio:big_biter", "act": 6}],
 *   "roles": {"melee": [{"entity": "minetorio:small_biter", "act": 3}],
 *             "ranged": [{"entity": "minetorio:small_spitter", "act": 4}]} }</pre>
 * Roles are {@link RaidRole}s by their ids, the invasions' list (#1906); {@code "melee"} is the fighters and
 * {@code "shielded"} the shield bearers, as the files first named them. A role with nobody whose act has come sends a
 * melee member instead. The
 * leader is the latest-act entry whose act has come. {@code requires} names mods the file waits for (checked by the
 * loader, {@code RaidsInit.Forces}). An optional {@code "lair": {"core": "minetorio:biter_spawner", "ground":
 * "minecraft:coarse_dirt"}} is what an escaped leader's lair is built from (#1277): the core block at its middle on a
 * patch of the ground block; without it, or when the core isn't registered, the lair is the human raiders' camp.
 * An optional {@code "biomes": ["#c:is_swamp", "minecraft:lush_caves"]} (ids or {@code #tags}) draws the force only to
 * a town with one of them near it, on the surface or below ({@link ForceHabits#near}); an optional {@code "snare":
 * "exile_legends:snare"} is a block each member lays once as it closes on the town (#1284, {@link ForceHabits}).
 * An optional {@code "eruption"} ({@link Eruption}) brings a share of the band up out of the ground inside a heavily
 * polluted town, from its {@code sapper} role, once a sapper's act has come.
 */
public record RaidForce(String id, String name, List<String> requires, double minPollution, RaidTarget target,
                        List<Member> leader, Map<RaidRole, List<Member>> roles, Optional<Lair> lair,
                        List<String> biomes, Optional<String> snare, Optional<Eruption> eruption) {
    /** An entity id and the act it joins the force at. */
    public record Member(String entity, int act) {
    }

    /** An escaped leader's lair: a core block on a patch of ground (block ids; ground may be empty to leave it). */
    public record Lair(String core, String ground) {
    }

    /** Whether a town with this air pressure (0 to 1), watched at this act, draws the force. */
    public boolean draws(double pollution, int act) {
        return pollution >= minPollution && leader(act).isPresent() && !open(RaidRole.FIGHTER, act).isEmpty();
    }

    /** The leader's entity at this act: the latest whose act has come. */
    public Optional<String> leader(int act) {
        Member best = null;
        for (Member m : leader) if (m.act() <= act && (best == null || m.act() >= best.act())) best = m;
        return Optional.ofNullable(best).map(Member::entity);
    }

    /** One raider's entity for a role at this act, any of those whose act has come; melee when the role has none. */
    public Optional<String> raider(RaidRole role, int act, Random rng) {
        List<Member> open = open(role, act);
        if (open.isEmpty()) open = open(RaidRole.FIGHTER, act);
        return open.isEmpty() ? Optional.empty() : Optional.of(open.get(rng.nextInt(open.size())).entity());
    }

    /**
     * How many of a band of {@code band} come up out of the ground at a town under {@code pollution}, watched at
     * {@code act}: the eruption's share when the town is over its line and a sapper's act has come, else none.
     */
    public int erupting(int band, double pollution, int act) {
        if (eruption.isEmpty() || !eruption.get().erupts(pollution) || open(RaidRole.SAPPER, act).isEmpty()) return 0;
        return eruption.get().count(band);
    }

    private List<Member> open(RaidRole role, int act) {
        return roles.getOrDefault(role, List.of()).stream().filter(m -> m.act() <= act).toList();
    }

    /** The force a town draws: of those it qualifies for, the one with the highest line (the most particular). */
    public static Optional<RaidForce> choose(Collection<RaidForce> forces, double pollution, int act) {
        return forces.stream().filter(f -> f.draws(pollution, act)).max(Comparator.comparingDouble(RaidForce::minPollution));
    }

    /** Parses one file; throws {@link IllegalArgumentException} naming what is wrong. */
    public static RaidForce parse(String id, JsonObject o) {
        List<String> requires = new ArrayList<>();
        if (o.has("requires")) o.getAsJsonArray("requires").forEach(e -> requires.add(e.getAsString()));
        double line = o.has("min_pollution") ? o.get("min_pollution").getAsDouble() : 0;
        RaidTarget target = o.has("target") ? RaidTarget.parse(o.get("target").getAsString()) : RaidTarget.CENTRE;
        if (target.invasionOnly()) throw new IllegalArgumentException(id + ": a band goes for the centre or the polluter");
        if (!o.has("leader") || !o.has("roles")) throw new IllegalArgumentException(id + ": needs leader and roles");
        Map<RaidRole, List<Member>> roles = new EnumMap<>(RaidRole.class);
        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("roles").entrySet()) {
            roles.put(role(id, e.getKey()), members(id, e.getValue().getAsJsonArray()));
        }
        if (!roles.containsKey(RaidRole.FIGHTER)) throw new IllegalArgumentException(id + ": no melee role");
        String name = o.has("name") ? o.get("name").getAsString() : id;
        Optional<Lair> lair = Optional.empty();
        if (o.has("lair")) {
            JsonObject l = o.getAsJsonObject("lair");
            if (!l.has("core")) throw new IllegalArgumentException(id + ": a lair needs a core block");
            lair = Optional.of(new Lair(l.get("core").getAsString(), l.has("ground") ? l.get("ground").getAsString() : ""));
        }
        List<String> biomes = new ArrayList<>();
        if (o.has("biomes")) o.getAsJsonArray("biomes").forEach(e -> biomes.add(e.getAsString()));
        Optional<String> snare = o.has("snare") ? Optional.of(o.get("snare").getAsString()) : Optional.empty();
        return new RaidForce(id, name, List.copyOf(requires), line, target, members(id, o.getAsJsonArray("leader")),
                Map.copyOf(roles), lair, List.copyOf(biomes), snare, Eruption.parse(id, o));
    }

    /** A role key: {@code "melee"} and {@code "shielded"} as the files first named them, else a {@link RaidRole} id. */
    static RaidRole role(String id, String key) {
        return switch (key.toLowerCase(Locale.ROOT)) {
            case "melee" -> RaidRole.FIGHTER;
            case "shielded" -> RaidRole.SHIELD;
            default -> {
                try {
                    yield RaidRole.parse(key);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException(id + ": " + e.getMessage());
                }
            }
        };
    }

    private static List<Member> members(String id, JsonArray a) {
        List<Member> out = new ArrayList<>();
        for (JsonElement e : a) {
            JsonObject m = e.getAsJsonObject();
            if (!m.has("entity")) throw new IllegalArgumentException(id + ": a member has no entity");
            out.add(new Member(m.get("entity").getAsString(), m.has("act") ? m.get("act").getAsInt() : 0));
        }
        if (out.isEmpty()) throw new IllegalArgumentException(id + ": an empty member list");
        return List.copyOf(out);
    }
}
