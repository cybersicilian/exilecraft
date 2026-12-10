package com.cybersicilian.exile.rules.defence;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * A wave bought from a threat budget (docs/invasions-and-defense.md, "The muster reads the walls"): a force's roster
 * lists the kinds it can field, each with a role, a cost and the act it joins at, and each wave spends its budget on
 * them. The line (fighters, archers, shield bearers) always takes at least {@link #CORE} of it; the rest goes to the
 * specialists by how open the town is to each ({@link WeakPoints#openness}), never more than {@link #CAP} to one, and at
 * least a trickle ({@link #FLOOR}) to every one that marches. So a town that left a stretch without a lip meets more
 * climbers, one that answered them meets few, and none is met only by the one thing it hasn't built.
 *
 * <p>Fairness: the herald names the roles a night brings ({@link #roles}), and the waves are bought only among those
 * ({@code named}), so nothing comes that wasn't announced. No Minecraft types.
 */
public final class Muster {
    /** The least share of a budget the line takes, when the force has one. */
    public static final double CORE = 0.4;
    /** The most share of a budget one specialist role takes, when there is a line to take the rest. */
    public static final double CAP = 0.35;
    /** Every marching role's weight before the walls are read: a role the town has answered still trickles in. */
    public static final double FLOOR = 0.1;
    /** Each extra player watching adds this share to the budget, up to {@link #MAX_SCALE} (as invasions' groups do). */
    public static final double PER_PLAYER = 0.5;
    public static final double MAX_SCALE = 3.0;
    /** A repeat after a win comes this much bigger per step, at most {@link #MAX_STEPS} steps (invasion rule 5). */
    public static final double PER_STEP = 0.25;
    public static final int MAX_STEPS = 3;

    private Muster() {
    }

    /** One kind of raider a force can field: its entity id, its role, what one costs of a budget, the act it joins at. */
    public record Kind(String entity, RaidRole role, int cost, int act) {
        public Kind {
            Objects.requireNonNull(role, "role");
            if (entity == null || entity.isBlank() || cost < 1 || act < 0) {
                throw new IllegalArgumentException("a kind needs an entity, a cost of 1 or more and an act of 0 or more");
            }
        }
    }

    /** {@code count} of one kind. */
    public record Pick(Kind kind, int count) {
        public int cost() {
            return kind.cost() * count;
        }
    }

    /** How many times its size a force comes with {@code players} watching: 1, and half again for each more, at most 3. */
    public static double scale(int players) {
        return Math.min(MAX_SCALE, 1 + PER_PLAYER * Math.max(0, players - 1));
    }

    /** A wave's budget: its {@code base} for one player, scaled for {@code players} and grown by repeat {@code steps}. */
    public static int budget(int base, int players, int steps) {
        double grown = 1 + PER_STEP * Math.max(0, Math.min(MAX_STEPS, steps));
        return (int) Math.ceil(base * scale(players) * grown);
    }

    /** The roster's kinds open at {@code act} among the {@code named} roles (none named: every role). */
    public static List<Kind> open(List<Kind> roster, int act, Set<RaidRole> named) {
        return roster.stream().filter(k -> k.act() <= act && (named.isEmpty() || named.contains(k.role()))).toList();
    }

    /** The roles a list of picks brings. */
    public static Set<RaidRole> roles(List<Pick> picks) {
        Set<RaidRole> out = EnumSet.noneOf(RaidRole.class);
        for (Pick p : picks) if (p.count() > 0) out.add(p.kind().role());
        return out;
    }

    /**
     * One wave bought from {@code budget} against a town whose edge reads {@code fronts}: picks in roster order. The
     * total cost is at most the budget and short of it by less than the cheapest kind that fills it.
     */
    public static List<Pick> compose(int budget, List<Kind> roster, int act, Set<RaidRole> named, List<Front> fronts,
                                     Random rng) {
        List<Kind> open = open(roster, act, named);
        if (open.isEmpty() || budget <= 0) return List.of();
        Map<RaidRole, List<Kind>> byRole = new EnumMap<>(RaidRole.class);
        for (Kind k : open) byRole.computeIfAbsent(k.role(), r -> new ArrayList<>()).add(k);
        Map<RaidRole, Double> share = shares(byRole.keySet(), fronts);
        boolean line = byRole.keySet().stream().anyMatch(RaidRole::line);
        Map<Kind, Integer> counts = new LinkedHashMap<>();
        int left = budget;
        for (Map.Entry<RaidRole, List<Kind>> e : byRole.entrySet()) {
            left -= buy(e.getValue(), (int) Math.floor(share.get(e.getKey()) * budget), counts, rng);
        }
        // What the shares left over goes to the fighters, then the rest of the line (so the specialists' caps hold),
        // or, with no line, to anyone.
        left -= buy(byRole.getOrDefault(RaidRole.FIGHTER, List.of()), left, counts, rng);
        buy(line ? open.stream().filter(k -> k.role().line()).toList() : open, left, counts, rng);
        List<Pick> out = new ArrayList<>();
        for (Kind k : roster) {
            Integer n = counts.get(k);
            if (n != null && n > 0) out.add(new Pick(k, n));
        }
        return List.copyOf(out);
    }

    /**
     * Each marching role's share of the budget: fighters weigh 1; every other role {@link #FLOOR} plus how open the
     * town is to it. The line is lifted to {@link #CORE} if it falls short, and with a line no specialist takes more than
     * {@link #CAP}.
     */
    static Map<RaidRole, Double> shares(Set<RaidRole> roles, List<Front> fronts) {
        Map<RaidRole, Double> share = new EnumMap<>(RaidRole.class);
        double total = 0;
        for (RaidRole r : roles) {
            double w = r == RaidRole.FIGHTER ? 1 : FLOOR + WeakPoints.openness(r, fronts);
            share.put(r, w);
            total += w;
        }
        double lineShare = 0;
        for (Map.Entry<RaidRole, Double> e : share.entrySet()) {
            e.setValue(e.getValue() / total);
            if (e.getKey().line()) lineShare += e.getValue();
        }
        if (lineShare == 0) return share;
        if (lineShare < CORE) {
            double up = CORE / lineShare, down = (1 - CORE) / (1 - lineShare);
            share.replaceAll((r, s) -> s * (r.line() ? up : down));
        }
        share.replaceAll((r, s) -> r.line() ? s : Math.min(CAP, s));
        return share;
    }

    /** Buys kinds at random among those it can still afford until {@code points} won't buy another; returns what it spent. */
    private static int buy(List<Kind> kinds, int points, Map<Kind, Integer> counts, Random rng) {
        int spent = 0;
        while (true) {
            int can = points - spent;
            List<Kind> affordable = kinds.stream().filter(k -> k.cost() <= can).toList();
            if (affordable.isEmpty()) return spent;
            Kind k = affordable.get(rng.nextInt(affordable.size()));
            counts.merge(k, 1, Integer::sum);
            spent += k.cost();
        }
    }
}
