package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.codec.RealmCodec;
import com.cybersicilian.exile.rules.realm.event.Apply;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.CompanyHouse;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.GrudgeId;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.PlotId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.CompanyView;
import com.cybersicilian.exile.rules.realm.step.CouncilOptions;
import com.cybersicilian.exile.rules.realm.step.Forecast;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Players in the realm records (docs/plans/ck3-layer.md): companies get houses and characters people; joining moves a
 * person, a new leader takes the house's titles, a disbanded company's house ends, a company's seat on wild land is
 * chartered as a free barony, seated people never die of age, a forged claim needs reach (and NPC rulers forge too),
 * a player's war needs a reason, a named heir takes the titles when their holder leaves the game, and a deleted
 * character's seat retires, and a player house abducts an heir or exposes a plot whose sign it saw. Every season folds exactly, and records without players read and write as before.
 */
class RealmPlayersTest {
    private static final String A = "00000000-0000-4000-8000-00000000000a";
    private static final String B = "00000000-0000-4000-8000-00000000000b";
    private static final String C = "00000000-0000-4000-8000-00000000000c";

    private record Run(RealmState s, WorldView w, TurnConfig c, Geo geo) {
        Run turn(List<CompanyView> companies, List<PlayerOrder> orders, List<RealmEvent> out) {
            WorldView in = new WorldView(w.lands(), w.towns(), w.ties(), List.of(), List.of(), orders, companies);
            TurnResult r = WorldTurn.run(s, in, c, geo);
            assertEquals(r.next(), Apply.fold(s, r.events()), "the season folds");
            out.addAll(r.events());
            return new Run(r.next(), in.withTowns(w.towns(), w.ties()), c, geo);
        }

        Index ix() {
            return new Index(s, w, geo, c);
        }

        PersonId person(String character) {
            return s.seats().stream().filter(x -> x.character().equals(character)).findFirst().orElseThrow().person();
        }

        HouseId house(String company) {
            return s.companies().stream().filter(x -> x.company().equals(company)).map(CompanyHouse::house)
                    .findFirst().orElseThrow();
        }
    }

    private static Run start() {
        RealmFixture.Setup f = RealmFixture.setup(7, 40);
        History.Outcome o = History.run(f.genesis(), f.world(), f.config(), 40, (r, w) -> { });
        return new Run(o.state(), o.world(), f.config(), Geo.of(f.lands()));
    }

    private static CompanyView.Member m(String who, boolean leader) {
        return new CompanyView.Member(who, Person.Sex.FEMALE, leader);
    }

    private static LandId wild(Run r) {
        Index ix = r.ix();
        return r.w().lands().stream().map(l -> l.id()).filter(l -> ix.barony(l).isEmpty()).findFirst().orElseThrow();
    }

    private static <T extends RealmEvent> long count(List<RealmEvent> es, Class<T> k) {
        return es.stream().filter(k::isInstance).count();
    }

    @Test
    void companiesJoinChartersLeadersAndDisbanding() {
        Run r = start();
        LandId land = wild(r);
        List<RealmEvent> e1 = new ArrayList<>();
        r = r.turn(List.of(new CompanyView("c:" + C, Optional.empty(), List.of(m(C, true))),
                new CompanyView("house-1", Optional.of(land), List.of(m(A, true), m(B, false)))), List.of(), e1);
        assertEquals(2, count(e1, RealmEvent.CompanyRaised.class));
        assertEquals(3, count(e1, RealmEvent.PlayerSeated.class));
        assertEquals(1, count(e1, RealmEvent.Chartered.class));
        Holding barony = r.ix().barony(land).orElseThrow();
        assertTrue(barony.chartered() && barony.liege().isEmpty(), "a free chartered barony");
        assertEquals(Optional.of(r.person(A)), barony.holder(), "the leader holds it");
        assertTrue(r.ix().house(r.house("house-1")).player());

        List<RealmEvent> e2 = new ArrayList<>();
        HouseId h1 = r.house("house-1");
        r = r.turn(List.of(new CompanyView("house-1", Optional.of(land), List.of(m(A, false), m(B, true), m(C, false)))),
                List.of(), e2);
        assertEquals(1, count(e2, RealmEvent.HouseJoined.class), "the lone character joins");
        assertEquals(h1, r.ix().person(r.person(C)).house());
        assertEquals(Optional.of(r.person(B)), r.ix().barony(land).orElseThrow().holder(), "the new leader holds it");
        assertEquals(1, count(e2, RealmEvent.HouseEnded.class), "the lone character's own house ends with its company");

        List<RealmEvent> e3 = new ArrayList<>();
        r = r.turn(List.of(new CompanyView("c:" + A, Optional.empty(), List.of(m(A, true))),
                new CompanyView("c:" + B, Optional.empty(), List.of(m(B, true))),
                new CompanyView("c:" + C, Optional.empty(), List.of(m(C, true)))), List.of(), e3);
        assertTrue(e3.stream().anyMatch(e -> e instanceof RealmEvent.HouseEnded he && he.house().equals(h1)));
        assertEquals(3, count(e3, RealmEvent.HouseJoined.class));
        assertFalse(r.ix().house(h1).living());
        assertEquals(Optional.of(r.person(B)), r.ix().barony(land).orElseThrow().holder(), "titles go with the person");
    }

