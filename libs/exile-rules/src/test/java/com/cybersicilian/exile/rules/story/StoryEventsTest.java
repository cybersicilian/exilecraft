package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HeirSucceeded;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotHatched;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotSigned;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PlotStruck;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.PlotId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.story.Circle.Done;
import com.cybersicilian.exile.rules.story.Circle.Gathering;
import com.cybersicilian.exile.rules.story.Circle.Word;
import com.cybersicilian.exile.rules.story.Happening.Kind;
import com.cybersicilian.exile.rules.story.Reply.Does;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1698: events and letters. A seeded history plus a player's ties becomes seasons of events within the storyteller's
 * budget, each citing facts that are there; a strike never comes without its sign a season before; a reply lands as a
 * deed and moves the player's ties.
 */
class StoryEventsTest {
    private static final long[] SEEDS = {7, 11, 2027, 3, 42, 5, 8};
    private static final int YEARS = 120, SEASONS = 24, DAYS = 8;
    private static final UUID ME = UUID.fromString("00000000-0000-0000-0000-000000001698");
    private static final Map<Long, List<StoryWorld>> RUNS = new HashMap<>();

    /** The world after each of a history's last seasons. */
    private static synchronized List<StoryWorld> run(long seed) {
        return RUNS.computeIfAbsent(seed, k -> {
            RealmFixture.Setup f = RealmFixture.setup(seed, 40);
            List<RealmEvent> all = new ArrayList<>();
            List<StoryWorld> out = new ArrayList<>();
            History.run(f.genesis(), f.world(), f.config(), YEARS, (r, x) -> {
                all.addAll(r.events());
                if (r.next().turn() > YEARS * StoryWorld.TURNS_A_YEAR - SEASONS) {
                    out.add(new StoryWorld(r.next(), x, f.config(), all));
                }
            });
            return out;
        });
    }

    private static List<Person> rulers(StoryWorld w) {
        return w.s.houses().stream().filter(h -> h.living() && !h.player()).map(House::id)
                .filter(h -> w.realm(h).isPresent()).map(w::ruler).flatMap(Optional::stream).toList();
    }

    /** Someone of a ruling house who does not rule it: their house's ruler answers for them. */
    private static Person kinsman(StoryWorld w) {
        Set<PersonId> ruling = new HashSet<>();
        Set<HouseId> houses = new HashSet<>();
        for (Person p : rulers(w)) {
            ruling.add(p.id());
            houses.add(p.house());
        }
        return w.s.people().stream().filter(p -> p.alive() && houses.contains(p.house()) && !ruling.contains(p.id()))
                .findFirst().orElseThrow();
    }

    private static Bond bond(Person p, Bond.Kind k) {
        return new Bond(ME, p.id(), k, "before", "before", 0);
    }

    private static Circle alone(StoryWorld w, List<Bond> ties) {
        return new Circle(ME, w, ties, List.of(), Optional.empty(), Optional.empty(), false, Renown.none(ME), List.of(),
                List.of(), List.of());
    }

    private static Circle doing(Circle c, Done... done) {
        return new Circle(c.player(), c.w(), c.ties(), c.titles(), c.house(), c.home(), c.hurt(), c.renown(),
                List.of(done), c.words(), c.gatherings());
    }

    /** A player with two friends, a sworn lord, two rivals and a nemesis, a title, a home and townsfolk about them. */
    private static Circle settled(StoryWorld w, List<Bond> ties, boolean hurt, List<Done> done, Renown renown) {
        Person lord = rulers(w).get(0);
        Ref.TownRef home = Ref.of(w.seatTown(lord.house()).orElseThrow().id());
        int t = w.turn();
        List<Word> words = List.of(
                new Word("q" + t, Kind.QUARREL, home, new UUID(1, t), Optional.of(new UUID(2, t))),
                new Word("c" + t, Kind.COURTSHIP, home, new UUID(3, t), Optional.of(new UUID(4, t))),
                new Word("s" + t, Kind.SICKNESS, home, new UUID(5, t), Optional.empty()),
                new Word("p" + t, Kind.PARTING, home, new UUID(6, t), Optional.empty()));
        List<Gathering> seats = List.of(new Gathering("feast" + t, Kind.FEAST, home, lord.house()),
                new Gathering("court" + t, Kind.COURT_DAY, home, lord.house()));
        List<Reward.Title> titles = List.of(new Reward.Title(Reward.Title.Rank.WARDEN, Ref.of(lord.house())));
        return new Circle(ME, w, ties, titles, Optional.empty(), Optional.of(home), hurt, renown, done, words, seats);
    }

