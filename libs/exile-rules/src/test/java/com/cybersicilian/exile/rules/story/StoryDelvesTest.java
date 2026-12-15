package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiegeSettled;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.delve.Anchors;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delve.Room;
import com.cybersicilian.exile.rules.story.delve.Delves;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Emergent dungeons (docs/emergent-dungeons.md): every storied site the history left is planned as a delve whose every
 * room and thing rests on a history event, every questline that goes to a site has a room for each objective it sets
 * there, and one history event can be followed end to end: a war razes a town, the ruin is a delve, a questline sends
 * a player into it, and a friend's letter opens that questline.
 */
class StoryDelvesTest {
    private static final long[] SEEDS = {1, 2, 3};
    private static final long LAST_SEED = 16;
    private static final UUID ME = new UUID(0, 1698);

    @Test
    void everyDelveRestsOnTheHistoryAndHangsFromItsThreshold() {
        Director.Config cfg = Director.Config.defaults();
        Map<String, Integer> shells = new TreeMap<>();
        Map<String, Integer> kinds = new TreeMap<>();
        for (long seed : SEEDS) {
            StoryWorld w = StorySitesTest.world(seed);
            List<Delve> delves = Delves.plan(w, cfg);
            assertEquals(delves, Delves.plan(w, cfg), "one ledger, one plan: seed " + seed);
            for (Delve d : delves) {
                Site s = w.site(d.site().id()).orElseThrow();
                assertEquals(Optional.of(d.shell()), Delves.shell(s));
                assertEquals(Room.Kind.THRESHOLD, d.rooms().get(0).kind(), d.site().toString());
                assertEquals(0, d.rooms().get(0).depth());
                for (Room r : d.rooms().subList(1, d.rooms().size())) {
                    List<Delve.Passage> in = d.passages().stream().filter(p -> p.to() == r.id()).toList();
                    assertEquals(1, in.size(), "one way in to room " + r.id() + " of " + d.site());
                    assertEquals(d.room(in.get(0).from()).orElseThrow().depth() + 1, r.depth());
                    assertFalse(r.contents().isEmpty(), "no empty room past the threshold");
                }
                for (Content c : d.contents()) {
                    assertTrue(w.event(c.event()).isPresent(), "cites a told event: " + c);
                    switch (c) {
                        case Content.Grave g -> assertTrue(w.resolves(g.dead()), "a ledger person: " + g);
                        case Content.Lost l -> assertEquals(Optional.of(s.id()),
                                w.artifact(l.artifact().id()).orElseThrow().lostIn(), "lost here: " + l);
                        case Content.Lair l -> assertEquals(s.id(), w.beast(l.beast().id()).orElseThrow().lair());
                        case Content.Telling t -> t.events().forEach(e -> assertEquals(Optional.of(s.id()),
                                w.event(e).orElseThrow().head().site(), "told here"));
                        case Content.Scar x -> { }
                    }
                }
                shells.merge(d.shell().name(), 1, Integer::sum);
                d.rooms().forEach(r -> kinds.merge(r.kind().name(), 1, Integer::sum));
            }
        }
        System.out.println("Delves over seeds 1-3 by shell: " + shells + "; rooms: " + kinds);
        for (String k : List.of("CRYPT", "BARROW", "DEN")) assertTrue(shells.containsKey(k), "a " + k + ": " + shells);
        for (Room.Kind k : Room.Kind.values()) assertTrue(kinds.containsKey(k.name()), "a " + k + " room: " + kinds);
    }

