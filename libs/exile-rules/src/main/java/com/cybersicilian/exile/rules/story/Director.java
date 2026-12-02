package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Exile AI's director (docs/exile-ai.md): pure, seeded code that turns a history into questlines. It finds every lead
 * the ledger offers, weighs them (the history's weight plus a {@link Choices} nudge), and takes the strongest while
 * spreading them over houses (every house its share before any house more) and capping each archetype; then the most
 * powerful houses' crises become their order lines. Every
 * questline is checked; a failing one is rejected with its reasons, never shown.
 */
public final class Director {
    private Director() {
    }

    /**
     * @param maxQuestlines questlines a world plans at once
     * @param perHouse      questlines one house is patron of before any house has more (a spread, not a limit)
     * @param perArchetype  questlines of one archetype, so a world's are varied
     * @param orderLines    houses whose crisis becomes an order line, most powerful first
     * @param memoryYears   years a sack stays a board job; older ones are history, not need
     * @param bargainers    peoples who deal with players and offer bargains (data: the pack's peoples)
     * @param ringActs      the first act of each ring, Wake out (docs/dyes.md: Wake 0, Settling 1, Frontier 3,
     *                      Hardlands 5, Outlands 7)
     */
    public record Config(int maxQuestlines, int perHouse, int perArchetype, int orderLines, int memoryYears,
                         Set<CultureId> bargainers, List<Integer> ringActs) {
        public Config {
            bargainers = Set.copyOf(bargainers);
            ringActs = List.copyOf(ringActs);
        }

        public static Config defaults() {
            return new Config(24, 2, 4, 3, 30, Set.of(new CultureId("hollowed"), new CultureId("gleaning")),
                    List.of(0, 1, 3, 5, 7));
        }

        /** The acts a ring spans: from its first act to the act before the next ring's. */
        public ActBand band(int ring) {
            int r = Math.max(0, Math.min(ring, ringActs.size() - 1));
            int lo = ringActs.get(r);
            int hi = r + 1 < ringActs.size() ? ringActs.get(r + 1) - 1 : lo + 1;
            return new ActBand(lo, Math.max(lo, hi));
        }
    }

    public record Plan(List<Questline> questlines, List<String> rejected) {
        public Plan {
            questlines = List.copyOf(questlines);
            rejected = List.copyOf(rejected);
        }
    }

    private record Weighed(Lead lead, double weight) {
    }

    /**
     * Reads open questlines against the world as it is now (§ When the cast dies, #1695): each stands, is recast to
     * the living, or closes with a reason. Run after every world turn and after a death in play.
     */
    public static List<Adapted> adapt(List<Questline> open, StoryWorld now) {
        return Adapt.all(open, now);
    }

    public static Plan plan(StoryWorld w, Config cfg, Choices choices) {
        List<Weighed> ranked = new ArrayList<>();
        for (Lead l : Hooks.find(w, cfg)) ranked.add(new Weighed(l, l.weight() + 20 * choices.score(l)));
        ranked.sort(Comparator.comparingDouble(Weighed::weight).reversed()
                .thenComparing(x -> x.lead().subject()).thenComparing(x -> x.lead().archetype()));
        Set<String> subjects = new HashSet<>();
        Map<HouseId, Integer> perHouse = new HashMap<>();
        Map<Archetype, Integer> perArchetype = new EnumMap<>(Archetype.class);
        List<Questline> out = new ArrayList<>();
        List<String> rejected = new ArrayList<>();
        // Spread over houses first; a world with few houses then fills its quota a house's share at a time.
        for (int cap = cfg.perHouse(); out.size() < cfg.maxQuestlines(); cap += cfg.perHouse()) {
            int before = out.size();
            for (Weighed x : ranked) {
                if (out.size() >= cfg.maxQuestlines()) break;
                Lead l = x.lead();
                HouseId h = l.patronHouse(w);
                if (subjects.contains(l.subject()) || perHouse.getOrDefault(h, 0) >= cap
                        || perArchetype.getOrDefault(l.archetype(), 0) >= cfg.perArchetype()) {
                    continue;
                }
                subjects.add(l.subject());
                Questline q = Arcs.build(l, choices.shape(l), w, cfg);
                List<String> bad = Checks.check(q, w);
                if (!bad.isEmpty()) {
                    rejected.add(q.id() + ": " + String.join("; ", bad));
                    continue;
                }
                out.add(q);
                perHouse.merge(h, 1, Integer::sum);
                perArchetype.merge(l.archetype(), 1, Integer::sum);
            }
            if (out.size() == before) break;
        }
        orderLines(out, w, cfg, rejected);
        return new Plan(out, rejected);
    }

    private record Crisis(int index, HouseId house, long power) {
    }

    /** The most powerful patron houses' first crisis becomes their order line. A bargain is a people's offer, not a
     * house's crisis, so it never does. */
    private static void orderLines(List<Questline> out, StoryWorld w, Config cfg, List<String> rejected) {
        List<Crisis> crises = new ArrayList<>();
        Set<HouseId> seen = new HashSet<>();
        for (int i = 0; i < out.size(); i++) {
            Questline q = out.get(i);
            if (q.archetype() == Archetype.BARGAIN) continue;
            HouseId h = w.houseOf(((Ref.PersonRef) q.role(Role.PATRON).orElseThrow()).id()).orElseThrow();
            Optional<Holding> realm = w.realm(h);
            if (realm.isEmpty() || !seen.add(h)) continue;
            crises.add(new Crisis(i, h, w.ix.power(realm.get())));
        }
        crises.sort(Comparator.comparingLong(Crisis::power).reversed().thenComparing(Crisis::house));
        for (Crisis c : crises.subList(0, Math.min(cfg.orderLines(), crises.size()))) {
            Questline o = Orders.wrap(out.get(c.index()), w);
            List<String> bad = Checks.check(o, w);
            if (bad.isEmpty()) out.set(c.index(), o);
            else rejected.add(o.id() + ": " + String.join("; ", bad));
        }
    }
}