    private static List<Bond> ties(StoryWorld w) {
        List<Person> r = rulers(w);
        Bond.Kind[] kinds = {Bond.Kind.SWORN, Bond.Kind.FRIEND, Bond.Kind.RIVAL, Bond.Kind.NEMESIS, Bond.Kind.FRIEND,
                Bond.Kind.RIVAL};
        List<Bond> out = new ArrayList<>();
        for (int i = 0; i < Math.min(kinds.length, r.size()); i++) out.add(bond(r.get(i), kinds[i]));
        return out;
    }

    private record Told(int season, long day, Happening event, boolean rested, boolean hurt) {
    }

    private record Life(List<Told> told, List<Storyteller.Outcome> outcomes, Map<String, Does> picked) {
    }

    /** The player lives through the seasons, at home, answering each event the day after it comes: every third reply. */
    private static Life live(long seed, boolean answers) {
        List<StoryWorld> run = run(seed);
        Storyteller teller = Storyteller.defaults();
        Pacing pace = Pacing.defaults();
        Tension here = pace.fresh();
        Diary d = Diary.fresh();
        List<Bond> ties = ties(run.get(0));
        Renown renown = Renown.none(ME);
        List<Done> done = new ArrayList<>();
        Life life = new Life(new ArrayList<>(), new ArrayList<>(), new HashMap<>());
        for (int s = 0; s < run.size(); s++) {
            StoryWorld w = run.get(s);
            boolean hurt = here.hurt() > 0;
            Circle c = settled(w, ties, hurt, done, renown);
            d = teller.season(d, c);
            List<Happening> offered = Happenings.find(c, d);
            for (Happening h : Happenings.all(c, d)) assertEquals(List.of(), Checks.check(h, c), h.id());
            for (int k = 0; k < DAYS; k++) {
                long day = (long) s * DAYS + k;
                here = pace.seen(here, day);
                boolean rested = pace.rested(here), sore = pace.kindnessFirst(here);
                Storyteller.Lapsed l = teller.lapsed(d, c, day);
                d = l.diary();
                Storyteller.Today t = teller.day(d, offered, w.turn(), day, c.home(), here);
                d = t.diary();
                if (t.event().isEmpty()) continue;
                Happening h = t.event().get();
                life.told().add(new Told(s, day, h, rested, sore));
                if (h.blow().isPresent()) here = pace.blow(here, h.blow().get(), h.scheme().orElseThrow().id());
                if (h.kind() == Kind.STRIKE) here = pace.hurt(here, 0.5);
                if (!answers) continue;
                Reply r = h.replies().get(life.told().size() % h.replies().size());
                life.picked().put(h.id(), r.does());
                d = teller.pick(d, h, r);
                Storyteller.Outcome o = teller.land(d, h, r, c);
                life.outcomes().add(o);
                d = o.diary();
                ties = o.ties();
                o.deeds().forEach(x -> done.add(new Done(x, w.turn())));
                renown = renown.after(o.deeds(), Epithet.defaults());
                c = c.knowing(ties);
            }
        }
        return life;
    }

