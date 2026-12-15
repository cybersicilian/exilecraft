package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.story.Bond.Kind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1696: a player's ties form from the endings they choose and the director casts the people they know; their deeds
 * earn one epithet, and only a weightier one replaces it.
 */
class StoryBondsTest {
    private static final UUID ME = UUID.fromString("00000000-0000-0000-0000-000000001696");
    private static StoryWorld world;

    private static synchronized StoryWorld world() {
        if (world == null) world = world(2027);
        return world;
    }

    private static StoryWorld world(long seed) {
        RealmFixture.Setup f = RealmFixture.setup(seed, 40);
        List<RealmEvent> all = new ArrayList<>();
        History.Outcome end = History.run(f.genesis(), f.world(), f.config(), 300, (r, x) -> all.addAll(r.events()));
        return new StoryWorld(end.state(), end.world(), f.config(), all);
    }

    /** Rulers of living houses no player keeps, with a seat: the figures a test deals with. */
    private static List<Person> rulers(StoryWorld w) {
        return w.s.houses().stream().filter(h -> h.living() && !h.player()).map(House::id)
                .filter(h -> w.realm(h).isPresent()).map(w::ruler).flatMap(Optional::stream).toList();
    }

    private static Ending ending(String key, Person about, List<Deed> deeds, List<Reward> rewards) {
        return Ending.of(key, List.of(Objective.of(Verb.TALK, Ref.of(about.id()), Optional.empty())), deeds, rewards);
    }

    private static Ref.HouseRef house(Person p) {
        return Ref.of(p.house());
    }

    private static Kind kind(List<Bond> ties, Person p) {
        return Bonds.with(ties, p.id()).map(Bond::kind).orElse(null);
    }

    @Test
    void tiesFormFromTheEndingsAPlayerChooses() {
        StoryWorld w = world();
        List<Person> r = rulers(w);
        Person a = r.get(0), b = r.get(1), c = r.get(2);

        Bonds.Result one = Bonds.after(ME, List.of(), "q1", ending("expose", a, List.of(),
                List.of(Reward.gain(house(a)), Reward.loss(house(b)))), w);
        assertEquals(Kind.FRIEND, kind(one.ties(), a), "carrying their cause makes a friend");
        assertEquals(Kind.RIVAL, kind(one.ties(), b), "exposing them makes a rival");
        assertEquals("expose", Bonds.with(one.ties(), a.id()).orElseThrow().ending(), "a tie remembers its deed");

        Bonds.Result two = Bonds.after(ME, one.ties(), "q2", ending("again", b, List.of(),
                List.of(Reward.loss(house(b)), Reward.gain(house(a)))), w);
        assertEquals(Kind.NEMESIS, kind(two.ties(), b), "a rival wronged again");
        assertEquals("q1", Bonds.with(two.ties(), a.id()).orElseThrow().questline(), "a friend helped stays as made");

        Bonds.Result three = Bonds.after(ME, two.ties(), "q3", ending("amends", b, List.of(),
                List.of(Reward.gain(house(b)))), w);
        assertEquals(Kind.RIVAL, kind(three.ties(), b), "a nemesis helped cools to a rival");
        Bonds.Result four = Bonds.after(ME, three.ties(), "q4", ending("peace", b, List.of(),
                List.of(Reward.gain(house(b)))), w);
        assertEquals(null, kind(four.ties(), b), "a rival helped is reconciled");

        Bonds.Result sworn = Bonds.after(ME, four.ties(), "q5", ending("serve", c, List.of(),
                List.of(Reward.gain(house(c)), Reward.title(Reward.Title.Rank.CHAMPION, house(c)))), w);
        assertEquals(Kind.SWORN, kind(sworn.ties(), c), "a house's title swears the player to its ruler");
        Bonds.Result broken = Bonds.after(ME, sworn.ties(), "q6", ending("betray", c, List.of(),
                List.of(Reward.loss(house(c)))), w);
        assertEquals(Kind.RIVAL, kind(broken.ties(), c));
        assertTrue(broken.deeds().contains(Deed.of(Deed.Kind.OATH_BROKEN, Ref.of(c.id()))), "an oath broken");
    }

