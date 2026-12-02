package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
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
     * @param tieWeight     what a player's tie in the cast adds to a lead's weight when planning for them: in full for
     *                      a friend who asks or a fallen friend, a rival to act against; a third of it anywhere else
     */
    public record Config(int maxQuestlines, int perHouse, int perArchetype, int orderLines, int memoryYears,
                         Set<CultureId> bargainers, List<Integer> ringActs, int tieWeight) {
        public Config {
            bargainers = Set.copyOf(bargainers);
            ringActs = List.copyOf(ringActs);
        }

        public static Config defaults() {
            return new Config(24, 2, 4, 3, 30, Set.of(new CultureId("hollowed"), new CultureId("gleaning")),
                    List.of(0, 1, 3, 5, 7), 30);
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
        return planFor(w, cfg, choices, List.of());
    }

    /**
     * Plans for one player (docs/exile-ai.md § Questlines from events, #1696): stories happen to people they know. A
     * lead whose cast holds one of their ties weighs more ({@link Config#tieWeight}), and where the ledger leaves the
     * witness open (any third house's ruler), a figure they know is cast.
     */
    public static Plan planFor(StoryWorld w, Config cfg, Choices choices, List<Bond> ties) {
        List<Weighed> ranked = new ArrayList<>();
        for (Lead found : Hooks.find(w, cfg)) {
            Lead l = knownWitness(found, ties, w);
            ranked.add(new Weighed(l, l.weight() + 20 * choices.score(l) + tied(l, ties, cfg.tieWeight())));
        }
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

    private static final Set<Role> FOR = EnumSet.of(Role.PATRON, Role.CLAIMANT, Role.HEIR, Role.FIGURE, Role.FALLEN);
    private static final Set<Role> AGAINST = EnumSet.of(Role.TARGET, Role.RIVAL, Role.HOLDER);

    /** What the player's ties in the cast add: a friend asking or fallen, a rival to act against, anyone else known. */
    private static int tied(Lead l, List<Bond> ties, int full) {
        int add = 0;
        for (Cast c : l.cast()) {
            if (!(c.ref() instanceof Ref.PersonRef p)) continue;
            Optional<Bond> b = Bonds.with(ties, p.id());
            if (b.isEmpty()) continue;
            boolean warm = b.get().kind().warm();
            add += warm && FOR.contains(c.role()) || !warm && AGAINST.contains(c.role()) ? full : full / 3;
        }
        return add;
    }

    /** The lead with a figure the player knows as its witness, where one rules a third house: a friend first. */
    private static Lead knownWitness(Lead l, List<Bond> ties, StoryWorld w) {
        if (ties.isEmpty() || !l.has(Role.WITNESS)) return l;
        Set<HouseId> away = new HashSet<>();
        Set<PersonId> cast = new HashSet<>();
        for (Cast c : l.cast()) {
            if (c.ref() instanceof Ref.PersonRef p && c.role() != Role.WITNESS) {
                cast.add(p.id());
                w.houseOf(p.id()).ifPresent(away::add);
            }
        }
        Optional<PersonId> known = ties.stream()
                .sorted(Comparator.comparing((Bond b) -> !b.kind().warm()).thenComparingInt(b -> b.other().v()))
                .map(Bond::other)
                .filter(p -> !cast.contains(p) && w.alive(p))
                .filter(p -> w.houseOf(p).filter(h -> !away.contains(h) && !w.ix.house(h).player()
                        && w.ruler(h).filter(r -> r.id().equals(p)).isPresent()).isPresent())
                .findFirst();
        if (known.isEmpty()) return l;
        List<Cast> recast = l.cast().stream()
                .map(c -> c.role() == Role.WITNESS ? new Cast(Role.WITNESS, Ref.of(known.get())) : c).toList();
        return new Lead(l.hook(), l.archetype(), l.subject(), recast, l.shapes(), l.weight());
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