    @Test
    void seasonsOfEventsStayWithinBudgetAndCiteFactsThatAreThere() {
        Map<Kind, Integer> kinds = new EnumMap<>(Kind.class);
        int total = 0;
        for (long seed : SEEDS) {
            Life life = live(seed, true);
            long last = Diary.NEVER, loud = Diary.NEVER;
            Set<String> ids = new HashSet<>();
            Map<String, Integer> rivals = new HashMap<>();
            for (Told t : life.told()) {
                Happening h = t.event();
                assertTrue(t.day() > last, "two events on one day");
                assertTrue(t.day() - loud > 1, "no quiet day after a loud one: " + h.id());
                assertTrue(ids.add(h.id()), "told twice: " + h.id());
                assertTrue(t.rested() || !h.kind().loud() || h.kind() == Kind.STRIKE, "trouble in a rest: " + h.id());
                if (h.kind().from() == Happening.From.RIVAL && h.kind() != Kind.STRIKE) {
                    int n = rivals.merge(t.season() + "/" + h.role(Role.TARGET).orElseThrow(), 1, Integer::sum);
                    assertEquals(1, n, "a rival moves once a season");
                }
                last = t.day();
                if (h.kind().loud()) loud = t.day();
                kinds.merge(h.kind(), 1, Integer::sum);
                total++;
            }
            StoryWorld w = run(seed).get(0);
            Circle c = settled(w, ties(w), false, List.of(), Renown.none(ME));
            System.out.println("seed " + seed + ": " + life.told().size() + " events in " + SEASONS + " seasons");
            life.told().stream().filter(t -> t.season() == 0)
                    .forEach(t -> System.out.print("  day " + t.day() + " " + Outline.render(t.event(), c)));
        }
        System.out.println("kinds: " + kinds + ", " + (double) total / (SEEDS.length * SEASONS) + " a season");
        assertTrue(total >= SEEDS.length * SEASONS, "hardly an event a season: " + total);
        for (Kind k : List.of(Kind.SLANDER, Kind.CHALLENGE, Kind.SIGN, Kind.GIFT, Kind.ASK, Kind.FUNERAL, Kind.QUARREL,
                Kind.SICKNESS, Kind.FEAST, Kind.COURT_DAY)) {
            assertTrue(kinds.containsKey(k), "never told: " + k + " of " + kinds);
        }
    }

    @Test
    void everyStrikeHadItsSignASeasonBeforeAndNoAnswerThatEndedIt() {
        int strikes = 0, ended = 0;
        for (boolean answers : new boolean[] {true, false}) {
            for (long seed : SEEDS) {
                Life life = live(seed, answers);
                Map<String, Told> signs = new HashMap<>();
                for (Told t : life.told()) {
                    Happening h = t.event();
                    if (h.kind() == Kind.SIGN) {
                        signs.put(h.scheme().orElseThrow().id(), t);
                        if (Optional.ofNullable(life.picked().get(h.id())).filter(Does::ends).isPresent()) ended++;
                    }
                    if (h.kind() != Kind.STRIKE) continue;
                    strikes++;
                    Told sign = signs.get(h.scheme().orElseThrow().id());
                    assertTrue(sign != null && sign.season() < t.season(), "a strike with no sign a season before");
                    Does met = life.picked().get(sign.event().id());
                    assertFalse(met != null && met.ends(), "struck though " + met);
                }
            }
        }
        System.out.println("strikes " + strikes + ", schemes ended " + ended);
        assertTrue(strikes >= 3 && ended >= 1, "strikes " + strikes + ", ended " + ended);
    }

    @Test
    void theSameSeasonsAreToldTheSame() {
        assertEquals(live(2027, true).told(), live(2027, true).told());
    }

    @Test
    void aHurtTownGetsAKindnessFirst() {
        StoryWorld w = run(2027).get(0);
        Circle c = settled(w, ties(w), true, List.of(), Renown.none(ME));
        Pacing pace = Pacing.defaults();
        Tension hurt = pace.hurt(pace.seen(pace.fresh(), 1), 1);
        Happening first = Storyteller.defaults().day(Diary.fresh(), Happenings.find(c, Diary.fresh()), w.turn(), 2,
                c.home(), hurt).event().orElseThrow();
        assertEquals(Tone.KINDNESS, first.kind().tone(), first.id());
        assertTrue(Happenings.find(c, Diary.fresh()).stream().anyMatch(h -> h.kind() == Kind.GIFT), "friends give");
    }