    @Test
    void everyQuestlineAtASiteHasARoomForEachObjectiveThere() {
        Director.Config cfg = Director.Config.defaults();
        int anchored = 0;
        Set<Verb> verbs = new HashSet<>();
        for (long seed : StorySitesTest.SITE_SEEDS) { // a beast to slay inside needs a seed where one lives
            StoryWorld w = StorySitesTest.world(seed);
            Choices choices = Choices.seeded(seed);
            List<Questline> all = new ArrayList<>(Director.plan(w, cfg, choices).questlines());
            for (Lead l : Hooks.find(w, cfg)) {
                if (l.role(Role.SITE).isPresent()) all.add(Arcs.build(l, choices.shape(l), w, cfg));
            }
            for (Questline q : all) {
                Optional<Ref> site = q.role(Role.SITE);
                if (site.isEmpty()) continue;
                Site s = w.site(((Ref.SiteRef) site.get()).id()).orElseThrow();
                Delve d = Delves.plan(w, s, cfg).orElseThrow(() -> new AssertionError("no delve at " + s));
                assertEquals(List.of(), Anchors.missed(d, q, w), q.id() + " at " + d.shell());
                List<Anchors.Anchor> a = Anchors.of(d, q, w);
                assertFalse(a.isEmpty(), "the questline goes in: " + q.id());
                a.forEach(x -> verbs.add(x.objective().verb()));
                anchored += a.size();
            }
        }
        System.out.println("Objectives anchored to rooms over seeds 1-3 and " + StorySitesTest.BEAST_SEED + ": " + anchored + ", verbs " + verbs);
        assertTrue(verbs.contains(Verb.REACH) && verbs.contains(Verb.SLAY), "reach and slay inside: " + verbs);
    }

    /**
     * One event end to end: a siege, the place it razed or left (a burnt town first, else the field it was fought on),
     * the delve, the questline that goes there and the friend's letter that opens it.
     */
    @Test
    void aWarLeavesAPlaceAndAFriendsLetterLeadsIntoIt() {
        Director.Config cfg = Director.Config.defaults();
        Map<String, Integer> seen = new TreeMap<>();
        Optional<Walk> best = Optional.empty();
        for (long seed = 1; seed <= LAST_SEED && best.filter(Walk::razed).isEmpty(); seed++) {
            StoryWorld w = StorySitesTest.world(seed);
            for (Lead l : Hooks.find(w, cfg)) {
                Optional<Site> at = l.role(Role.SITE).flatMap(r -> w.site(((Ref.SiteRef) r).id()));
                if (at.isEmpty()) continue;
                seen.merge("at a site", 1, Integer::sum);
                Optional<Ref> patron = l.role(Role.PATRON).filter(r -> r instanceof Ref.PersonRef p && w.alive(p.id()));
                if (patron.isEmpty()) continue;
                seen.merge("with a living patron", 1, Integer::sum);
                Site s = at.get();
                Optional<RealmEvent> by = s.fell().flatMap(f -> w.event(f.by().eventId()))
                        .or(() -> w.event(s.made().eventId()));
                Optional<SiegeSettled> siege = by.flatMap(e -> siegeOf(e, w));
                if (siege.isEmpty()) continue;
                boolean razed = s.fell().filter(f -> f.how() == Site.How.RAZED).isPresent();
                seen.merge(razed ? "razed by a siege" : "left by a siege", 1, Integer::sum);
                if (best.isPresent() && (best.get().razed() || !razed)) continue;
                Person friend = w.person(((Ref.PersonRef) patron.get()).id()).orElseThrow();
                Circle c = new Circle(ME, w, List.of(new Bond(ME, friend.id(), Bond.Kind.FRIEND, "before", "before", 0)),
                        List.of(), Optional.empty(), Optional.empty(), false, Renown.none(ME), List.of(), List.of(),
                        List.of());
                Optional<Happening> ask = Happenings.find(c, Diary.fresh()).stream()
                        .filter(h -> h.kind() == Happening.Kind.ASK && h.replies().stream()
                                .anyMatch(r -> r.opens().filter(o -> o.subject().equals(l.subject())).isPresent()))
                        .findFirst();
                if (ask.isEmpty()) continue;
                seen.merge("asked for by letter", 1, Integer::sum);
                best = Optional.of(new Walk(seed, l, s, by.get(), siege.get(), razed, ask.get(), c, w));
            }
        }
        assertTrue(best.isPresent(), "a place a war left, asked for by letter, in seeds 1-" + LAST_SEED + ": " + seen);
        Walk x = best.get();
        StoryWorld w = x.w();
        Questline q = Arcs.build(x.lead(), Choices.seeded(x.seed()).shape(x.lead()), w, cfg);
        assertEquals(List.of(), Checks.check(q, w), q.id());
        Delve d = Delves.plan(w, x.site(), cfg).orElseThrow();
        if (x.razed()) {
            assertTrue(d.rooms().get(0).contents().contains(new Content.Scar(Delve.Wound.BURNT, x.by().head().id())),
                    "the threshold shows the burning");
        }
        assertTrue(d.contents().stream().anyMatch(c -> c instanceof Content.Telling t
                && t.events().contains(x.by().head().id()) || c.event() == x.by().head().id()), "the delve tells it");
        List<Anchors.Anchor> anchors = Anchors.of(d, q, w);
        assertTrue(anchors.stream().anyMatch(a -> a.objective().verb() == Verb.REACH && a.room() == 0)
                || anchors.stream().anyMatch(a -> a.objective().verb() == Verb.READ), "the questline goes in: " + anchors);
        assertEquals(List.of(), Anchors.missed(d, q, w));
        System.out.println("Walkthrough candidates over seeds: " + seen);
        System.out.println(walk(x.seed(), x.siege(), x.by(), x.site(), d, q, anchors, x.ask(), x.c(), w));
    }

