package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.story.Objective.Carry;
import com.cybersicilian.exile.rules.story.Reward.Title.Rank;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * A core faction's authored beats (docs/factions.md § The order lines, #2111): one per act band, written once, with
 * their places and people cast from each world's ledger ({@link OrderCast}), so every world tells them on its own
 * ground. {@link Orders#line} merges them in band order around the crisis the director chose for the faction's house.
 * The Director's crisis goes before the beat of {@code crisisBand}; a faction with no beat in that band has the crisis
 * as that band's beat (the Crown's succession in band IV).
 *
 * <p>Pure data, read from a faction's order file (Exile Legends {@code legends/orders/}): roles are {@link Role} names,
 * each cast by picks tried in order; objectives name a role as target; rewards and deeds name roles, or {@code HOUSE}
 * for the faction's house. When beats follow the crisis, the last beat's choice is how the line ends.
 */
public record OrderBeats(String faction, int crisisBand, List<Spec> beats) {
    /** The five act bands: Acts 0-2, 3-4, 5-6, 7-8, 9-Afterlight. Band n is {@code BANDS.get(n - 1)}. */
    public static final List<ActBand> BANDS = List.of(new ActBand(0, 2), new ActBand(3, 4), new ActBand(5, 6),
            new ActBand(7, 8), new ActBand(9, 10));
    /** Who a reward or deed names when it is the faction's house, not a cast role. */
    public static final String HOUSE = "HOUSE";

    /** One beat: its band, text key (under {@code story.order.<faction>.}), cast, steps, rewards and choice. */
    public record Spec(int band, String key, Map<Role, List<String>> cast, List<Step> steps, List<Gift> rewards,
                       List<End> choice) {
        public Spec {
            cast = Map.copyOf(cast);
            steps = List.copyOf(steps);
            rewards = List.copyOf(rewards);
            choice = List.copyOf(choice);
        }
    }

    /** An objective by roles: the verb, its target, what it carries and, where it moves something, what. */
    public record Step(Verb verb, Role target, Carry carry, Optional<Role> with) {
    }

    /**
     * One road out of a beat's choice. {@code standing} is how it moves the character's standing with core factions
     * (by faction id, {@code legends/core_factions/}), the ones its deeds touch that are no house in the ledger:
     * publishing the Starwatch's log raises the Hollowed's and lowers the Vigil's, burying it the reverse.
     */
    public record End(String key, List<Step> steps, List<Act> deeds, List<Gift> rewards,
                      Map<String, Integer> standing) {
        public End {
            steps = List.copyOf(steps);
            deeds = List.copyOf(deeds);
            rewards = List.copyOf(rewards);
            standing = Map.copyOf(standing);
            if (standing.containsValue(0)) throw new IllegalArgumentException(key + " moves a standing by 0");
        }
    }

    /** A deed by who it is about: a role, or {@link #HOUSE}. */
    public record Act(Deed.Kind kind, String subject, Optional<String> object) {
    }

    /** A reward: a title of the faction's house, standing with a role's house (or the faction's), or a role's heirloom. */
    public record Gift(Kind kind, Optional<Rank> rank, String of) {
        public enum Kind { TITLE, STANDING_GAIN, STANDING_LOSS, HEIRLOOM, COIN, PLACE }
    }

    public OrderBeats {
        beats = beats.stream().sorted((a, b) -> Integer.compare(a.band(), b.band())).toList();
        Set<Integer> bands = new HashSet<>();
        for (Spec s : beats) {
            if (s.band() < 1 || s.band() > BANDS.size()) throw bad(faction, "band " + s.band() + " of " + s.key());
            if (!bands.add(s.band())) throw bad(faction, "two beats in band " + s.band());
            if (s.steps().isEmpty()) throw bad(faction, s.key() + " has no steps");
            if (s.choice().size() == 1) throw bad(faction, s.key() + " has a choice of one");
            for (End e : s.choice()) if (e.steps().isEmpty()) throw bad(faction, e.key() + " has no steps");
        }
        if (crisisBand < 1 || crisisBand > BANDS.size()) throw bad(faction, "crisis band " + crisisBand);
        if (!beats.isEmpty() && beats.get(beats.size() - 1).band() >= crisisBand
                && beats.get(beats.size() - 1).choice().isEmpty()) {
            throw bad(faction, "the last beat follows the crisis, so its choice ends the line");
        }
    }