    @Test
    void aKillingBringsTheKinAndAReplyLandsAsADeed() {
        StoryWorld w = run(2027).get(SEASONS - 1);
        Person dead = kinsman(w);
        Done slain = new Done(Deed.of(Deed.Kind.FIGURE_SLAIN, Ref.of(dead.id())), w.turn());
        PersonId kin = Adapt.successor(dead.id(), w).orElseThrow();
        Circle c = doing(alone(w, List.of(bond(w.person(kin).orElseThrow(), Bond.Kind.RIVAL))), slain);
        Happening h = Happenings.find(c, Diary.fresh()).stream().filter(x -> x.kind() == Kind.WEREGILD).findFirst()
                .orElseThrow();
        assertEquals(List.of(new Fact.Did(slain)), h.facts().subList(0, 1));

        Letter page = Letter.of(h);
        assertEquals(Optional.of(Ref.of(kin)), page.from(), "the kin write");
        assertEquals(3, page.lines().size());
        assertTrue(page.lines().get(0).prices().contains(new Reply.Price.Gives(Objective.Carry.WEREGILD, Ref.of(kin))));
        assertTrue(page.lines().get(2).prices().contains(new Reply.Price.Wrongs(Ref.of(w.houseOf(kin).orElseThrow()))));

        Storyteller teller = Storyteller.defaults();
        Diary d = teller.day(Diary.fresh(), List.of(h), w.turn(), 20, Optional.empty(), rested()).diary();
        assertEquals(1, d.open().size(), "it waits for an answer");
        Reply pay = h.replies().get(0);
        d = teller.pick(d, h, pay);
        assertEquals(List.of(), d.open());
        Storyteller.Outcome o = teller.land(d, h, pay, c);
        assertEquals(List.of(Deed.of(Deed.Kind.WEREGILD_PAID, Ref.of(kin))), o.deeds(), "the choice lands as a deed");
        assertEquals(Optional.empty(), Bonds.with(o.ties(), kin), "paid: the rival is reconciled");
    }

    @Test
    void silenceIsAnAnswerAfterASeason() {
        StoryWorld w = run(2027).get(SEASONS - 1);
        Person dead = kinsman(w);
        PersonId kin = Adapt.successor(dead.id(), w).orElseThrow();
        Circle c = doing(alone(w, List.of()), new Done(Deed.of(Deed.Kind.FIGURE_SLAIN, Ref.of(dead.id())), w.turn()));
        Happening h = Happenings.find(c, Diary.fresh()).stream().filter(x -> x.kind() == Kind.WEREGILD).findFirst()
                .orElseThrow();
        Storyteller teller = Storyteller.defaults();
        Diary d = teller.day(Diary.fresh(), List.of(h), w.turn(), 20, Optional.empty(), rested()).diary();
        assertEquals(List.of(), teller.lapsed(d, c, 28).outcomes(), "a season to answer");
        Storyteller.Lapsed l = teller.lapsed(d, c, 29);
        assertEquals(Does.REFUSE, l.outcomes().get(0).reply().does());
        assertEquals(Optional.of(Bond.Kind.RIVAL), Bonds.with(l.outcomes().get(0).ties(), kin).map(Bond::kind));
        assertEquals(Optional.of(Archetype.VENGEANCE), l.outcomes().get(0).opens().map(Reply.Opens::archetype));
        assertEquals(List.of(), l.diary().open());
    }

    @Test
    void aBuriedProofIsAHoldSpentOnce() {
        StoryWorld w = run(2027).get(SEASONS - 1);
        List<Person> r = rulers(w);
        Done buried = new Done(Deed.of(Deed.Kind.PROOF_BURIED, Ref.of(r.get(0).house()), Ref.of(r.get(1).house())),
                w.turn() - 6);
        Circle c = doing(settled(w, ties(w), false, List.of(), Renown.none(ME)), buried);
        Happening h = Happenings.find(c, Diary.fresh()).stream().filter(x -> x.kind() == Kind.LEVERAGE).findFirst()
                .orElseThrow();
        System.out.print(Outline.render(h, c));
        assertTrue(h.replies().stream().anyMatch(x -> x.does() == Does.REMIT), "the lord of their home can remit it");
        for (Reply x : h.replies()) {
            if (x.does() != Does.DECLINE) assertTrue(x.prices().contains(new Reply.Price.Risks(Ref.of(r.get(0).id()))));
        }
        Diary d = Storyteller.defaults().day(Diary.fresh(), List.of(h), w.turn(), 20, c.home(), rested()).diary();
        assertTrue(Happenings.find(c, d).stream().noneMatch(x -> x.kind() == Kind.LEVERAGE), "spent once");
    }

