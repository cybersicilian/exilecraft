package com.cybersicilian.exile.rules.realm.event;

import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.history.Lineage;
import com.cybersicilian.exile.rules.realm.model.*;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;

import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

/** The mutable working copy the fold applies events to. Sorted maps keep every list in order for free. */
public final class Ledger {
    private final int version;
    private int turn;
    private int nextId;
    private final TreeMap<Integer, Holding> holdings = new TreeMap<>();
    private final TreeMap<Integer, House> houses = new TreeMap<>();
    private final TreeMap<Integer, Person> people = new TreeMap<>();
    private final TreeMap<Integer, Lineage> lineages = new TreeMap<>();
    private final TreeMap<Claim, Claim> claims = new TreeMap<>(Claim.ORDER);
    private final TreeMap<Integer, Grudge> grudges = new TreeMap<>();
    private final TreeMap<Integer, War> wars = new TreeMap<>();
    private final TreeMap<Pact, Pact> pacts = new TreeMap<>(Pact.ORDER);
    private final TreeMap<PendingSiege, PendingSiege> pending = new TreeMap<>(PendingSiege.ORDER);
    private final TreeMap<Integer, Artifact> artifacts = new TreeMap<>();
    private final TreeMap<Integer, Site> sites = new TreeMap<>();
    private final TreeMap<Integer, Beast> beasts = new TreeMap<>();
    private final TreeMap<Integer, Plot> plots = new TreeMap<>();
    private final TreeMap<String, Seat> seats = new TreeMap<>();
    private final TreeMap<String, CompanyHouse> companies = new TreeMap<>();
    private final DeJure deJure;

    private Ledger(RealmState s) {
        version = s.version();
        turn = s.turn();
        nextId = s.nextId();
        deJure = s.deJure();
        s.holdings().forEach(h -> holdings.put(h.id().v(), h));
        s.houses().forEach(h -> houses.put(h.id().v(), h));
        s.people().forEach(p -> people.put(p.id().v(), p));
        s.lineages().forEach(l -> lineages.put(l.id().v(), l));
        s.claims().forEach(c -> claims.put(c, c));
        s.grudges().forEach(g -> grudges.put(g.id().v(), g));
        s.wars().forEach(w -> wars.put(w.id().v(), w));
        s.pacts().forEach(p -> pacts.put(p, p));
        s.pending().forEach(p -> pending.put(p, p));
        s.artifacts().forEach(a -> artifacts.put(a.id().v(), a));
        s.sites().forEach(x -> sites.put(x.id().v(), x));
        s.beasts().forEach(b -> beasts.put(b.id().v(), b));
        s.plots().forEach(p -> plots.put(p.id().v(), p));
        s.seats().forEach(x -> seats.put(x.character(), x));
        s.companies().forEach(x -> companies.put(x.company(), x));
    }

    public static Ledger of(RealmState s) {
        return new Ledger(s);
    }

    public RealmState state() {
        return new RealmState(version, turn, nextId, List.copyOf(holdings.values()), List.copyOf(houses.values()),
                List.copyOf(people.values()), List.copyOf(lineages.values()), List.copyOf(claims.values()),
                List.copyOf(grudges.values()), List.copyOf(wars.values()), List.copyOf(pacts.values()),
                List.copyOf(pending.values()), List.copyOf(artifacts.values()), List.copyOf(sites.values()),
                List.copyOf(beasts.values()), List.copyOf(plots.values()), deJure, List.copyOf(seats.values()),
                List.copyOf(companies.values()));
    }

    /** Ends the season: the turn advances and pacts past their term lapse. */
    public void finish() {
        turn++;
        pacts.values().removeIf(p -> p.untilTurn() <= turn);
    }

    private void bump(long id) {
        nextId = (int) Math.max(nextId, id + 1);
    }

    private void holding(HoldingId id, UnaryOperator<Holding> f) {
        holdings.computeIfPresent(id.v(), (k, h) -> lawful(f.apply(h)));
    }

    /** A liege dissolved earlier in the same season is no liege: the holding stands alone. */
    private Holding lawful(Holding h) {
        boolean dangling = h.liege().map(l -> l.equals(h.id()) || !holdings.containsKey(l.v())).orElse(false);
        return dangling ? h.withLiege(Optional.empty(), 0, 0) : h;
    }