    @Test
    void slayingAFigureMakesTheirKinARivalOnce() {
        StoryWorld w = world();
        Person lord = rulers(w).get(1);
        Optional<PersonId> heir = Adapt.successor(lord.id(), w);
        assertTrue(heir.isPresent(), "the lord has an heir to remember");
        Bonds.Result slain = Bonds.after(ME, List.of(), "q1", ending("blood", lord,
                List.of(Deed.of(Deed.Kind.FIGURE_SLAIN, Ref.of(lord.id()))), List.of(Reward.loss(house(lord)))), w);
        assertEquals(Optional.empty(), Bonds.with(slain.ties(), lord.id()), "no tie to the slain");
        assertEquals(Optional.of(Kind.RIVAL), Bonds.with(slain.ties(), heir.get()).map(Bond::kind),
                "their kin remember, once");
    }

    @Test
    void anEpithetIsEarnedAndOnlyAWeightierDeedReplacesIt() {
        List<Epithet.Rule> table = Epithet.defaults();
        Ref someone = Ref.of(new PersonId(1));
        Renown r = Renown.none(ME).after(List.of(Deed.of(Deed.Kind.BEAST_SLAIN, someone)), table);
        assertEquals(Optional.empty(), r.epithet(), "one beast is not a name");
        r = r.after(List.of(Deed.of(Deed.Kind.BEAST_SLAIN, someone)), table);
        assertEquals("epithet.player.beastslayer", r.epithet().orElseThrow().key());
        r = r.after(List.of(Deed.of(Deed.Kind.TOWN_RELIEVED, someone), Deed.of(Deed.Kind.TOWN_RELIEVED, someone),
                Deed.of(Deed.Kind.TITHE_REMITTED, someone)), table);
        assertEquals("epithet.player.beastslayer", r.epithet().orElseThrow().key(), "as weighty is not weightier");
        for (int i = 0; i < 3; i++) r = r.after(List.of(Deed.of(Deed.Kind.FIGURE_SLAIN, someone)), table);
        Epithet kinslayer = r.epithet().orElseThrow();
        assertEquals("epithet.player.kinslayer", kinslayer.key(), "a weightier deed replaces it");
        r = r.after(List.of(Deed.of(Deed.Kind.PEACE_CARRIED, someone), Deed.of(Deed.Kind.PACT_OFFERED, someone)),
                table);
        assertEquals(kinslayer, r.epithet().orElseThrow(), "a lighter one never does");
        assertTrue(kinslayer.regard(Set.of(TraitTag.JUST)) < 0, "a just figure cools to a cruel name");
        assertTrue(kinslayer.regard(Set.of(TraitTag.CRUEL)) > 0, "a cruel one warms");

        StoryWorld w = world();
        Person lord = rulers(w).get(2);
        Bonds.Result sworn = Bonds.after(ME, List.of(), "q1", ending("serve", lord, List.of(),
                List.of(Reward.title(Reward.Title.Rank.WARDEN, house(lord)))), w);
        Bonds.Result broken = Bonds.after(ME, sworn.ties(), "q2", ending("betray", lord, List.of(),
                List.of(Reward.loss(house(lord)))), w);
        r = r.after(broken.deeds(), table);
        assertEquals("epithet.player.oathbreaker", r.epithet().orElseThrow().key(), "the oath broken outweighs blood");
    }