    @Test
    void aNameIsSungAndChallenged() {
        Set<Kind> seen = new HashSet<>();
        for (long seed : SEEDS) {
            StoryWorld w = run(seed).get(SEASONS - 1);
            for (Set<TraitTag> t : List.of(Set.of(TraitTag.CRUEL), Set.of(TraitTag.HUMBLE, TraitTag.JUST))) {
                Renown known = new Renown(ME, Map.of(), Optional.of(new Epithet("epithet.player.test", t, 60)));
                Circle c = new Circle(ME, w, List.of(), List.of(), Optional.empty(), Optional.empty(), false, known,
                        List.of(), List.of(), List.of());
                for (Happening h : Happenings.find(c, Diary.fresh())) {
                    assertEquals(new Fact.Known("epithet.player.test"), h.facts().get(0));
                    seen.add(h.kind());
                }
            }
        }
        assertEquals(Set.of(Kind.SONG, Kind.CHALLENGE), seen);
    }

    /** Over the same seasons, a player who knows every ruler sees every kind the catalogue has, and each one checks. */
    @Test
    void everyKindComes() {
        Map<Kind, Integer> kinds = new EnumMap<>(Kind.class);
        for (long seed : SEEDS) {
            List<StoryWorld> run = run(seed);
            List<Bond> all = rulers(run.get(0)).stream().map(p -> bond(p, Bond.Kind.SWORN)).toList();
            for (StoryWorld w : run) {
                Circle c = settled(w, all, false, List.of(), Renown.none(ME));
                int t = w.turn();
                Ref.TownRef home = c.home().orElseThrow();
                List<Done> done = new ArrayList<>(List.of(
                        new Done(Deed.of(Deed.Kind.FIGURE_SLAIN, Ref.of(rulers(w).get(1).id())), t),
                        new Done(Deed.of(Deed.Kind.PROOF_BURIED, Ref.of(rulers(w).get(0).house()),
                                Ref.of(rulers(w).get(1).house())), t)));
                w.s.artifacts().stream().filter(a -> a.holder().filter(w::living).isPresent()).findFirst()
                        .ifPresent(a -> done.add(new Done(Deed.of(Deed.Kind.ARTIFACT_KEPT, Ref.of(a.id())), t)));
                List<Word> words = List.of(new Word("a" + t, Kind.AMBITION, home, new UUID(7, t), Optional.empty()),
                        new Word("h" + t, Kind.HAUNTING, home, new UUID(8, t), Optional.empty()));
                Circle full = new Circle(ME, w, all, c.titles(), c.house(), c.home(), false, c.renown(), done, words,
                        c.gatherings());
                for (Happening h : Happenings.all(full, Diary.fresh())) {
                    assertEquals(List.of(), Checks.check(h, full), h.id());
                    if (kinds.merge(h.kind(), 1, Integer::sum) == 1) System.out.print(Outline.render(h, full));
                }
            }
        }
        System.out.println("offered: " + kinds);
        for (Kind k : List.of(Kind.GIFT, Kind.ASK, Kind.WILL, Kind.FUNERAL,
                Kind.LEVERAGE, Kind.AMBITION, Kind.HAUNTING, Kind.FEAST, Kind.COURT_DAY, Kind.WEDDING, Kind.WEREGILD, Kind.SUMMONS,
                Kind.FENCE)) {
            assertTrue(kinds.containsKey(k), "never offered: " + k + " of " + kinds);
        }
    }