    private static IllegalArgumentException bad(String faction, String why) {
        return new IllegalArgumentException("order beats " + faction + ": " + why);
    }

    /** The text key a beat or ending is told by until the writer has written it. */
    public String key(String beat) {
        return "story.order." + faction + "." + beat;
    }

    /** The core-faction standing an ending moves, by its full key ({@code story.order.starwatch.log.publish}). */
    public Map<String, Integer> standing(String ending) {
        for (Spec s : beats) {
            for (End e : s.choice()) if (key(s.key() + "." + e.key()).equals(ending)) return e.standing();
        }
        return Map.of();
    }

    /** Reads a faction's order file. */
    public static OrderBeats parse(String json) {
        Map<String, Object> o = obj(Json.parse(json), "order file");
        String faction = str(o, "faction");
        List<Spec> beats = new ArrayList<>();
        for (Object b : list(o, "beats")) beats.add(spec(obj(b, "beat")));
        return new OrderBeats(faction, num(o, "crisis_band", 4), beats);
    }

    private static Spec spec(Map<String, Object> b) {
        Map<Role, List<String>> cast = new EnumMap<>(Role.class);
        Object c = b.get("cast");
        if (c != null) {
            obj(c, "cast").forEach((role, picks) -> cast.put(Role.valueOf(role), picks instanceof String s
                    ? List.of(s) : list(picks).stream().map(String::valueOf).toList()));
        }
        List<End> choice = new ArrayList<>();
        for (Object e : list(b, "choice")) {
            Map<String, Object> m = obj(e, "ending");
            Map<String, Integer> standing = new TreeMap<>();
            Object s = m.get("standing");
            if (s != null) {
                obj(s, "standing").forEach((f, d) -> standing.put(f, d instanceof Number n ? n.intValue() : 0));
            }
            choice.add(new End(str(m, "key"), steps(m), list(m, "deeds").stream().map(d -> act(obj(d, "deed")))
                    .toList(), gifts(m), standing));
        }
        return new Spec(num(b, "band", 0), str(b, "key"), cast, steps(b), gifts(b), choice);
    }

    private static List<Step> steps(Map<String, Object> m) {
        return list(m, "steps").stream().map(x -> {
            Map<String, Object> s = obj(x, "step");
            Object carry = s.get("carry");
            Object with = s.get("with");
            return new Step(Verb.valueOf(str(s, "verb")), Role.valueOf(str(s, "target")),
                    carry == null ? Carry.NONE : Carry.valueOf(String.valueOf(carry)),
                    with == null ? Optional.empty() : Optional.of(Role.valueOf(String.valueOf(with))));
        }).toList();
    }

    private static Act act(Map<String, Object> d) {
        Object object = d.get("object");
        return new Act(Deed.Kind.valueOf(str(d, "kind")), who(str(d, "subject")),
                object == null ? Optional.empty() : Optional.of(who(String.valueOf(object))));
    }

    private static List<Gift> gifts(Map<String, Object> m) {
        return list(m, "rewards").stream().map(x -> {
            Map<String, Object> g = obj(x, "reward");
            Gift.Kind k = Gift.Kind.valueOf(str(g, "kind").toUpperCase(Locale.ROOT));
            Object rank = g.get("rank");
            Object of = g.get("of");
            return new Gift(k, rank == null ? Optional.empty() : Optional.of(Rank.valueOf(String.valueOf(rank))),
                    of == null ? HOUSE : who(String.valueOf(of)));
        }).toList();
    }

    /** A role's name or {@link #HOUSE}, checked as it is read. */
    private static String who(String s) {
        if (!s.equals(HOUSE)) Role.valueOf(s);
        return s;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> obj(Object v, String what) {
        if (!(v instanceof Map<?, ?> m)) throw new IllegalArgumentException(what + " is not an object");
        return (Map<String, Object>) m;
    }

    private static List<Object> list(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? List.of() : list(v);
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object v) {
        if (!(v instanceof List<?> l)) throw new IllegalArgumentException(v + " is not a list");
        return (List<Object>) l;
    }

    private static String str(Map<String, Object> m, String k) {
        Object v = m.get(k);
        if (!(v instanceof String s)) throw new IllegalArgumentException("missing " + k);
        return s;
    }

    private static int num(Map<String, Object> m, String k, int dflt) {
        Object v = m.get(k);
        return v instanceof Number n ? n.intValue() : dflt;
    }
}
