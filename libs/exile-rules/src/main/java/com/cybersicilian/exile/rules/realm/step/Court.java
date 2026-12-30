package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Chartered;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.CompanyRaised;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HeirSucceeded;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HoldingChangedHands;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HouseEnded;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HouseJoined;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlayerSeated;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotAbandoned;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotFound;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotHatched;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotStruck;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SeatRetired;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SworeFealty;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Why;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.CompanyHouse;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.ArtifactId;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.PlotId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.world.CompanyView;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The last step: players in the realm records (docs/plans/ck3-layer.md). The game reports its companies each season
 * ({@code WorldView.companies}); this step gives each a house and each character a person in it, moves characters who
 * changed company, hands a house's titles on by the house's law (to its leader, or to a named heir or its eldest when
 * the holder is gone), retires the seats of characters who left the game (#2317), ends houses whose company disbanded,
 * and charters a free barony on wild land where a company's seat town stands. Then it reads the orders only players
 * give: FABRICATE a claim, SCHEME a murder, STEAL an heirloom, ABDUCT an heir, each with the same motives an NPC's plot
 * needs, EXPOSE a plot on the house that has signed (#2315), and SWEAR an oath. It runs last so no other step's salt or
 * ids move in a world without players; what it records takes effect from the next season.
 */
final class Court {
    /** A character comes into the records this many seasons past coming of age. */
    static final int SEATED_PAST_ADULT = 8;
    /** A sworn realm's opinion of its new liege, as an NPC barony's oath gives ({@link Unrest}). */
    static final int OATH_OPINION = 20;
    /** A grantee's opinion of the liege who granted it land. */
    static final int GRANT_OPINION = 50;

    private Court() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        Map<String, HouseId> house = new HashMap<>();
        for (CompanyHouse c : ix.s.companies()) if (ix.house(c.house()).living()) house.put(c.company(), c.house());
        Map<String, PersonId> seat = new HashMap<>();
        for (Seat s : ix.s.seats()) seat.put(s.character(), s.person());
        Map<HouseId, CultureId> cultures = new HashMap<>();
        Map<HouseId, PersonId> leader = new HashMap<>();
        Map<HouseId, LandId> seats = new HashMap<>();
        Map<HouseId, CompanyView.Law> laws = new HashMap<>();
        Map<HouseId, PersonId> heirs = new HashMap<>();
        Map<HouseId, List<PersonId>> roster = new HashMap<>();
        Map<PersonId, HouseId> now = new HashMap<>();
        for (CompanyView cv : ix.w.companies()) {
            if (cv.members().isEmpty() || house.containsKey(cv.company())) continue;
            int id = x.newId();
            CultureId cu = culture(ix, cv);
            House h = new House(new HouseId(id), cu, "company", Dice.hash(x.c.seed(), id, x.turn, x.step.ordinal()),
                    true, x.turn, 0);
            x.emit(new CompanyRaised(x.head(10, cv.seat().orElse(LandId.NONE), id), h, cv.company()));
            house.put(cv.company(), h.id());
            cultures.put(h.id(), cu);
        }
        Set<String> done = new HashSet<>();
        for (CompanyView cv : ix.w.companies()) {
            HouseId to = house.get(cv.company());
            if (to == null) continue;
            laws.put(to, cv.law());
            cv.seat().ifPresent(l -> seats.put(to, l));
            LandId where = cv.seat().orElse(LandId.NONE);
            for (CompanyView.Member m : cv.members()) {
                if (!done.add(m.character())) continue;
                PersonId p = seat.get(m.character());
                if (p == null) {
                    p = new PersonId(x.newId());
                    Person born = new Person(p, to, "", 1, x.turn - x.t.adultTurns() - SEATED_PAST_ADULT, 0, m.sex(),
                            Optional.empty(), Optional.empty(), Optional.empty(), Set.of(), List.of(), Optional.empty());
                    x.emit(new PlayerSeated(x.head(5, where, p.v(), to.v()), new Seat(m.character(), p), born));
                    seat.put(m.character(), p);
                } else {
                    Person was = ix.person(p);
                    if (was == null || !was.alive()) continue;
                    if (!was.house().equals(to)) {
                        x.emit(new HouseJoined(x.head(10, where, p.v(), was.house().v(), to.v()), p, was.house(), to));
                    }
                }
                roster.computeIfAbsent(to, k -> new ArrayList<>()).add(p);
                now.put(p, to);
                if (cv.heir().equals(Optional.of(m.character()))) heirs.put(to, p);
                if (m.leader() || !leader.containsKey(to)) leader.put(to, p);
            }
        }
        List<Seat> retiring = new ArrayList<>();
        if (!ix.w.companies().isEmpty()) {
            for (Seat s : ix.s.seats()) if (!done.contains(s.character())) retiring.add(s);
        }
        Set<PersonId> gone = new HashSet<>();
        retiring.forEach(s -> gone.add(s.person()));
        titles(x, new Passing(leader, laws, heirs, roster, now, gone));
        for (Seat s : retiring) x.emit(new SeatRetired(x.head(10, LandId.NONE, s.person().v()), s));
        if (!ix.w.companies().isEmpty()) {
            Set<String> reported = new HashSet<>();
            ix.w.companies().forEach(cv -> reported.add(cv.company()));
            for (CompanyHouse c : ix.s.companies()) {
                if (reported.contains(c.company()) || !ix.house(c.house()).living()) continue;
                x.emit(new HouseEnded(x.head(10, LandId.NONE, c.house().v()), c.house()));
            }
        }
        charters(x, leader, seats, cultures);
        orders(x, leader, seats);
    }

    /** The culture of the realm the seat stands in, else the first landed people's. */
    private static CultureId culture(Index ix, CompanyView cv) {
        Optional<Holding> b = cv.seat().flatMap(ix::barony);
        if (b.isPresent()) return b.get().culture();
        return ix.c.cultures().values().stream().filter(c -> c.landed()).findFirst()
                .orElse(ix.c.cultures().values().iterator().next()).id();
    }

    /**
     * This season's players' houses as reported: each house's leader, law, named heir (a member), seated members in
     * report order, and where each seated person now stands; {@code gone} are the seats retiring (#2317).
     */
    private record Passing(Map<HouseId, PersonId> leader, Map<HouseId, CompanyView.Law> laws,
                           Map<HouseId, PersonId> heirs, Map<HouseId, List<PersonId>> roster,
                           Map<PersonId, HouseId> now, Set<PersonId> gone) {
        /**
         * Who takes a title {@code from} holds, by the law of the house the holder was in: under LEADER the leader
         * (whenever the lead changes); under HEIR and ELDEST, only once the holder is gone (retired, dead or in
         * another house), the named heir or the member longest in the records, else the leader.
         */
        Optional<PersonId> next(Index ix, Person from) {
            HouseId h = from.house();
            CompanyView.Law law = laws.getOrDefault(h, CompanyView.Law.LEADER);
            Optional<PersonId> lead = Optional.ofNullable(leader.get(h));
            if (law == CompanyView.Law.LEADER) return lead;
            boolean left = gone.contains(from.id()) || !from.alive() || !h.equals(now.get(from.id()));
            if (!left) return Optional.empty();
            Optional<PersonId> pick = law == CompanyView.Law.HEIR ? Optional.ofNullable(heirs.get(h))
                    : roster.getOrDefault(h, List.of()).stream().map(ix::person).filter(p -> p != null && p.alive())
                    .min(Comparator.comparingInt(Person::bornTurn).thenComparing(Person::id)).map(Person::id);
            return pick.filter(p -> !p.equals(from.id())).or(() -> lead);
        }
    }

    /** A title held by a player's character passes by the house's law ({@link Passing#next}). */
    private static void titles(Ctx x, Passing law) {
        Index ix = x.ix;
        for (Holding h : ix.s.holdings()) {
            if (h.holder().isEmpty() || !ix.seated(h.holder().get())) continue;
            Person from = ix.person(h.holder().get());
            PersonId to = law.next(ix, from).orElse(null);
            if (to == null || to.equals(from.id())) continue;
            x.emit(new HeirSucceeded(x.head(Ctx.sal(20, h.rank()), ix.seat(h), to.v(), h.id().v()), h.id(),
                    Optional.of(from.id()), from.house(), to, from.house(), h.legitimacy(), false, false));
        }
    }

    /** Wild land under a company's seat town becomes a free barony its leader holds. */
    private static void charters(Ctx x, Map<HouseId, PersonId> leader, Map<HouseId, LandId> seats,
                                 Map<HouseId, CultureId> cultures) {
        Index ix = x.ix;
        Set<LandId> taken = new HashSet<>();
        for (CompanyHouse c : companies(x)) {
            LandId land = seats.get(c.house());
            PersonId p = leader.get(c.house());
            if (land == null || p == null || ix.barony(land).isPresent() || !taken.add(land)) continue;
            if (ix.w.lands().stream().noneMatch(l -> l.id().equals(land))) continue;
            CultureId cu = cultures.containsKey(c.house()) ? cultures.get(c.house()) : ix.house(c.house()).culture();
            Holding b = new Holding(new HoldingId(x.newId()), Rank.BARONY, List.of(land), Optional.empty(),
                    Optional.of(p), cu, 0, 0, 0, 100, true, 0);
            x.emit(new Chartered(x.head(Ctx.sal(30, Rank.BARONY), land, p.v(), c.house().v()), b));
        }
    }

    /** The links as they stand after this step's raising, by company key. */
    private static List<CompanyHouse> companies(Ctx x) {
        Map<String, CompanyHouse> all = new java.util.TreeMap<>();
        x.ix.s.companies().forEach(c -> all.put(c.company(), c));
        for (var e : x.events()) if (e instanceof CompanyRaised r) all.put(r.company(), new CompanyHouse(r.company(), r.house().id()));
        return List.copyOf(all.values());
    }

    // --- orders only players give ---

    private static void orders(Ctx x, Map<HouseId, PersonId> leader, Map<HouseId, LandId> seats) {
        Index ix = x.ix;
        Set<String> once = new HashSet<>();
        for (PlayerOrder o : ix.w.orders()) {
            House h = ix.house(o.house());
            if (h == null || !h.living() || !h.player() || !once.add(o.house().v() + ":" + o.kind())) continue;
            switch (o.kind()) {
                case FABRICATE -> fabricate(x, o.house(), new HoldingId(o.target()), seats.get(o.house()));
                case SCHEME -> scheme(x, o.house(), plotter(ix, o.house(), leader), new PersonId(o.target()));
                case STEAL -> steal(x, o.house(), plotter(ix, o.house(), leader), new ArtifactId(o.target()));
                case SWEAR -> swear(x, o.house(), new HoldingId(o.target()), seats.get(o.house()), leader);
                case ABDUCT -> abduct(x, o.house(), plotter(ix, o.house(), leader), new PersonId(o.target()));
                case EXPOSE -> expose(x, o.house(), new PlotId(o.target()));
                default -> { }
            }
        }
    }

    private static Optional<Person> plotter(Index ix, HouseId h, Map<HouseId, PersonId> leader) {
        PersonId p = leader.get(h);
        Optional<Person> who = p != null ? Optional.ofNullable(ix.person(p)) : ix.ruler(h);
        return who.filter(Person::alive).filter(q -> ix.s.plots().stream()
                .noneMatch(pl -> pl.plotter().equals(q.id()) && !pl.struck()));
    }

    /** A forged claim on a holding in reach of the house's seat, by the rule every house follows ({@link Claims}). */
    private static void fabricate(Ctx x, HouseId h, HoldingId on, LandId companySeat) {
        Index ix = x.ix;
        Holding g = ix.holding(on);
        if (g == null) return;
        Optional<LandId> home = ix.realm(h).map(ix::seat).or(() -> Optional.ofNullable(companySeat));
        if (home.isPresent() && Claims.forgeable(x, h, g, home.get())) Claims.forge(x, h, g);
    }

    /**
     * An oath (C3, #2311): a house with a free realm swears it to a greater realm within reach of its seat; a landless
     * house swears to the realm its seat town stands in, and that realm's ruler, if no player, grants it the barony
     * under the town when the ruler holds that barony directly and it is not the realm's seat. A liege takes any oath
     * from a house it is not at war with.
     */
    private static void swear(Ctx x, HouseId h, HoldingId to, LandId companySeat, Map<HouseId, PersonId> leader) {
        Index ix = x.ix;
        PersonId p = leader.get(h);
        CouncilOptions.oath(ix, h, ix.holding(to), companySeat, p != null).ifPresent(o -> {
            Holding g = o.subject();
            if (o.grant()) {
                x.emit(new HoldingChangedHands(x.head(Ctx.sal(30, g.rank()), ix.seat(g), p.v(), g.id().v()), g.id(),
                        Optional.of(p), g.liege(), GRANT_OPINION, o.tithePermille(), 100, Why.GRANTED));
            } else {
                x.emit(new SworeFealty(x.head(Ctx.sal(35, g.rank()), ix.seat(g), h.v(), g.id().v(), to.v()), g.id(),
                        to, OATH_OPINION, o.tithePermille()));
            }
        });
    }

    /** Run just the chosen plot in an isolated context. No events escape into the season. */
    static boolean canPlot(Index ix, HouseId h, PersonId leader, PlayerOrder.Kind kind, int target) {
        Ctx preview = new Ctx(ix, Step.COURT, List.of(), ix.s.nextId(), new Purses());
        Optional<Person> who = plotter(ix, h, leader == null ? Map.of() : Map.of(h, leader));
        switch (kind) {
            case SCHEME -> scheme(preview, h, who, new PersonId(target));
            case STEAL -> steal(preview, h, who, new ArtifactId(target));
            case ABDUCT -> abduct(preview, h, who, new PersonId(target));
            default -> { return false; }
        }
        return !preview.events().isEmpty();
    }

    /** A murder plot, for a claim the house holds on one of the victim's titles or a hot grudge on the victim's house. */
    private static void scheme(Ctx x, HouseId h, Optional<Person> plotter, PersonId victim) {
        Index ix = x.ix;
        Person v = ix.person(victim);
        if (plotter.isEmpty() || v == null || !v.alive() || v.house().equals(h) || !ix.house(v.house()).living()) return;
        if (ix.s.plots().stream().anyMatch(p -> p.victim().equals(Optional.of(victim)))) return;
        Optional<Cause> why = Optional.empty();
        Plot.Motive motive = Plot.Motive.CLAIM;
        for (Claim c : ix.s.claims()) {
            if (c.house().equals(h) && ix.heldBy(victim).stream().anyMatch(t -> t.id().equals(c.on()))) {
                why = Optional.of(c.cause());
                break;
            }
        }
        if (why.isEmpty()) {
            why = hot(ix, h, v.house());
            motive = Plot.Motive.GRUDGE;
        }
        if (why.isEmpty()) return;
        Plot.Method[] ways = {Plot.Method.BLADES, Plot.Method.POISON, Plot.Method.KNIFE};
        hatch(x, plotter.get(), h, v.house(), Plot.Kind.MURDER, ways[x.pick(h.v(), 2, ways.length)], motive,
                Optional.of(victim), Optional.empty(), why.get());
    }

    /** A theft of an heirloom the house's forebear made, or one held by a house it bears a hot grudge. */
    private static void steal(Ctx x, HouseId h, Optional<Person> plotter, ArtifactId prize) {
        Index ix = x.ix;
        Artifact a = ix.s.artifacts().stream().filter(r -> r.id().equals(prize)).findFirst().orElse(null);
        if (plotter.isEmpty() || a == null || a.holder().isEmpty() || a.holder().get().equals(h)) return;
        HouseId from = a.holder().get();
        if (!ix.house(from).living() || ix.s.plots().stream().anyMatch(p -> p.prize().equals(Optional.of(prize)))) return;
        Person maker = ix.person(a.maker());
        boolean forebear = maker != null ? maker.house().equals(h)
                : ix.s.lineages().stream().anyMatch(l -> l.id().equals(a.maker()) && l.house().equals(h));
        Optional<Cause> why = forebear ? Optional.of(a.life().isEmpty() ? Cause.GENESIS : a.life().get(0))
                : hot(ix, h, from);
        if (why.isEmpty()) return;
        hatch(x, plotter.get(), h, from, Plot.Kind.THEFT, Plot.Method.HAND,
                forebear ? Plot.Motive.HEIRLOOM : Plot.Motive.GRUDGE, Optional.empty(), Optional.of(prize), why.get());
    }

    /**
     * An heir taken to be raised as a ward in the house (#2315): a living child of a titled person of an NPC house,
     * holding nothing and seated by no player, for a claim the house holds on one of the parent's titles (father's
     * first) or a hot grudge on the heir's house. Struck, the heir joins the house; found, a hot grudge follows.
     */
    private static void abduct(Ctx x, HouseId h, Optional<Person> plotter, PersonId heir) {
        Index ix = x.ix;
        Person v = ix.person(heir);
        if (plotter.isEmpty() || v == null || !v.alive() || v.house().equals(h) || ix.seated(heir)) return;
        House from = ix.house(v.house());
        if (from == null || !from.living() || from.player() || !ix.heldBy(heir).isEmpty()) return;
        if (ix.s.plots().stream().anyMatch(p -> p.victim().equals(Optional.of(heir)))) return;
        List<Holding> parents = new ArrayList<>();
        v.father().ifPresent(f -> parents.addAll(ix.heldBy(f)));
        v.mother().ifPresent(m -> parents.addAll(ix.heldBy(m)));
        if (parents.isEmpty()) return;
        Optional<Cause> why = Optional.empty();
        Plot.Motive motive = Plot.Motive.CLAIM;
        for (Claim c : ix.s.claims()) {
            if (c.house().equals(h) && parents.stream().anyMatch(t -> t.id().equals(c.on()))) {
                why = Optional.of(c.cause());
                break;
            }
        }
        if (why.isEmpty()) {
            why = hot(ix, h, v.house());
            motive = Plot.Motive.GRUDGE;
        }
        if (why.isEmpty()) return;
        Plot.Method[] ways = {Plot.Method.BLADES, Plot.Method.KNIFE};
        hatch(x, plotter.get(), h, v.house(), Plot.Kind.ABDUCT, ways[x.pick(h.v(), 3, ways.length)], motive,
                Optional.of(heir), Optional.empty(), why.get());
    }

    /**
     * A plot on the house that has signed, followed up (#2315): the sign is the motive, and the deed brings the plot to
     * light as finding it would, with the grudge that follows. Not one already found, abandoned or struck this season.
     */
    private static void expose(Ctx x, HouseId h, PlotId id) {
        Plot p = x.ix.s.plots().stream().filter(q -> q.id().equals(id)).findFirst().orElse(null);
        if (p == null || !p.against().equals(h) || p.sign().isEmpty() || p.struck()) return;
        boolean over = x.prior.stream().anyMatch(e -> e instanceof PlotFound f && f.plot().equals(id)
                || e instanceof PlotAbandoned a && a.plot().equals(id)
                || e instanceof PlotStruck s && s.plot().equals(id));
        if (!over) Plots.found(x, p, Plot.exposedBy(p.sign().get()));
    }

    /** The cause of the hottest grudge the house bears {@code against}, if hot enough for a plot. */
    private static Optional<Cause> hot(Index ix, HouseId h, HouseId against) {
        return ix.s.grudges().stream().filter(g -> g.holder().equals(h) && g.against().equals(against)
                && g.heat() >= Plots.GRUDGE_HEAT).max(java.util.Comparator.comparingInt(Grudge::heat)
                .thenComparing(g -> -g.id().v())).map(Grudge::cause);
    }

    private static void hatch(Ctx x, Person plotter, HouseId h, HouseId against, Plot.Kind kind, Plot.Method m,
                              Plot.Motive motive, Optional<PersonId> victim, Optional<ArtifactId> prize, Cause why) {
        int ripe = x.turn + Plots.RIPE_MIN + x.pick(plotter.id().v(), 6, Plots.RIPE_SPREAD);
        Plot plot = new Plot(new PlotId(x.newId()), kind, m, motive, plotter.id(), h, against, victim, prize, x.turn,
                ripe, Optional.empty(), 0, 0, why);
        x.emit(new PlotHatched(x.head(0, Plots.home(x.ix, against), List.of(why), plotter.id().v(), against.v()), plot));
    }
}