    @Test
    void anOrphanAsksForShelter() {
        StoryWorld w = run(2027).get(SEASONS - 1);
        Person child = w.s.people().stream().filter(p -> p.alive() && !w.ix.adult(p) && p.father().isPresent()
                && w.ix.parents(p.id()).stream().anyMatch(w::alive) && w.seatTown(p.house()).isPresent())
                .findFirst().orElseThrow();
        List<PersonId> parents = w.ix.parents(child.id());
        PersonId last = parents.stream().filter(x -> w.person(x).filter(p -> p.house().equals(child.house()))
                .isPresent()).findFirst().orElseThrow();
        RealmState s = w.s;
        List<Person> people = s.people().stream().map(p -> parents.contains(p.id()) ? p.died(w.turn()) : p).toList();
        PersonDied died = new PersonDied(head(s.nextId(), w.turn()), last, RealmEvent.Death.PLAGUE);
        StoryWorld now = with(w, people, List.of(died), w.turn());
        Circle c = settled(now, List.of(new Bond(ME, last, Bond.Kind.FRIEND, "before", "before", 0)), false, List.of(),
                Renown.none(ME));
        Happening h = Happenings.find(c, Diary.fresh()).stream().filter(x -> x.kind() == Kind.ORPHAN).findFirst()
                .orElseThrow();
        System.out.print(Outline.render(h, c));
        assertEquals(List.of(Does.SHELTER, Does.SEND, Does.DECLINE), h.replies().stream().map(Reply::does).toList());
        assertEquals(Optional.of(Ref.of(last)), h.role(Role.FALLEN));

        Storyteller teller = Storyteller.defaults();
        Diary d = teller.day(Diary.fresh(), List.of(h), w.turn(), 20, c.home(), rested()).diary();
        List<Person> gone = people.stream().map(p -> p.id().equals(child.id()) ? p.died(w.turn()) : p).toList();
        Circle after = new Circle(ME, with(w, gone, List.of(died), w.turn()), c.ties(), c.titles(), c.house(), c.home(),
                false, c.renown(), c.done(), c.words(), c.gatherings());
        Diary.Open left = teller.season(d, after).open().get(0);
        assertEquals(List.of(Does.SEND, Does.DECLINE), left.event().replies().stream().map(Reply::does).toList(),
                "the child died too: no one to shelter");
    }

    /** A widow of another house claims what her husband held when it passes past her (rare in seeded runs). */
    @Test
    void aWidowClaimsWhatPassedHerBy() {
        for (long seed : SEEDS) {
            StoryWorld w = run(seed).get(SEASONS - 1);
            int t = w.turn();
            for (Holding on : w.s.holdings()) {
                Optional<Person> lord = on.holder().flatMap(w::person).filter(Person::alive);
                Optional<Person> wife = lord.flatMap(Person::spouse).flatMap(w::person).filter(Person::alive);
                Optional<Person> heir = lord.flatMap(l -> Adapt.successor(l.id(), w)).flatMap(w::person)
                        .filter(Person::alive);
                if (wife.isEmpty() || heir.isEmpty() || heir.get().house().equals(wife.get().house())) continue;
                Person dead = lord.get(), s = wife.get(), next = heir.get();
                long id = w.s.nextId();
                List<Person> people = w.s.people().stream().map(p -> p.id().equals(dead.id()) ? p.died(t) : p).toList();
                PersonDied died = new PersonDied(head(id, t), dead.id(), RealmEvent.Death.PLAGUE);
                HeirSucceeded passed = new HeirSucceeded(head(id + 1, t), on.id(), Optional.of(dead.id()), dead.house(),
                        next.id(), next.house(), 50, false, false);
                List<Claim> claims = new ArrayList<>(w.s.claims().stream().filter(x -> !(x.house().equals(s.house())
                        && x.on().equals(on.id()))).toList());
                claims.add(new Claim(s.house(), on.id(), Claim.Kind.MARRIAGE, 50, t, Cause.GENESIS));
                claims.sort(Claim.ORDER);
                RealmState r = with(w, people, List.of(died, passed), t).s;
                RealmState q = new RealmState(r.version(), r.turn(), r.nextId(), r.holdings(), r.houses(), r.people(),
                        r.lineages(), claims, r.grudges(), r.wars(), r.pacts(), r.pending(), r.artifacts(), r.sites(),
                        r.beasts(), r.plots(), r.deJure());
                List<RealmEvent> history = new ArrayList<>(w.history());
                history.addAll(List.of(died, passed));
                StoryWorld now = new StoryWorld(q, w.w, w.c, history);
                Circle c = alone(now, List.of(new Bond(ME, dead.id(), Bond.Kind.FRIEND, "before", "before", 0)));
                Optional<Happening> h = Happenings.find(c, Diary.fresh()).stream()
                        .filter(x -> x.kind() == Kind.WIDOW).findFirst();
                if (h.isEmpty()) continue;
                System.out.print(Outline.render(h.get(), c));
                assertEquals(List.of(), Checks.check(h.get(), c));
                assertEquals(List.of(Does.BACK, Does.MEDIATE, Does.DECLINE),
                        h.get().replies().stream().map(Reply::does).toList());
                assertEquals(Optional.of(Ref.of(s.id())), h.get().role(Role.PATRON));
                return;
            }
        }
        throw new AssertionError("no widow's claim in any seed");
    }

