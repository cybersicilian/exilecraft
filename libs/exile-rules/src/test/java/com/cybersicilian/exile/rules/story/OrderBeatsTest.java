package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #2111: each core faction's order line is its authored beats in band order around a Director crisis, every role cast
 * from the ledger, {@link Checks} passing; the same seed gives the same lines.
 */
class OrderBeatsTest {
    static final Path DIR = Path.of("../../mods/exile-legends/src/main/resources/data/exile_legends/legends/orders");
    static final List<String> CORE = List.of("crown", "starwatch", "hollowed", "vigil");

    static OrderBeats read(String faction) {
        try {
            return OrderBeats.parse(Files.readString(DIR.resolve(faction + ".json")));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static StoryWorld world(long seed) {
        RealmFixture.Setup f = RealmFixture.setup(seed, 40);
        List<RealmEvent> all = new ArrayList<>();
        History.Outcome end = History.run(f.genesis(), f.world(), f.config(), 300, (r, x) -> all.addAll(r.events()));
        return new StoryWorld(end.state(), end.world(), f.config(), all);
    }

    /** Crises of distinct houses with a realm, strongest plan first, one per core faction. */
    private static List<Questline> crises(StoryWorld w, long seed) {
        Director.Config d = Director.Config.defaults();
        Director.Config none = new Director.Config(d.maxQuestlines(), d.perHouse(), d.perArchetype(), 0,
                d.memoryYears(), d.bargainers(), d.ringActs(), d.tieWeight(), d.sagaLeads());
        Director.Plan p = Director.plan(w, none, Choices.seeded(seed));
        Set<HouseId> seen = new HashSet<>();
        List<Questline> out = new ArrayList<>();
        for (Questline q : p.questlines()) {
            if (q.archetype() == Archetype.BARGAIN) continue;
            HouseId h = w.houseOf(((Ref.PersonRef) q.role(Role.PATRON).orElseThrow()).id()).orElseThrow();
            if (w.realm(h).isEmpty() || !seen.add(h)) continue;
            out.add(q);
        }
        return out;
    }

    private static List<String> lines(long seed) {
        StoryWorld w = world(seed);
        List<Questline> crises = crises(w, seed);
        assertTrue(crises.size() >= CORE.size(), "a crisis for each faction: " + crises.size());
        List<String> out = new ArrayList<>();
        for (int i = 0; i < CORE.size(); i++) {
            OrderBeats b = read(CORE.get(i));
            List<String> rejected = new ArrayList<>();
            Questline q = Orders.line(b, crises.get(i), w, rejected).orElse(null);
            assertTrue(rejected.isEmpty(), CORE.get(i) + " rejected: " + rejected);
            assertTrue(q != null);
            assertTrue(Checks.check(q, w).isEmpty(), Checks.check(q, w).toString());
            // The beats in band order, the crisis between the ones before its band and the rest.
            List<String> keys = q.undertakings().stream().filter(u -> u.beat() == Beat.ORDER)
                    .map(Undertaking::key).toList();
            assertEquals(b.beats().stream().map(s -> b.key(s.key())).toList(), keys);
            int firstCrisis = 0;
            while (q.undertakings().get(firstCrisis).beat() == Beat.ORDER) firstCrisis++;
            long before = b.beats().stream().filter(s -> s.band() < b.crisisBand()).count();
            assertEquals(before, firstCrisis, CORE.get(i) + ": the crisis after band " + (b.crisisBand() - 1));
            assertEquals(crises.get(i).undertakings().size() + keys.size(), q.undertakings().size());
            // Five bands told: a beat each, or the crisis in its band.
            Set<Integer> bands = new HashSet<>();
            b.beats().forEach(s -> bands.add(s.band()));
            bands.add(b.crisisBand());
            assertEquals(OrderBeats.BANDS.size(), bands.size(), CORE.get(i) + " covers every band");
            assertEquals(0, q.band().low());
            assertEquals(10, q.band().high());
            // A line with beats after its crisis ends as its last beat's choice does.
            OrderBeats.Spec last = b.beats().get(b.beats().size() - 1);
            if (last.band() >= b.crisisBand()) {
                assertEquals(last.choice().stream().map(e -> b.key(last.key() + "." + e.key())).toList(),
                        q.endings().stream().map(Ending::key).toList());
            }
            String text = CORE.get(i) + "\n" + Outline.render(q, w);
            System.out.println(text);
            out.add(text);
        }
        return out;
    }

    @Test
    void eachCoreFactionHasALineOfFiveBandsAroundACrisis() {
        assertEquals(lines(2027), lines(2027), "the same seed gives the same lines");
    }

    /** Each beat's key, band, the title it gives (or "-") and its endings' keys, verbs and titles. */
    private static List<String> shape(OrderBeats b) {
        List<String> out = new ArrayList<>();
        for (OrderBeats.Spec s : b.beats()) {
            out.add(s.band() + " " + s.key() + " " + title(s.rewards()));
            for (OrderBeats.End e : s.choice()) {
                out.add("  " + e.key() + " " + e.steps().get(0).verb() + " " + title(e.rewards()));
            }
        }
        return out;
    }

    private static String title(List<OrderBeats.Gift> gifts) {
        return gifts.stream().filter(g -> g.kind() == OrderBeats.Gift.Kind.TITLE)
                .map(g -> g.rank().orElseThrow().name()).findFirst().orElse("-");
    }

    /** #2113: the count, the seal (Act 4, band II), the levy, the Director's crisis, the ask; Friend to Hand. */
    @Test
    void theCrownsLineClimbsFromFriendToHand() {
        OrderBeats b = read("crown");
        assertEquals(4, b.crisisBand());
        assertEquals(List.of("1 count FRIEND", "  swear DELIVER -", "  charter REACH -", "2 seal WARDEN",
                "3 levy CHAMPION", "5 ask -", "  hold DEFEND LEAD", "  decline DELIVER -"), shape(b));
    }

    /**
     * #2115: the shard, the missing years, the name (Act 5, band III), the log after the crisis, the ask; publishing
     * the log raises the Hollowed's standing and lowers the Vigil's, burying it the reverse.
     */
    @Test
    void theStarwatchsLogSwaysTheHollowedAndTheVigilOppositeWays() {
        OrderBeats b = read("starwatch");
        assertEquals(4, b.crisisBand());
        assertEquals(List.of("1 shard FRIEND", "2 missing_years ENVOY", "3 name CHAMPION", "4 log -",
                "  publish DELIVER -", "  bury TAKE -", "5 ask -", "  hold READ LEAD", "  decline DELIVER -"),
                shape(b));
        Map<String, Integer> publish = b.standing(b.key("log.publish"));
        Map<String, Integer> bury = b.standing(b.key("log.bury"));
        assertTrue(publish.get("hollowed") > 0 && publish.get("vigil") < 0, "publish: " + publish);
        assertEquals(publish.keySet(), bury.keySet());
        publish.forEach((f, d) -> assertEquals(-d, bury.get(f), f));
        OrderBeats.Spec log = b.beats().get(3);
        assertEquals(List.of(Deed.Kind.BETRAYER_EXPOSED, Deed.Kind.PROOF_BURIED),
                log.choice().stream().map(e -> e.deeds().get(0).kind()).toList());
        assertEquals(List.of(Objective.Carry.PROOF, Objective.Carry.PROOF),
                log.choice().stream().map(e -> e.steps().get(0).carry()).toList());
        assertEquals(Map.of(), b.standing(b.key("ask.hold")));
    }

    @Test
    void theFilesReadAndABadOneIsRefused() {
        CORE.forEach(f -> assertEquals(f, read(f).faction()));
        // The Adherents (#2266): read and checked here; their line is cast once Grand Aester's house is in the ledger.
        assertEquals("adherents", read("adherents").faction());
        assertEquals(Map.of("adherents", 10, "vigil", -20), read("adherents").standing("story.order.adherents.confessor.expose"));
        assertThrows(IllegalArgumentException.class, () -> OrderBeats.parse("""
                {"faction": "x", "beats": [
                  {"band": 1, "key": "a", "steps": [{"verb": "TALK", "target": "PATRON"}]},
                  {"band": 1, "key": "b", "steps": [{"verb": "TALK", "target": "PATRON"}]}]}"""));
        assertThrows(IllegalArgumentException.class, () -> OrderBeats.parse("""
                {"faction": "x", "beats": [
                  {"band": 5, "key": "a", "steps": [{"verb": "TALK", "target": "PATRON"}]}]}"""));
    }

    /** A core faction's line cast on a seed's world around its crisis (the same pairing as {@link #lines}). */
    private static Questline castLine(StoryWorld w, long seed, String faction) {
        Questline crisis = crises(w, seed).get(CORE.indexOf(faction));
        List<String> rejected = new ArrayList<>();
        Questline q = Orders.line(read(faction), crisis, w, rejected).orElseThrow(() -> new AssertionError(rejected));
        return q;
    }

    private static Undertaking beat(Questline q, OrderBeats b, String key) {
        return q.undertakings().stream().filter(u -> u.key().equals(b.key(key))).findFirst().orElseThrow();
    }

    /** The title an ending or beat gives, or "-". */
    private static String titled(List<OrderBeats.Gift> gifts) {
        return gifts.stream().filter(g -> g.kind() == OrderBeats.Gift.Kind.TITLE)
                .map(g -> g.rank().orElseThrow().name()).findFirst().orElse("-");
    }

    /**
     * #2117: the creed, the Muster, the heat, the crisis, the Wither (free or bind), what's left (home or the dark);
     * Sworn to Warlord's hand. Both of the Muster's roads cost Crown standing, riding more, and the town it rides on
     * belongs to another house's realm.
     */
    @Test
    void theHollowedsMusterCostsTheCrownAndTheWitherIsFreedOrBound() {
        OrderBeats b = read("hollowed");
        assertEquals(List.of("creed", "muster", "heat", "wither", "whats_left"),
                b.beats().stream().map(OrderBeats.Spec::key).toList());
        assertEquals(List.of("FRIEND", "WARDEN", "CHAMPION", "-", "-"),
                b.beats().stream().map(s -> titled(s.rewards())).toList());
        var ride = b.standing(b.key("muster.ride"));
        var herald = b.standing(b.key("muster.herald"));
        assertTrue(ride.get("crown") < herald.get("crown") && herald.get("crown") < 0, ride + " " + herald);
        OrderBeats.Spec wither = b.beats().get(3);
        assertEquals(List.of("free", "bind"), wither.choice().stream().map(OrderBeats.End::key).toList());
        assertEquals(List.of(Deed.Kind.BARGAIN_KEPT, Deed.Kind.BARGAIN_REFUSED),
                wither.choice().stream().map(e -> e.deeds().get(0).kind()).toList());
        assertTrue(b.standing(b.key("wither.free")).get("hollowed") > 0
                && b.standing(b.key("wither.bind")).get("hollowed") < 0);
        OrderBeats.Spec last = b.beats().get(4);
        assertEquals(List.of("home LEAD", "dark LEAD"),
                last.choice().stream().map(e -> e.key() + " " + titled(e.rewards())).toList());

        StoryWorld w = world(2027);
        Questline q = castLine(w, 2027, "hollowed");
        var house = w.houseOf(((Ref.PersonRef) q.role(Role.PATRON).orElseThrow()).id()).orElseThrow();
        Ending rideEnd = beat(q, b, "muster").choice().stream().filter(e -> e.key().equals(b.key("muster.ride")))
                .findFirst().orElseThrow();
        Ref.TownRef town = (Ref.TownRef) rideEnd.objectives().get(0).target();
        var held = w.ix.realmHouse(w.town(town.id()).orElseThrow().land());
        assertTrue(held.isPresent() && !held.get().equals(house), "the Muster rides on another realm's town");
        assertEquals(List.of(b.key("whats_left.home"), b.key("whats_left.dark")),
                q.endings().stream().map(Ending::key).toList());
    }

    /**
     * #2119: the letter, hide (keep the secret or confess it), the pages, the crisis, the pilgrimage, the shot (charge
     * the Cannon or warn a ruler); Kneeler to Ringer. The letter leads to a cell's member: a living member of another
     * house who is not its ruler, the same one the cell's secret is kept with.
     */
    @Test
    void theVigilsLetterLeadsToAMemberAndTheShotEndsTheLine() {
        OrderBeats b = read("vigil");
        assertEquals(List.of("letter", "hide", "pages", "pilgrimage", "shot"),
                b.beats().stream().map(OrderBeats.Spec::key).toList());
        assertEquals(List.of("keep WARDEN", "confess -"),
                b.beats().get(1).choice().stream().map(e -> e.key() + " " + titled(e.rewards())).toList());
        assertTrue(b.standing(b.key("hide.confess")).get("vigil") < 0);
        assertTrue(b.standing(b.key("shot.charge")).get("vigil") > 0
                && b.standing(b.key("shot.warn")).get("vigil") < 0);

        StoryWorld w = world(2027);
        Questline q = castLine(w, 2027, "vigil");
        var house = w.houseOf(((Ref.PersonRef) q.role(Role.PATRON).orElseThrow()).id()).orElseThrow();
        Undertaking letter = beat(q, b, "letter");
        Objective find = letter.stages().get(0).objectives().get(0);
        assertEquals(Verb.FIND, find.verb());
        Ref.PersonRef member = (Ref.PersonRef) find.target();
        var of = w.houseOf(member.id()).orElseThrow();
        assertTrue(!of.equals(house) && !w.ruler(of).orElseThrow().id().equals(member.id()), "a cadet, not a ruler");
        assertEquals(member, beat(q, b, "hide").stages().get(0).objectives().get(0).target());
        assertEquals(List.of(b.key("shot.charge"), b.key("shot.warn")), q.endings().stream().map(Ending::key).toList());
    }
}
