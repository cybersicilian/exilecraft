package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.calc.BeastNames;
import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.codec.RealmCodec;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.BeastRaided;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.BeastSlain;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.BeastWoke;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.EpithetEarned;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiteFell;
import com.cybersicilian.exile.rules.realm.model.Beast;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.people.BeastKind;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Land;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Beasts and their lairs (#1682, docs/lore-generation.md): a beast wakes only at a den its kind takes, which its waking
 * makes its lair; it raids towns within its reach; the heroes who hunt it are untitled adults of the houses it
 * wronged; a slain beast leaves its lair cleared and its slayer named. Lawfulness every turn (fold == next) is
 * {@code RealmPlacesTest.featuredHistoryIsLawfulEveryTurn}; the runs are {@link RealmSitesTest}'s.
 */
class RealmBeastsTest {
    private static final long[] SEEDS = {1, 2};

    @Test
    void lairsLieAtTheirKindsDens() {
        for (long seed : SEEDS) {
            RealmSitesTest.Run r = RealmSitesTest.run(seed);
            Map<Integer, Site> sites = r.sites();
            for (Beast b : r.end().beasts()) {
                Site lair = sites.get(b.lair().v());
                assertEquals(Site.Kind.LAIR, lair.kind(), "a beast's lair: " + b);
                assertEquals(b.land(), lair.land());
                BeastKind k = r.f().config().beast(b.kind());
                Land land = r.land(b.land());
                boolean den = lair.feature().map(i -> k.densAt(land.feature(i).kind())).orElse(false);
                boolean ruin = k.ruins() && r.end().sites().stream().anyMatch(s -> s.settlement() && !s.standing()
                        && s.land().equals(lair.land()) && s.feature().equals(lair.feature())
                        && s.fell().get().by().turn() <= b.woke());
                assertTrue(den || ruin, "at a den its kind takes, or a ruin: " + b + " " + lair);
                assertEquals(b.alive(), lair.standing(), "a lair stands while its beast lives: " + b);
            }
            Set<String> spots = new HashSet<>();
            for (Site s : r.end().sites()) {
                if (s.kind() == Site.Kind.LAIR) assertTrue(spots.add(s.land().v() + ":" + s.feature()), "one lair a den: " + s);
            }
        }
    }

    @Test
    void raidsFallWithinReachAndRavageOnlyHamlets() {
        for (long seed : SEEDS) {
            RealmSitesTest.Run r = RealmSitesTest.run(seed);
            Geo geo = Geo.of(r.f().lands());
            Map<Integer, Beast> beasts = byId(r.end());
            Map<Long, SiteFell> fellBy = new HashMap<>();
            for (SiteFell f : r.all(SiteFell.class)) {
                if (!f.head().causes().isEmpty()) fellBy.put(f.head().causes().get(0).eventId(), f);
            }
            for (BeastRaided e : r.all(BeastRaided.class)) {
                Beast b = beasts.get(e.beast().v());
                BeastKind k = r.f().config().beast(b.kind());
                assertTrue(geo.hops(b.land(), e.where()) <= k.reach(), "in reach: " + e);
                assertTrue(e.dead() >= 1);
                e.wronged().ifPresent(h -> assertTrue(b.wronged().contains(h), "the house is wronged: " + e));
                SiteFell f = fellBy.get(e.id());
                assertEquals(e.razed(), f != null && f.how() == Site.How.RAVAGED, "a ravaged town is a ruin: " + e);
            }
        }
    }

    @Test
    void heroesAreUntitledKinOfTheWronged() {
        for (long seed : SEEDS) {
            RealmSitesTest.Run r = RealmSitesTest.run(seed);
            Map<Integer, Beast> beasts = byId(r.end());
            Map<Integer, Person> people = new HashMap<>();
            r.f().genesis().people().forEach(p -> people.put(p.id().v(), p));
            r.end().people().forEach(p -> people.put(p.id().v(), p));
            Set<Long> slain = new HashSet<>();
            for (BeastSlain e : r.all(BeastSlain.class)) {
                Beast b = beasts.get(e.beast().v());
                assertTrue(slain.add(e.beast().v() + 0L), "slain once: " + e);
                assertEquals(Optional.of(new Beast.Slain(e.hero(), e.cause())), b.slain());
                assertEquals(e.head().site(), Optional.of(b.lair()), "slain in its lair: " + e);
                Person hero = people.get(e.hero().v());
                if (hero != null) assertTrue(b.wronged().contains(hero.house()), "a wronged house's hero: " + e);
                assertTrue(r.all(SiteFell.class).stream().anyMatch(f -> f.site().equals(b.lair())
                        && f.how() == Site.How.CLEARED), "its lair is cleared: " + e);
            }
            Set<Integer> named = r.all(EpithetEarned.class).stream()
                    .filter(e -> e.epithet().startsWith("epithet.the_") && r.f().config().beasts().stream()
                            .anyMatch(k -> k.epithet().equals(e.epithet())))
                    .map(e -> e.person().v()).collect(Collectors.toSet());
            for (BeastSlain e : r.all(BeastSlain.class)) {
                Person hero = people.get(e.hero().v());
                if (hero != null && hero.epithetKey().isPresent()) continue;
                assertTrue(named.contains(e.hero().v()), "a slayer is named for the kill: " + e);
            }
        }
    }

    @Test
    void theHistoryHasBeastsRaidsAndHeroes() {
        int woke = 0, raids = 0, slain = 0, fallen = 0;
        for (long seed : SEEDS) {
            RealmSitesTest.Run r = RealmSitesTest.run(seed);
            woke += r.all(BeastWoke.class).size();
            raids += r.all(BeastRaided.class).size();
            slain += r.all(BeastSlain.class).size();
            fallen += (int) r.all(PersonDied.class).stream().filter(d -> d.death() == RealmEvent.Death.BEAST).count();
            int cap = Math.max(1, r.f().lands().size() / 12);
            // Counted event by event, in the order they happened: a season's hunt comes before its waking
            // (Beasts.run), so a beast slain in a season is no longer awake when another wakes in that season.
            int awake = 0;
            for (RealmEvent e : r.events()) {
                if (e instanceof BeastSlain) awake--;
                if (e instanceof BeastWoke) {
                    awake++;
                    assertTrue(awake <= cap, "at most " + cap + " beasts awake, but " + awake + " at " + e);
                }
                assertTrue(awake >= 0, "a beast is slain only while awake: " + e);
            }
        }
        assertTrue(woke >= 2, "beasts wake: " + woke);
        assertTrue(raids >= 2, "beasts raid: " + raids);
        assertTrue(slain >= 1, "heroes slay beasts: " + slain);
        assertTrue(fallen >= 1, "beasts kill: " + fallen);
    }

    @Test
    @SuppressWarnings("unchecked")
    void beastsSurviveTheCodecAndOldDataKnowsNone() {
        RealmState end = RealmSitesTest.run(1).end();
        assertFalse(end.beasts().isEmpty());
        assertEquals(end, RealmCodec.decode(RealmCodec.encode(end)));
        Map<String, Object> v4 = new LinkedHashMap<>(RealmCodec.encode(end));
        v4.put("version", 4);
        v4.remove("beasts");
        assertTrue(RealmCodec.decode(v4).beasts().isEmpty(), "version 4 knew no beasts");
        TurnConfig c = RealmSitesTest.run(1).f().config();
        assertEquals(c, RealmCodec.decodeConfig(RealmCodec.encode(c)));
        Map<String, Object> old = new LinkedHashMap<>(RealmCodec.encode(c));
        old.remove("beasts");
        assertTrue(RealmCodec.decodeConfig(old).beasts().isEmpty(), "an old config has no roster");
    }

    @Test
    void aBestiary() {
        RealmSitesTest.Run r = RealmSitesTest.run(1);
        Path data = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/naming");
        Peoples peoples = Files.isDirectory(data) ? Peoples.load(data) : Peoples.EMPTY;
        long seed = r.f().config().seed();
        Map<Integer, Long> raids = r.all(BeastRaided.class).stream()
                .collect(Collectors.groupingBy(e -> e.beast().v(), Collectors.counting()));
        System.out.println("Beasts after 300 years (seed 1): " + r.end().beasts().size() + " woke, "
                + r.all(BeastRaided.class).size() + " raids, " + r.all(BeastSlain.class).size() + " slain, "
                + r.all(PersonDied.class).stream().filter(d -> d.death() == RealmEvent.Death.BEAST).count()
                + " killed by beasts");
        for (Beast b : r.end().beasts()) {
            Feature f = r.sites().get(b.lair().v()).feature().map(i -> r.land(b.land()).feature(i)).orElse(null);
            System.out.println("  " + BeastNames.spell(peoples, seed, b) + " the " + b.kind() + " (" + b.namer()
                    .map(n -> n.v()).orElse("unnamed") + "), woke turn " + b.woke() + " at "
                    + (f == null ? "a ruin" : f.kind()) + " on land " + b.land().v() + ", " + raids.getOrDefault(
                    b.id().v(), 0L) + " raids, wronged " + b.wronged().size() + (b.alive() ? ", lives" : ", slain"));
        }
    }

    private static Map<Integer, Beast> byId(RealmState s) {
        return s.beasts().stream().collect(Collectors.toMap(b -> b.id().v(), b -> b));
    }
}