    @Test
    void theRealmsPlotOnAPlayersHouseSignsThenStrikes() {
        StoryWorld w = run(2027).get(SEASONS - 1);
        List<Person> r = rulers(w);
        Person plotter = r.get(0);
        HouseId mine = r.get(1).house();
        long id = w.s.nextId();
        int t = w.turn();
        Plot p = new Plot(new PlotId((int) id), Plot.Kind.MURDER, Plot.Method.POISON, Plot.Motive.GRUDGE, plotter.id(),
                plotter.house(), mine, Optional.empty(), Optional.empty(), t - 8, t, Optional.empty(), 0, 0,
                Cause.GENESIS);
        PlotHatched hatched = new PlotHatched(head(id + 1, t - 8), p);
        PlotSigned signed = new PlotSigned(head(id + 2, t - 1), p.id(), Plot.Sign.TASTER_ILL);
        StoryWorld one = with(w, List.of(hatched, signed), t);
        Circle c = housed(one, mine);
        Happening sign = Happenings.find(c, Diary.fresh()).stream().filter(x -> x.kind() == Kind.SIGN).findFirst()
                .orElseThrow();
        assertEquals(List.of(new Fact.Told(signed.id())), sign.facts());
        assertEquals(Plot.Sign.TASTER_ILL, sign.scheme().orElseThrow().sign());
        Storyteller teller = Storyteller.defaults();
        Diary d = teller.day(Diary.fresh(), List.of(sign), t, 20, Optional.empty(), rested()).diary();
        Reply ready = sign.replies().stream().filter(x -> !x.does().ends()).findFirst().orElseThrow();
        d = teller.land(teller.pick(d, sign, ready), sign, ready, c).diary();
        assertEquals(Optional.of(ready.does()), d.signed().get(0).answer(), "made ready for it");

        StoryWorld two = with(w, List.of(hatched, signed, new PlotStruck(head(id + 3, t), p.id())), t + 1);
        assertTrue(Happenings.find(housed(two, mine), Diary.fresh()).stream().noneMatch(x -> x.kind() == Kind.STRIKE),
                "no sign told, no strike");
        Happening strike = Happenings.find(housed(two, mine), d).stream().filter(x -> x.kind() == Kind.STRIKE)
                .findFirst().orElseThrow();
        assertEquals(List.of(Does.CURE, Does.REFUSE), strike.replies().stream().map(Reply::does).toList());
        Tension resting = Pacing.defaults().fresh();
        assertTrue(teller.day(d, List.of(strike), t + 1, 28, Optional.empty(), resting).event().isPresent(),
                "what was signed comes");
        Reply exposed = sign.replies().stream().filter(x -> x.does().ends()).findFirst().orElseThrow();
        Diary over = teller.land(teller.pick(d, sign, exposed), sign, exposed, c).diary();
        assertTrue(Happenings.find(housed(two, mine), over).stream().noneMatch(x -> x.kind() == Kind.STRIKE),
                exposed.does() + " ends it");
    }

    private static Circle housed(StoryWorld w, HouseId mine) {
        return new Circle(ME, w, List.of(), List.of(), Optional.of(mine), Optional.empty(), false, Renown.none(ME),
                List.of(), List.of(), List.of());
    }

    private static Head head(long id, int turn) {
        return new Head(id, turn, List.of(), LandId.NONE, List.of(), 0);
    }

    private static Tension rested() {
        Pacing p = Pacing.defaults();
        Tension t = p.fresh();
        for (int i = 0; i < 12; i++) t = p.seen(t, i);
        return t;
    }

    private static StoryWorld with(StoryWorld w, List<RealmEvent> more, int turn) {
        return with(w, w.s.people(), more, turn);
    }

    private static StoryWorld with(StoryWorld w, List<Person> people, List<RealmEvent> more, int turn) {
        RealmState s = w.s;
        RealmState t = new RealmState(s.version(), turn, s.nextId() + 10, s.holdings(), s.houses(), people,
                s.lineages(), s.claims(), s.grudges(), s.wars(), s.pacts(), s.pending(), s.artifacts(), s.sites(),
                s.beasts(), s.plots(), s.deJure());
        List<RealmEvent> history = new ArrayList<>(w.history());
        history.addAll(more);
        return new StoryWorld(t, w.w, w.c, history);
    }
}