    @Test
    void aNamedHeirTakesTheTitlesWhenTheHolderRetires() {
        Run r = start();
        LandId land = wild(r);
        CompanyView.Law law = CompanyView.Law.HEIR;
        Optional<String> heir = Optional.of(C);
        r = r.turn(List.of(new CompanyView("house-1", Optional.of(land), List.of(m(A, true), m(B, false), m(C, false)),
                law, heir)), List.of(), new ArrayList<>());
        PersonId a = r.person(A);
        assertEquals(Optional.of(a), r.ix().barony(land).orElseThrow().holder(), "the leader holds the charter");
        r = r.turn(List.of(new CompanyView("house-1", Optional.of(land), List.of(m(A, false), m(B, true), m(C, false)),
                law, heir)), List.of(), new ArrayList<>());
        assertEquals(Optional.of(a), r.ix().barony(land).orElseThrow().holder(),
                "under an heir law the titles stay with their holder when the lead changes");
        List<RealmEvent> e = new ArrayList<>();
        r = r.turn(List.of(new CompanyView("house-1", Optional.of(land), List.of(m(B, true), m(C, false)), law, heir)),
                List.of(), e);
        assertEquals(1, count(e, RealmEvent.SeatRetired.class), "the deleted character's seat retires");
        assertEquals(Optional.of(r.person(C)), r.ix().barony(land).orElseThrow().holder(), "the named heir takes them");
        assertFalse(r.ix().person(a).alive(), "the retired person leaves the records");
        assertTrue(r.s().seats().stream().noneMatch(x -> x.character().equals(A)), "and holds no seat");
    }

    @Test
    void aLoneRetiredCharactersTitlesPassByTheirPeoplesLaw() {
        Run r = start();
        LandId land = wild(r);
        r = r.turn(List.of(new CompanyView("c:" + A, Optional.of(land), List.of(m(A, true))),
                new CompanyView("c:" + B, Optional.empty(), List.of(m(B, true)))), List.of(), new ArrayList<>());
        PersonId a = r.person(A);
        HouseId h = r.house("c:" + A);
        assertEquals(Optional.of(a), r.ix().barony(land).orElseThrow().holder());
        List<RealmEvent> e = new ArrayList<>();
        List<CompanyView> rest = List.of(new CompanyView("c:" + B, Optional.empty(), List.of(m(B, true))));
        r = r.turn(rest, List.of(), e);
        assertEquals(1, count(e, RealmEvent.SeatRetired.class));
        assertTrue(e.stream().anyMatch(x -> x instanceof RealmEvent.HouseEnded he && he.house().equals(h)),
                "a company that is gone ends its house");
        r = r.turn(rest, List.of(), new ArrayList<>());
        assertFalse(r.ix().barony(land).map(Holding::holder).orElse(Optional.empty()).equals(Optional.of(a)),
                "with no one left in the house, the title passes as anyone's does");
    }

    /** The same records with a grudge, a plot or both added (ids from the counter, lists kept sorted). */
    private static Run with(Run r, Optional<Grudge> grudge, Optional<Plot> plot) {
        RealmState s = r.s();
        List<Grudge> grudges = new ArrayList<>(s.grudges());
        grudge.ifPresent(grudges::add);
        List<Plot> plots = new ArrayList<>(s.plots());
        plot.ifPresent(plots::add);
        int next = s.nextId() + 2;
        RealmState t = new RealmState(s.version(), s.turn(), next, s.holdings(), s.houses(), s.people(), s.lineages(),
                s.claims(), grudges, s.wars(), s.pacts(), s.pending(), s.artifacts(), s.sites(), s.beasts(), plots,
                s.deJure(), s.seats(), s.companies()).checkSorted();
        return new Run(t, r.w(), r.c(), r.geo());
    }