    private void person(Ids.PersonId id, UnaryOperator<Person> f) {
        people.computeIfPresent(id.v(), (k, p) -> f.apply(p));
    }

    private void put(Holding h) {
        holdings.put(h.id().v(), lawful(h));
        bump(h.id().v());
    }

    public void apply(RealmEvent e) {
        bump(e.id());
        switch (e) {
            case TitheMoved t -> { }
            case PersonBorn b -> {
                people.put(b.person().id().v(), b.person());
                bump(b.person().id().v());
            }
            case PersonDied d -> person(d.person(), p -> p.died(turn));
            case Married m -> {
                person(m.a(), p -> p.married(m.b()));
                person(m.b(), p -> p.married(m.a()));
            }
            case HeirSucceeded h -> {
                holding(h.holding(), x -> x.withHolder(Optional.of(h.heir()), h.legitimacy()));
                if (h.houseHead()) {
                    for (Grudge g : List.copyOf(grudges.values())) {
                        if (g.holder().equals(h.fromHouse())) grudges.put(g.id().v(), g.passedTo(h.heirHouse()));
                    }
                }
            }
            case TitleSplit t -> holding(t.holding(), x -> x.withHolder(Optional.of(t.heir()), 100)
                    .withLiege(Optional.of(t.liege()), t.opinion(), t.rate()));
            case Contested c -> person(c.heir(), p -> p.withDeed("contested"));
            case ClaimGained c -> claims.put(c.claim(), c.claim());
            case ClaimLapsed c -> claims.remove(new Claim(c.house(), c.on(), c.kind(), 0, 0, Cause.GENESIS));
            case GrudgeSworn g -> {
                grudges.put(g.grudge().id().v(), g.grudge());
                bump(g.grudge().id().v());
            }
            case GrudgeSettled g -> grudges.remove(g.grudge().v());
            case GrudgeFaded g -> grudges.remove(g.grudge().v());
            case FactionFormed f -> { }
            case DemandGranted d -> d.members().forEach(m -> holding(m, x -> x.withRate(x.titheRatePermille() * 7 / 10)));
            case DemandRefused d -> { }
            case Revolted r -> holding(r.rebel(), x -> x.withLiege(r.newLiege(), 0, r.rate()));
            case SworeFealty f -> holding(f.vassal(), x -> x.withLiege(Optional.of(f.liege()), f.opinion(), f.rate()));
            case PactMade p -> pacts.put(p.pact(), p.pact());
            // The key is the two houses and the kind; a tribute's must name a payer to be a pact at all.
            case PactBroken p -> pacts.remove(p.kind() == Pact.Kind.TRIBUTE
                    ? Pact.tribute(p.breaker(), p.other(), 0)
                    : new Pact(p.breaker(), p.other(), p.kind(), 0, false));
            case WarDeclared w -> {
                wars.put(w.war().id().v(), w.war());
                bump(w.war().id().v());
            }
            case SiegeRaised r -> pending.put(r.siege(), r.siege());
            case SiegeSettled s -> {
                pending.remove(new PendingSiege(s.war(), s.town(), 0, 0));
                wars.computeIfPresent(s.war().v(), (k, w) -> w.withScore(s.score()));
                if (s.outcome() != Outcome.HELD) s.victor().ifPresent(v -> person(v, p -> p.withDeed("siege")));
            }
            case PeaceMade p -> {
                War w = wars.remove(p.war().v());
                pending.values().removeIf(x -> x.war().equals(p.war()));
                if (w != null && p.truceUntil() > turn) {
                    Pact truce = new Pact(w.attacker(), w.defender(), Pact.Kind.TRUCE, p.truceUntil(), false);
                    pacts.put(truce, truce);
                }
            }
            case Witnessed w -> { }
            case HoldingChangedHands c -> holding(c.holding(), x -> x.withHolder(c.holder(), c.legitimacy())
                    .withLiege(c.liege(), c.opinion(), c.rate()));
            case Usurped u -> {
                put(u.title());
                for (HoldingId r : u.rehomed()) {
                    holding(r, x -> x.withLiege(Optional.of(u.title().id()), Math.max(x.opinion(), 0),
                            x.titheRatePermille()));
                }
            }
            case Elevated el -> {
                el.created().ifPresent(this::put);
                holding(el.holding(), x -> x.withLiege(el.created().map(Holding::id), 50, x.titheRatePermille()));
            }
            case Dissolved d -> {
                holdings.remove(d.holding().v());
                for (Holding h : List.copyOf(holdings.values())) {
                    if (h.liege().equals(Optional.of(d.holding()))) put(h.withLiege(Optional.empty(), 0, 0));
                }
            }
            case HamletFounded f -> put(f.barony());
            case ArtifactMade a -> {
                artifacts.put(a.artifact().id().v(), a.artifact());
                bump(a.artifact().id().v());
            }
            case ArtifactMoved m -> artifacts.computeIfPresent(m.artifact().v(),
                    (k, a) -> a.moved(m.to(), m.lostAt(), m.head().site(), e.cause()));
            case EpithetEarned ep -> person(ep.person(), p -> p.withEpithet(ep.epithet()));
            case HouseEnded h -> {
                houses.computeIfPresent(h.house().v(), (k, x) -> x.ended(turn));
                companies.values().removeIf(c -> c.house().equals(h.house()));
            }
            case HouseRaised r -> {
                houses.put(r.house().id().v(), r.house());
                people.put(r.founder().id().v(), r.founder());
                bump(r.house().id().v());
                bump(r.founder().id().v());
            }
            case SiteMade m -> {
                sites.put(m.site().id().v(), m.site());
                bump(m.site().id().v());
            }
            case SiteFell f -> sites.computeIfPresent(f.site().v(), (k, x) -> x.fallen(new Site.Fall(e.cause(), f.how())));
            case SiteRenamed r -> sites.computeIfPresent(r.site().v(), (k, x) -> x.renamed(r.name()));
            case BeastWoke w -> {
                beasts.put(w.beast().id().v(), w.beast());
                bump(w.beast().id().v());
            }
            case BeastRaided r -> beasts.computeIfPresent(r.beast().v(), (k, b) -> b.raided(r.wronged(), r.named()));
            case BeastSlain sl -> {
                beasts.computeIfPresent(sl.beast().v(), (k, b) -> b.slainBy(sl.hero(), e.cause()));
                person(sl.hero(), p -> p.withDeed("beast"));
            }
            case PlotHatched h -> {
                plots.put(h.plot().id().v(), h.plot());
                bump(h.plot().id().v());
            }
            case PlotSigned g -> plots.computeIfPresent(g.plot().v(), (k, p) -> p.signed(g.sign(), turn));
            case PlotStruck st -> {
                Plot p = plots.get(st.plot().v());
                if (p != null && houses.get(p.against().v()) != null && houses.get(p.against().v()).player()) {
                    plots.remove(st.plot().v());
                } else {
                    plots.computeIfPresent(st.plot().v(), (k, x) -> x.struck(turn));
                }
                if (p != null) person(p.plotter(), x -> x.withDeed("plot"));
            }
            case PlotFound f -> plots.remove(f.plot().v());
            case PlotAbandoned a -> plots.remove(a.plot().v());
            case Drifted d -> drift(d);
            case CompanyRaised r -> {
                houses.put(r.house().id().v(), r.house());
                companies.put(r.company(), new CompanyHouse(r.company(), r.house().id()));
                bump(r.house().id().v());
            }
            case PlayerSeated p -> {
                people.put(p.person().id().v(), p.person());
                seats.put(p.seat().character(), p.seat());
                bump(p.person().id().v());
            }
            case HouseJoined j -> person(j.person(), p -> p.inHouse(j.to()));
            case Chartered c -> put(c.barony());
            case SeatRetired r -> {
                seats.remove(r.seat().character());
                person(r.seat().person(), p -> p.alive() ? p.died(turn) : p);
            }
        }
    }

    private void drift(Drifted d) {
        for (HoldingDrift x : d.holdings()) {
            holding(x.id(), h -> h.withDrift(x.opinion(), x.lowSeasons(), x.outgrowSeasons()));
        }
        for (HeatDrift x : d.heats()) grudges.computeIfPresent(x.id().v(), (k, g) -> g.withHeat(x.heat()));
        for (Ids.PersonId id : d.folded()) {
            Person p = people.remove(id.v());
            if (p == null) continue;
            lineages.put(id.v(), new Lineage(p.id(), p.house(), p.given(), p.ordinal(), p.bornTurn(), p.diedTurn(),
                    p.father().or(p::mother)));
        }
    }
}
