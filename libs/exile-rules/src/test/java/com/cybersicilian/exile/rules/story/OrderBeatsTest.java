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
                d.memoryYears(), d.bargainers(), d.ringActs(), d.tieWeight());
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

    @Test
    void theFilesReadAndABadOneIsRefused() {
        CORE.forEach(f -> assertEquals(f, read(f).faction()));
        assertThrows(IllegalArgumentException.class, () -> OrderBeats.parse("""
                {"faction": "x", "beats": [
                  {"band": 1, "key": "a", "steps": [{"verb": "TALK", "target": "PATRON"}]},
                  {"band": 1, "key": "b", "steps": [{"verb": "TALK", "target": "PATRON"}]}]}"""));
        assertThrows(IllegalArgumentException.class, () -> OrderBeats.parse("""
                {"faction": "x", "beats": [
                  {"band": 5, "key": "a", "steps": [{"verb": "TALK", "target": "PATRON"}]}]}"""));
    }
}