    private static Grudge hot(Run r, HouseId holder, HouseId against) {
        return new Grudge(new GrudgeId(r.s().nextId()), holder, against, Grudge.Tag.BETRAYED, 95, Optional.empty(),
                r.s().turn(), Cause.GENESIS);
    }

    @Test
    void aPlayerHouseAbductsAnHeirForAMotiveAndTheAbductionStrikesOrIsFound() {
        Run r = start();
        List<CompanyView> roster = List.of(new CompanyView("house-1", Optional.of(wild(r)), List.of(m(A, true))));
        r = r.turn(roster, List.of(), new ArrayList<>());
        HouseId h = r.house("house-1");
        Index ix = r.ix();
        Optional<Person> heir = r.s().people().stream().filter(p -> p.alive() && !ix.house(p.house()).player()
                && ix.house(p.house()).living() && ix.heldBy(p.id()).isEmpty()
                && Stream.of(p.father(), p.mother()).flatMap(Optional::stream).anyMatch(q -> !ix.heldBy(q).isEmpty()))
                .findFirst();
        assumeTrue(heir.isPresent(), "the fixture has a titled person's child");
        Person v = heir.get();
        PlayerOrder abduct = new PlayerOrder(h, PlayerOrder.Kind.ABDUCT, v.id().v());
        List<RealmEvent> e = new ArrayList<>();
        r = r.turn(roster, List.of(abduct), e);
        assertTrue(e.stream().noneMatch(x -> x instanceof RealmEvent.PlotHatched), "no abduction without a motive");
        r = with(r, Optional.of(hot(r, h, v.house())), Optional.empty());
        e.clear();
        r = r.turn(roster, List.of(abduct), e);
        Plot plot = e.stream().filter(x -> x instanceof RealmEvent.PlotHatched)
                .map(x -> ((RealmEvent.PlotHatched) x).plot()).findFirst().orElseThrow();
        assertEquals(Plot.Kind.ABDUCT, plot.kind());
        assertEquals(Plot.Motive.GRUDGE, plot.motive(), "a hot grudge on the heir's house");
        assertEquals(Optional.of(v.id()), plot.victim());
        boolean over = false;
        for (int i = 0; i < 30 && !over; i++) {
            e.clear();
            r = r.turn(roster, List.of(), e);
            for (RealmEvent x : e) {
                if (x instanceof RealmEvent.PlotStruck st && st.plot().equals(plot.id())) {
                    assertTrue(e.stream().anyMatch(j -> j instanceof RealmEvent.HouseJoined hj
                            && hj.person().equals(v.id()) && hj.to().equals(h)), "the heir is taken into the house");
                    assertEquals(h, r.ix().person(v.id()).house());
                    over = true;
                } else if (x instanceof RealmEvent.PlotFound f && f.plot().equals(plot.id())) {
                    assertTrue(r.s().grudges().stream().anyMatch(g -> g.holder().equals(v.house())
                            && g.against().equals(h)), "found, the heir's house swears a grudge");
                    over = true;
                } else if (x instanceof RealmEvent.PlotAbandoned a && a.plot().equals(plot.id())) {
                    over = true;
                }
            }
        }
        assertTrue(over, "the abduction ripens within thirty seasons");
    }