    @Test
    void theDirectorCastsTheFiguresAPlayerKnows() {
        StoryWorld w = world();
        Director.Config cfg = Director.Config.defaults();
        Choices choices = Choices.seeded(2027);
        Director.Plan plain = Director.plan(w, cfg, choices);
        Set<String> planned = new HashSet<>();
        plain.questlines().forEach(q -> planned.add(q.id()));

        // Friends among the patrons and rivals among the targets of leads the plain plan passed over: figures it does
        // not already cast that way in another questline. Without that the count below can't move in a world where
        // a few rulers stand in most leads (seed 2027's two great houses hold 63 of its 95), as it was planned
        // plainly with them in 11 of 17 questlines and for the player with them in 11 again.
        List<Bond> ties = new ArrayList<>();
        Set<PersonId> seen = new HashSet<>();
        for (Lead l : Hooks.find(w, cfg)) {
            String id = l.archetype().name().toLowerCase(Locale.ROOT) + ":" + l.subject();
            if (planned.contains(id) || planned.contains("order:" + id)) continue;
            Optional<Ref> patron = l.role(Role.PATRON);
            Optional<Ref> target = l.role(Role.TARGET);
            if (ties.size() < 6 && patron.orElse(null) instanceof Ref.PersonRef p && !cast(plain, p.id(), ASKS)
                    && seen.add(p.id())) {
                ties.add(new Bond(ME, p.id(), Kind.FRIEND, "q0", "made", w.turn()));
            }
            if (ties.size() < 6 && target.orElse(null) instanceof Ref.PersonRef t && !cast(plain, t.id(), FACED)
                    && seen.add(t.id())) {
                ties.add(new Bond(ME, t.id(), Kind.RIVAL, "q0", "made", w.turn()));
            }
        }
        assertFalse(ties.isEmpty(), "the plain plan passed some figure over");
        Director.Plan mine = Director.planFor(w, cfg, choices, ties, Variety.Memory.none());
        long before = plain.questlines().stream().filter(q -> casts(q, ties)).count();
        long after = mine.questlines().stream().filter(q -> casts(q, ties)).count();
        System.out.println("questlines with a friend asking or a rival to face: " + before + " planned plainly, "
                + after + " for the player");
        assertTrue(after > before, "the player's friends and rivals are cast");
        assertEquals(List.of(), mine.rejected());
        for (Questline q : mine.questlines()) assertEquals(List.of(), Checks.check(q, w), q.id());
    }

    /**
     * Over a world whose ledger holds investigations (seed 2027's does not): a friend ruling a third house testifies.
     * The world is the first from seed 13 whose history holds one, so a change to the history (#1949's roads moved
     * seed 13's) doesn't take the test's subject away.
     */
    @Test
    void aFriendWhoRulesAThirdHouseIsTheWitness() {
        Director.Config cfg = Director.Config.defaults();
        long seed = 13;
        StoryWorld found = null;
        for (; seed <= 40 && found == null; seed++) {
            StoryWorld t = world(seed);
            if (Hooks.find(t, cfg).stream().anyMatch(l -> l.has(Role.WITNESS))) found = t;
        }
        assertTrue(found != null, "a lead with a witness in the histories of seeds 13 to 40");
        StoryWorld w = found;
        Choices choices = Choices.seeded(seed - 1);
        int testified = 0;
        for (Person friend : rulers(w)) {
            List<Bond> known = List.of(new Bond(ME, friend.id(), Kind.FRIEND, "q0", "made", w.turn()));
            Director.Plan plan = Director.planFor(w, cfg, choices, known, Variety.Memory.none());
            assertEquals(List.of(), plan.rejected());
            List<Questline> open = plan.questlines().stream().filter(q -> q.role(Role.WITNESS).isPresent())
                    .filter(q -> q.cast().stream().noneMatch(c -> c.role() != Role.WITNESS
                            && c.ref() instanceof Ref.PersonRef p
                            && w.houseOf(p.id()).equals(Optional.of(friend.house()))))
                    .toList();
            for (Questline q : open) {
                assertEquals(Optional.of(Ref.of(friend.id())), q.role(Role.WITNESS), q.id());
                assertEquals(List.of(), Checks.check(q, w), q.id());
            }
            testified += open.size();
        }
        assertTrue(testified > 0, "a questline with a witness to cast");
    }

    /** Whether a questline has a friend asking (or fallen) or a rival to act against. */
    /** The roles a friend is cast in to ask or be mourned, and a rival to be faced. */
    private static final Set<Role> ASKS = Set.of(Role.PATRON, Role.FALLEN);
    private static final Set<Role> FACED = Set.of(Role.TARGET, Role.RIVAL, Role.HOLDER);

    private static boolean casts(Questline q, List<Bond> ties) {
        return q.cast().stream().anyMatch(c -> c.ref() instanceof Ref.PersonRef p && Bonds.with(ties, p.id())
                .filter(b -> (b.kind().warm() ? ASKS : FACED).contains(c.role())).isPresent());
    }

    /** Whether a plan already casts this figure in one of these roles. */
    private static boolean cast(Director.Plan plan, PersonId who, Set<Role> roles) {
        return plan.questlines().stream().flatMap(q -> q.cast().stream())
                .anyMatch(c -> roles.contains(c.role()) && c.ref() instanceof Ref.PersonRef p && p.id().equals(who));
    }
}