    private record Walk(long seed, Lead lead, Site site, RealmEvent by, SiegeSettled siege, boolean razed,
                        Happening ask, Circle c, StoryWorld w) {
    }

    /** The siege an event is, or the one among its causes. */
    private static Optional<SiegeSettled> siegeOf(RealmEvent e, StoryWorld w) {
        if (e instanceof SiegeSettled s) return Optional.of(s);
        return e.head().causes().stream().flatMap(c -> w.event(c.eventId(), SiegeSettled.class).stream()).findFirst();
    }

    private static String walk(long seed, SiegeSettled siege, RealmEvent by, Site s, Delve d, Questline q,
                               List<Anchors.Anchor> anchors, Happening ask, Circle c, StoryWorld w) {
        StringBuilder b = new StringBuilder("== Seed " + seed + ": from a siege to a delve ==\n");
        b.append("1. Year ").append(siege.turn() / StoryWorld.TURNS_A_YEAR).append(": siege of town ")
                .append(siege.town().v()).append(", ").append(siege.outcome()).append(", ").append(siege.dead())
                .append(" dead (event ").append(siege.head().id()).append(")\n");
        b.append("2. Site ").append(s.id().v()).append(", a ").append(s.kind())
                .append(s.fell().map(f -> ", falls " + f.how()).orElse(", made")).append(" by event ")
                .append(by.head().id()).append(" (").append(by.getClass().getSimpleName()).append(")\n");
        b.append("3. Delve: ").append(d.shell()).append(" in the ").append(d.style().v()).append(" style, ")
                .append(d.decay()).append(" (").append(d.years()).append(" years), acts ").append(d.band().low())
                .append('-').append(d.band().high()).append('\n');
        for (Room r : d.rooms()) {
            b.append("   room ").append(r.id()).append(' ').append(r.kind()).append(" depth ").append(r.depth())
                    .append(' ').append(r.size()).append(": ").append(r.contents()).append('\n');
        }
        b.append("4. Letter: ").append(Outline.render(ask, c).strip().replace("\n", "\n   ")).append('\n');
        b.append("5. Questline:\n   ").append(Outline.render(q, w).strip().replace("\n", "\n   ")).append('\n');
        b.append("6. Anchors:\n");
        anchors.forEach(a -> b.append("   ").append(a.objective().verb()).append(' ').append(a.objective().target())
                .append(" -> room ").append(a.room()).append(' ').append(d.room(a.room()).orElseThrow().kind())
                .append('\n'));
        return b.toString();
    }
}