    @Test
    void aPlayerHouseExposesASignedPlotOnIt() {
        Run r = start();
        List<CompanyView> roster = List.of(new CompanyView("house-1", Optional.of(wild(r)), List.of(m(A, true))));
        r = r.turn(roster, List.of(), new ArrayList<>());
        HouseId h = r.house("house-1");
        Index ix = r.ix();
        Person plotter = r.s().houses().stream().filter(x -> x.living() && !x.player()).map(x -> ix.ruler(x.id()))
                .flatMap(Optional::stream).filter(Person::alive).findFirst().orElseThrow();
        int turn = r.s().turn();
        Plot signed = new Plot(new PlotId(r.s().nextId() + 1), Plot.Kind.MURDER, Plot.Method.BLADES,
                Plot.Motive.GRUDGE, plotter.id(), plotter.house(), h, Optional.of(r.person(A)), Optional.empty(),
                turn, turn + 12, Optional.of(Plot.Sign.RUMOUR), turn, 0, Cause.GENESIS);
        r = with(r, Optional.empty(), Optional.of(signed));
        List<RealmEvent> e = new ArrayList<>();
        r = r.turn(roster, List.of(new PlayerOrder(h, PlayerOrder.Kind.EXPOSE, signed.id().v())), e);
        assertEquals(1, e.stream().filter(x -> x instanceof RealmEvent.PlotFound f && f.plot().equals(signed.id()))
                .count(), "the sign followed up brings the plot to light, once");
        assertTrue(r.s().plots().stream().noneMatch(p -> p.id().equals(signed.id())));
        assertTrue(r.s().grudges().stream().anyMatch(g -> g.holder().equals(h) && g.against().equals(plotter.house())),
                "the house swears a grudge on the plotter's");
    }

    @Test
    void seatedPeopleOutliveTheirAgeAndRecordsRoundTrip() {
        Run r = start();
        List<CompanyView> roster = List.of(new CompanyView("house-1", Optional.of(wild(r)), List.of(m(A, true))));
        List<RealmEvent> all = new ArrayList<>();
        for (int i = 0; i < 400; i++) r = r.turn(roster, List.of(), all);
        assertTrue(r.ix().person(r.person(A)).alive(), "a seated person never dies of age");
        assertEquals(r.s(), RealmCodec.decode(RealmCodec.encode(r.s())), "seats and companies round-trip");
        RealmState none = start().s();
        assertFalse(RealmCodec.encode(none).containsKey("seats"), "records without players carry no seats");
    }

    /** A wild land with a held holding within reach, so a forged claim has somewhere to land. */
    private static LandId wildNearHeld(Run r) {
        Index ix = r.ix();
        int reach = r.c().tuning().reachHops();
        return r.w().lands().stream().map(l -> l.id()).filter(l -> ix.barony(l).isEmpty())
                .filter(l -> r.s().holdings().stream().anyMatch(g -> !g.lands().isEmpty()
                        && r.geo().hops(l, ix.seat(g)) <= reach))
                .findFirst().orElseThrow();
    }

    @Test
    void forgedClaimsNeedReachAndWarsNeedAReason() {
        Run r = start();
        LandId land = wildNearHeld(r);
        List<CompanyView> roster = List.of(new CompanyView("house-1", Optional.of(land), List.of(m(A, true))));
        r = r.turn(roster, List.of(), new ArrayList<>());
        HouseId h = r.house("house-1");
        Index ix = r.ix();
        Run at = r;
        Holding home = ix.barony(land).orElseThrow();
        Holding near = r.s().holdings().stream().filter(g -> !g.id().equals(home.id()) && !g.lands().isEmpty())
                .filter(g -> at.geo().hops(land, ix.seat(g)) <= at.c().tuning().reachHops()).findFirst().orElseThrow();
        Holding far = r.s().holdings().stream().filter(g -> !g.lands().isEmpty())
                .filter(g -> at.geo().hops(land, ix.seat(g)) > at.c().tuning().reachHops() + 2).findFirst().orElseThrow();
        List<RealmEvent> e = new ArrayList<>();
        CouncilOptions choices = new CouncilOptions(ix, h, Optional.of(land), Optional.of(r.person(A)));
        assertFalse(choices.canForge(far));
        assertFalse(choices.canForge(home));
        assertTrue(choices.canForge(near));
        assertFalse(choices.canPress(near));
        r = r.turn(roster, List.of(new PlayerOrder(h, PlayerOrder.Kind.FABRICATE, far.id().v())), e);
        assertFalse(e.stream().anyMatch(x -> x instanceof RealmEvent.ClaimGained g && g.claim().house().equals(h)),
                "no forged claim out of reach");
        e.clear();
        r = r.turn(roster, List.of(new PlayerOrder(h, PlayerOrder.Kind.DECLARE, far.id().v())), e);
        assertFalse(e.stream().anyMatch(x -> x instanceof RealmEvent.WarDeclared w && w.war().attacker().equals(h)),
                "no war without a claim or a hated border");
        e.clear();
        r = r.turn(roster, List.of(new PlayerOrder(h, PlayerOrder.Kind.FABRICATE, near.id().v())), e);
        Run after = r;
        assertTrue(after.s().claims().stream().anyMatch(cl -> cl.house().equals(h) && cl.on().equals(near.id())
                && cl.kind() == Claim.Kind.FORGED), "a forged claim in reach");
        e.clear();
        r = r.turn(roster, List.of(new PlayerOrder(h, PlayerOrder.Kind.DECLARE, near.id().v())), e);
        e.stream().filter(x -> x instanceof RealmEvent.WarDeclared w && w.war().attacker().equals(h))
                .forEach(x -> assertEquals(com.cybersicilian.exile.rules.realm.model.War.Casus.CLAIM,
                        ((RealmEvent.WarDeclared) x).war().casus(), "a pressed claim"));
    }

