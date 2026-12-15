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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Exile AI's director (docs/exile-ai.md): pure, seeded code that turns a history into questlines. It finds every lead
 * the ledger offers, weighs them (the history's weight plus a {@link Choices} nudge), and takes the strongest while
 * spreading them over houses (every house its share before any house more) and capping each archetype. Each is told
 * the way least like what came before ({@link Variety}); a lead that could only repeat something waits until nothing
 * else is left. Then the most powerful houses' crises become their order lines, none leading with the tenor the world's
 * saga leads with. Every questline is checked; a lead
 * with no telling that passes is rejected with its reasons, never shown.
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
     * @param sagaLeads     V5 (#1732): the world's saga is a storyline too, so no order line leads with its tenor. On in
     *                      play ({@link #inPlay()}); off in the defaults, which the golden plans were printed with
     */
    public record Config(int maxQuestlines, int perHouse, int perArchetype, int orderLines, int memoryYears,
                         Set<CultureId> bargainers, List<Integer> ringActs, int tieWeight, boolean sagaLeads) {
        public Config {
            bargainers = Set.copyOf(bargainers);
            ringActs = List.copyOf(ringActs);
        }

        public static Config defaults() {
            return new Config(24, 2, 4, 3, 30, Set.of(new CultureId("hollowed"), new CultureId("gleaning")),
                    List.of(0, 1, 3, 5, 7), 30, false);
        }

        /** The tuning the game plans with: the defaults, with the saga's tenor kept from the order lines. */
        public static Config inPlay() {
            Config d = defaults();
            return new Config(d.maxQuestlines, d.perHouse, d.perArchetype, d.orderLines, d.memoryYears, d.bargainers,
                    d.ringActs, d.tieWeight, true);
        }

        /** The acts a ring spans: from its first act to the act before the next ring's. */
        public ActBand band(int ring) {
            int r = Math.max(0, Math.min(ring, ringActs.size() - 1));
            int lo = ringActs.get(r);
            int hi = r + 1 < ringActs.size() ? ringActs.get(r + 1) - 1 : lo + 1;
            return new ActBand(lo, Math.max(lo, hi));
        }
    }

    /** {@code repeats} are the questlines that tell something again, taken because nothing else was left. */
    public record Plan(List<Questline> questlines, List<String> rejected, List<String> repeats) {
        public Plan {
            questlines = List.copyOf(questlines);
            rejected = List.copyOf(rejected);
            repeats = List.copyOf(repeats);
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
        return planFor(w, cfg, choices, List.of(), Variety.Memory.none());
    }

    /**
     * Plans for one player (docs/exile-ai.md § Questlines from events, #1696): stories happen to people they know. A
     * lead whose cast holds one of their ties weighs more ({@link Config#tieWeight}), and where the ledger leaves the
     * witness open (any third house's ruler), a figure they know is cast. What they and the world have been told
     * already ({@code memory}, #1729) is not told again while anything else is left.
     */
    public static Plan planFor(StoryWorld w, Config cfg, Choices choices, List<Bond> ties, Variety.Memory memory) {
        List<Weighed> ranked = new ArrayList<>();
        List<Lead> hooks = Hooks.find(w, cfg);
        // V5 (#1732): the world's saga is a storyline too, and no order line leads with its tenor.
        Optional<Tenor> saga = cfg.sagaLeads() ? Saga.among(hooks, w, cfg).flatMap(s -> s.tenor(w)) : Optional.empty();
        for (Lead found : hooks) {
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
        List<String> repeats = new ArrayList<>();
        Map<Lead, List<Questline>> tellings = new HashMap<>();
        Map<String, Lead> leads = new HashMap<>();
        Variety variety = new Variety(memory, w);
        saga.ifPresent(variety::leads);
        boolean again = false;
        int cap = cfg.perHouse();
        // Spread over houses first; a world with few houses then fills its quota a house's share at a time. Only when
        // nothing new is left are leads that would repeat something taken.
        while (out.size() < cfg.maxQuestlines()) {
            int before = out.size();
            for (Weighed x : ranked) {
                if (out.size() >= cfg.maxQuestlines()) break;
                Lead l = x.lead();
                HouseId h = l.patronHouse(w);
                if (subjects.contains(l.subject()) || perHouse.getOrDefault(h, 0) >= cap
                        || perArchetype.getOrDefault(l.archetype(), 0) >= cfg.perArchetype()) {
                    continue;
                }
                List<Questline> options = tellings.get(l);
                if (options == null) {
                    options = Tellings.of(l, w, cfg, rejected);
                    tellings.put(l, options);
                }
                if (options.isEmpty()) {
                    subjects.add(l.subject());
                    continue;
                }
                Variety.Pick pick = variety.pick(l, options, choices);
                if (pick.repeat() && !again) continue;
                subjects.add(l.subject());
                Questline q = pick.questline();
                if (pick.repeat()) repeats.add(q.id());
                if (q.storyline()) q = Variety.moved(q);
                variety.take(q);
                out.add(q);
                leads.put(q.id(), l);
                perHouse.merge(h, 1, Integer::sum);
                perArchetype.merge(l.archetype(), 1, Integer::sum);
            }
            if (out.size() > before) cap += cfg.perHouse();
            else if (!again) again = true;
            else break;
        }
        orderLines(out, q -> tellings.get(leads.get(q.id())), variety, w, cfg, rejected);
        return new Plan(out, rejected, repeats);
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

    /** A house's questlines by place in the plan, any of which could be the crisis its line climbs to. */
    private record Line(HouseId house, long power, List<Integer> crises) {
    }

    /**
     * The most powerful patron houses' crises become their order lines. A bargain is a people's offer, not a house's
     * crisis, so it never does. A line leads with a tenor no other storyline does: the house's first crisis that can be
     * told so is taken, and a house with none waits until every other house has been asked.
     */
    private static void orderLines(List<Questline> out, Function<Questline, List<Questline>> tellings,
                                   Variety variety, StoryWorld w, Config cfg, List<String> rejected) {
        Map<HouseId, Line> lines = new LinkedHashMap<>();
        for (int i = 0; i < out.size(); i++) {
            Questline q = out.get(i);
            if (q.archetype() == Archetype.BARGAIN) continue;
            HouseId h = w.houseOf(((Ref.PersonRef) q.role(Role.PATRON).orElseThrow()).id()).orElseThrow();
            Optional<Holding> realm = w.realm(h);
            if (realm.isEmpty()) continue;
            lines.computeIfAbsent(h, k -> new Line(k, w.ix.power(realm.get()), new ArrayList<>())).crises().add(i);
        }
        List<Line> ranked = new ArrayList<>(lines.values());
        ranked.sort(Comparator.comparingLong(Line::power).reversed().thenComparing(Line::house));
        int left = cfg.orderLines();
        List<Line> waiting = new ArrayList<>();
        for (Line l : ranked) {
            if (left == 0) return;
            Optional<Integer> free = l.crises().stream()
                    .filter(i -> variety.leading(out.get(i), tellings.apply(out.get(i))).isPresent()).findFirst();
            if (free.isEmpty()) waiting.add(l);
            else if (wrap(out, free.get(), tellings, variety, w, rejected)) left--;
        }
        for (Line l : waiting) {
            if (left == 0) return;
            if (wrap(out, l.crises().get(0), tellings, variety, w, rejected)) left--;
        }
    }

    private static boolean wrap(List<Questline> out, int i, Function<Questline, List<Questline>> tellings,
                                Variety variety, StoryWorld w, List<String> rejected) {
        Questline crisis = out.get(i);
        Questline told = variety.leading(crisis, tellings.apply(crisis)).orElse(crisis);
        Questline o = Variety.moved(Orders.wrap(told, w));
        List<String> bad = Checks.check(o, w);
        if (!bad.isEmpty()) {
            rejected.add(o.id() + ": " + String.join("; ", bad));
            return false;
        }
        variety.drop(crisis);
        variety.take(o);
        out.set(i, o);
        return true;
    }
}