    @Test
    void npcRulersForgeClaimsToo() {
        RealmFixture.Setup f = RealmFixture.setup(7, 40);
        List<RealmEvent> all = new ArrayList<>();
        History.run(f.genesis(), f.world(), f.config(), 120, (r, w) -> all.addAll(r.events()));
        assertTrue(all.stream().anyMatch(e -> e instanceof RealmEvent.ClaimGained g
                && g.claim().kind() == Claim.Kind.FORGED), "a crafty or ambitious ruler forges a claim (#2312)");
    }

    @Test
    void aLandlessHouseSwearsAndIsGrantedTheBaronyUnderItsTown() {
        Run r = start();
        Index ix0 = r.ix();
        Optional<Holding> demesne = r.s().holdings().stream().filter(g -> g.rank() == Rank.BARONY
                && g.liege().isPresent() && g.holder().equals(ix0.top(g).holder())
                && !g.lands().contains(ix0.seat(ix0.top(g)))).findFirst();
        assumeTrue(demesne.isPresent(), "the fixture has a ruler holding a barony that is not their seat");
        LandId land = demesne.get().lands().get(0);
        List<CompanyView> roster = List.of(new CompanyView("house-1", Optional.of(land), List.of(m(A, true))));
        r = r.turn(roster, List.of(), new ArrayList<>());
        HouseId h = r.house("house-1");
        Index ix = r.ix();
        Holding g = ix.barony(land).orElseThrow();
        Holding liege = ix.top(g);
        assumeTrue(g.holder().equals(liege.holder()) && g.liege().isPresent(), "still the ruler's own barony");
        List<RealmEvent> e = new ArrayList<>();
        var options = new CouncilOptions(ix, h, Optional.of(land), Optional.of(r.person(A)));
        assertTrue(options.oath(g).isEmpty(), "a vassal cannot grant this title");
        assertTrue(new CouncilOptions(ix, h, Optional.empty(), Optional.of(r.person(A))).oath(liege).isEmpty());
        var preview = options.oath(liege).orElseThrow();
        assertTrue(preview.grant());
        assertEquals(g.id(), preview.subject().id());
        r = r.turn(roster, List.of(new PlayerOrder(h, PlayerOrder.Kind.SWEAR, liege.id().v())), e);
        assertTrue(e.stream().anyMatch(x -> x instanceof RealmEvent.HoldingChangedHands c && c.holding().equals(g.id())
                && c.why() == RealmEvent.Why.GRANTED), "the liege grants the barony under the town");
        Holding after = r.ix().barony(land).orElseThrow();
        assertEquals(Optional.of(r.person(A)), after.holder(), "the house's leader holds it");
        assertEquals(g.liege(), after.liege(), "as the liege's vassal");
        assertEquals(preview.tithePermille(), after.titheRatePermille());
    }

    @Test
    void aFreeChartedBaronySwearsToAGreaterRealmInReach() {
        // Keep vacant land next to an independent duke. Generated histories may have settled every border.
        Hand map = new Hand(RealmFixture.config(7), 3);
        Person duke = map.adult(map.house(RealmFixture.SETTLER));
        Holding duchy = map.duchy(duke);
        map.barony(0, duke, duchy, 0, 0);
        map.barony(1, duke, duchy, 0, 0);
        map.town(0, 30);
        map.town(1, 10);
        map.town(2, 5);
        Run r = new Run(map.state(), map.world(), map.config, Geo.of(map.lands));
        Geo geo = r.geo();
        int reach = r.c().tuning().reachHops();
        Optional<LandId> wild = Optional.of(new LandId(2));
        assertTrue(r.ix().barony(wild.get()).isEmpty());
        List<CompanyView> roster = List.of(new CompanyView("house-1", wild, List.of(m(A, true))));
        r = r.turn(roster, List.of(), new ArrayList<>());
        HouseId h = r.house("house-1");
        Index ix = r.ix();
        Holding own = ix.barony(wild.get()).orElseThrow();
        Holding to = ix.tops().stream().filter(t -> t.rank().compareTo(Rank.BARONY) > 0)
                .filter(t -> geo.hops(wild.get(), ix.seat(t)) <= reach).findFirst().orElseThrow();
        assertTrue(ix.houseOf(to).map(o -> !ix.rel().atWar(h, o)).orElse(false), "a liege at peace with it");
        List<RealmEvent> e = new ArrayList<>();
        var options = new CouncilOptions(ix, h, wild, Optional.of(r.person(A)));
        assertTrue(options.oath(own).isEmpty());
        var preview = options.oath(to).orElseThrow();
        assertFalse(preview.grant());
        assertEquals(own.id(), preview.subject().id());
        r = r.turn(roster, List.of(new PlayerOrder(h, PlayerOrder.Kind.SWEAR, to.id().v())), e);
        assertEquals(preview.tithePermille(), r.ix().barony(wild.get()).orElseThrow().titheRatePermille());
        assertTrue(e.stream().anyMatch(x -> x instanceof RealmEvent.SworeFealty f && f.vassal().equals(own.id())
                && f.liege().equals(to.id())), "the oath is taken");
        assertEquals(Optional.of(to.id()), r.ix().barony(wild.get()).orElseThrow().liege());
    }

    @Test
    void aSeatedCharacterWedsAndTheSpouseJoinsTheirHouse() {
        Run r = start();
        LandId land = wild(r);
        List<CompanyView> roster = List.of(new CompanyView("house-1", Optional.of(land),
                List.of(new CompanyView.Member(A, Person.Sex.MALE, true))));
        r = r.turn(roster, List.of(), new ArrayList<>());
        HouseId h = r.house("house-1");
        PersonId groom = r.person(A);
        Index ix = r.ix();
        int maxAge = r.c().tuning().marryMaxAge();
        int now = r.s().turn();
        var offers = Forecast.matches(ix, h, Integer.MAX_VALUE);
        assertFalse(offers.isEmpty());
        assertEquals(offers.size(), offers.stream().map(m -> m.with().id()).distinct().count());
        assertTrue(offers.stream().allMatch(m -> m.heir().id().equals(groom) && ix.adult(m.with())
                && !ix.closeKin(m.heir(), m.with()) && ix.heldBy(m.with().id()).isEmpty()
                && !ix.house(m.with().house()).player() && m.with().age(now) <= maxAge));
        List<Person> brides = r.s().people().stream().filter(p -> p.alive() && ix.adult(p)
                && p.sex() == Person.Sex.FEMALE && p.age(now) <= maxAge && !ix.house(p.house()).player()
                && ix.house(p.house()).living() && ix.heldBy(p.id()).isEmpty()
                && p.spouse().map(ix::person).map(s -> !s.alive()).orElse(true)).limit(12).toList();
        for (Person bride : brides) {
            List<RealmEvent> e = new ArrayList<>();
            r = r.turn(roster, List.of(new PlayerOrder(h, PlayerOrder.Kind.MARRY, bride.id().v())), e);
            if (e.stream().noneMatch(x -> x instanceof RealmEvent.Married m && m.a().equals(groom))) continue;
            assertTrue(e.stream().anyMatch(x -> x instanceof RealmEvent.HouseJoined j && j.person().equals(bride.id())
                    && j.from().equals(bride.house()) && j.to().equals(h)), "the spouse joins the player house");
            assertEquals(h, r.ix().person(bride.id()).house(), "a player never marries into an NPC house");
            HoldingId seat = r.ix().barony(land).orElseThrow().id();
            assertTrue(r.s().claims().stream().anyMatch(c -> c.house().equals(bride.house()) && c.on().equals(seat)
                    && c.kind() == Claim.Kind.MARRIAGE), "her old house gains a marriage claim on his title");
            return;
        }
        assumeTrue(false, "no one in the fixture would wed");
    }
}
