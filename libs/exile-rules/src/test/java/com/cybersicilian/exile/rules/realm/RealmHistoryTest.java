package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.event.Apply;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.history.Annals;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import org.junit.jupiter.api.Test;

import java.util.*;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Loss;

import static org.junit.jupiter.api.Assertions.*;

/** 300 years over the fixture: lawful every turn, varied per seed, and readable. The done-test for #1419. */
class RealmHistoryTest {
    private static final int YEARS = 300;

    /** What one history run produced. */
    record Run(RealmState end, List<RealmEvent> events, int maxKingdoms, int kingdomsEnded, int maxShare) {
        Map<String, Integer> kinds() {
            Map<String, Integer> m = new TreeMap<>();
            for (RealmEvent e : events) m.merge(e.getClass().getSimpleName(), 1, Integer::sum);
            return m;
        }

        int count(Class<? extends RealmEvent> k) {
            return (int) events.stream().filter(k::isInstance).count();
        }
    }

    private static final Map<Long, Run> RUNS = new HashMap<>();

    /** One unchecked 300-year run over 40 regions per seed, shared by the tests that only read it. */
    static synchronized Run cached(long seed) {
        return RUNS.computeIfAbsent(seed, s -> run(s, 40, false));
    }

    static Run run(long seed, int lands, boolean checkEveryTurn) {
        RealmFixture.Setup f = RealmFixture.setup(seed, lands);
        Invariants inv = new Invariants();
        List<RealmEvent> all = new ArrayList<>();
        int[] stats = new int[3];
        Set<Integer> kingdomsSeen = new HashSet<>();
        RealmState[] prev = {f.genesis()};
        History.run(f.genesis(), f.world(), f.config(), YEARS, (r, w) -> {
            all.addAll(r.events());
            if (checkEveryTurn) {
                assertEquals(r.next(), Apply.fold(prev[0], r.events()), "fold == next at turn " + r.baseTurn());
                inv.check(r.next(), r.events(), f.config());
                inv.season(w, r.events(), r.baseTurn());
            }
            prev[0] = r.next();
            Set<Integer> kingdoms = new HashSet<>();
            for (Holding h : r.next().holdings()) if (h.rank() == Rank.KINGDOM) kingdoms.add(h.id().v());
            for (int k : kingdomsSeen) if (!kingdoms.contains(k)) stats[1]++;
            kingdomsSeen.clear();
            kingdomsSeen.addAll(kingdoms);
            stats[0] = Math.max(stats[0], kingdoms.size());
        });
        return new Run(prev[0], all, stats[0], stats[1], stats[2]);
    }

    @Test
    void historyIsLawfulEveryTurn() {
        // Seed 8 once had a defender's ally allied to an attacker's ally (#1419 review).
        for (long seed : new long[]{1, 2, 3, 4, 8}) run(seed, 60, true);
    }

    @Test
    void historyIsVariedPerSeed() {
        for (long seed = 1; seed <= 6; seed++) {
            Run r = cached(seed);
            String at = "seed " + seed + ": " + r.kinds();
            assertTrue(r.count(HeirSucceeded.class) >= 9, "several successions, " + at);
            assertTrue(r.count(Revolted.class) + r.count(WarDeclared.class) >= 3, "revolts or wars, " + at);
            assertTrue(r.count(WarDeclared.class) >= 1, "at least one war, " + at);
            assertTrue(r.count(PactMade.class) >= 1 && r.count(Married.class) >= 1, "a marriage alliance, " + at);
            assertTrue(r.count(HoldingChangedHands.class) + r.count(Usurped.class) >= 1, "holdings change hands, " + at);
            assertTrue(r.kinds().size() >= 18, "many kinds of event, " + at);
        }
    }

    @Test
    void kingdomsRiseAndFallAcrossSeeds() {
        int risen = 0;
        int fallen = 0;
        for (long seed = 1; seed <= 6; seed++) {
            Run r = cached(seed);
            if (r.maxKingdoms() > 0) risen++;
            fallen += r.kingdomsEnded();
        }
        assertTrue(risen >= 1, "a kingdom rose in some seed");
        assertTrue(fallen >= 1, "a kingdom fell in some seed");
    }

    /**
     * Heirlooms mark occasions, not every season: well under one a year is commissioned, and with sacks, ended houses
     * and mishaps a few dozen are still kept at the Wake.
     */
    @Test
    void heirloomsAreRareAndAFewDozenSurvive() {
        // Per seed, only what holds on every history: well under one made a year, and some lost or won. How many are
        // still held is the seed's luck (one realm rule moved by a season shifts it, #1730, #1787), so it is held as a
        // mean over eight histories, the way the ruins count is (RealmSitesTest.sixteenHistoriesLeaveAHandfulOfRuinsEach).
        List<Runnable> checks = new ArrayList<>();
        long keptAll = 0;
        int seeds = 8;
        for (long seed = 1; seed <= seeds; seed++) {
            Run r = cached(seed);
            int made = r.count(ArtifactMade.class);
            long kept = r.end().artifacts().stream().filter(a -> a.holder().isPresent()).count();
            keptAll += kept;
            Map<Loss, Integer> how = new TreeMap<>();
            r.events().stream().filter(ArtifactMoved.class::isInstance)
                    .forEach(e -> how.merge(((ArtifactMoved) e).how(), 1, Integer::sum));
            String at = "seed " + seed + ": made " + made + ", kept " + kept + ", moved " + how;
            System.out.println("heirlooms, " + at);
            checks.add(() -> {
                assertTrue(made < YEARS / 2, "well under one a year, " + at);
                assertFalse(how.isEmpty(), "some are lost or won, " + at);
            });
        }
        checks.forEach(Runnable::run);
        double mean = (double) keptAll / seeds;
        assertTrue(mean >= 20 && mean <= 80, "a few dozen kept on average over " + seeds + " histories: " + mean);
    }

    /** A reeve's house is raised as a family, so it outlives its founder (#1562): few end within thirty years. */
    @Test
    void reeveHousesOutliveTheirFounders() {
        int raised = 0;
        int quick = 0;
        for (long seed = 1; seed <= 6; seed++) {
            Map<Integer, Integer> at = new HashMap<>();
            for (RealmEvent e : cached(seed).events()) {
                if (e instanceof HouseRaised r) {
                    raised++;
                    at.put(r.house().id().v(), e.turn());
                    assertTrue(r.founder().spouse().isPresent(), "a reeve is raised with a spouse");
                }
                if (e instanceof HouseEnded h && at.containsKey(h.house().v())
                        && e.turn() - at.get(h.house().v()) <= 120) quick++;
            }
        }
        assertTrue(raised > 0, "houses are raised");
        assertTrue(quick * 20 <= raised, "at most one in twenty ends within thirty years: " + quick + " of " + raised);
    }

    /**
     * The floor on surviving realms (#1562; Ian, 2026-12-14): a duke keeps three baronies in his own hand and a king
     * five, granting the farthest of the rest to a reeve's family each spring, so no history ends as one realm (before
     * the limit seeds 3 and 8 did, one ruler holding 17 and 39 baronies himself) and the grants happen in every run.
     */
    @Test
    void noHistoryEndsAsOneRealm() {
        int all = 0;
        for (long seed = 1; seed <= 8; seed++) {
            Run r = cached(seed);
            Map<Integer, Integer> houseOf = new HashMap<>();
            r.end().people().forEach(p -> houseOf.put(p.id().v(), p.house().v()));
            Set<Integer> realms = new HashSet<>();
            for (Holding h : r.end().holdings()) {
                if (h.liege().isEmpty() && h.holder().isPresent()) realms.add(houseOf.get(h.holder().get().v()));
            }
            long granted = r.events().stream()
                    .filter(e -> e instanceof HoldingChangedHands c && c.why() == Why.GRANTED).count();
            assertTrue(realms.size() >= 2, "seed " + seed + " ends as " + realms.size() + " realm");
            assertTrue(granted > 0, "seed " + seed + ": a ruler over the limit grants a barony");
            all += realms.size();
        }
        assertTrue(all >= 40, "five realms a history on average over seeds 1 to 8: " + all + " in all");
    }

    /** A granted barony goes to a new house, raised as a reeve's family, and its ruler is left within reach of the
     * limit: each spring's grant is the one barony farthest from the seat. */
    @Test
    void aGrantRaisesAReevesHouseOnTheGrantedBarony() {
        Run r = cached(1);
        Map<Integer, Integer> raisedAt = new HashMap<>();
        int grants = 0;
        for (RealmEvent e : r.events()) {
            if (e instanceof HouseRaised h) raisedAt.put(h.founder().id().v(), e.turn());
            if (e instanceof HoldingChangedHands c && c.why() == Why.GRANTED) {
                grants++;
                assertEquals(0, Math.floorMod(e.turn(), 4), "a grant is made in spring");
                assertEquals(Integer.valueOf(e.turn()), raisedAt.get(c.holder().orElseThrow().v()),
                        "the grant goes to a house raised for it that season");
                assertTrue(c.liege().isPresent(), "a granted barony keeps a liege");
            }
        }
        assertTrue(grants > 0, "grants in seed 1");
    }

    /** A settled grudge names its two houses and what it was over (#1562). */
    @Test
    void aSettledGrudgeNamesItsHousesAndItsCause() {
        RealmFixture.Setup f = RealmFixture.setup(7, 40);
        Annals annals = new Annals(f.genesis(), f.lands(), f.config(), -300);
        List<String> settled = new ArrayList<>();
        History.run(f.genesis(), f.world(), f.config(), YEARS, (r, w) -> {
            for (RealmEvent e : r.events()) {
                Optional<String> told = annals.tell(e, 0);
                if (e instanceof GrudgeSettled) settled.add(told.orElseThrow());
            }
        });
        assertFalse(settled.isEmpty(), "grudges are settled in three centuries");
        for (String l : settled) {
            assertTrue(l.matches("(House|the) .+ laid down its grudge against (House|the) .+ over .+"), l);
            assertFalse(l.contains("an old grudge"), l);
        }
    }

    /** The rules' revolts happen in most runs, and realms survive them (the rise-and-fall test still holds). */
    @Test
    void vassalsRevoltInMostRuns() {
        int seeds = 0;
        int total = 0;
        for (long seed = 1; seed <= 6; seed++) {
            int n = cached(seed).count(Revolted.class);
            System.out.println("revolts, seed " + seed + ": " + n);
            total += n;
            if (n > 0) seeds++;
        }
        assertTrue(total > 0, "revolts happen");
        assertTrue(seeds >= 4, "in most runs: " + seeds + " of 6");
    }

    @Test
    void historyReadsAsAChronicle() {
        RealmFixture.Setup f = RealmFixture.setup(7, 40);
        Annals annals = new Annals(f.genesis(), f.lands(), f.config(), -300);
        List<String> lines = new ArrayList<>();
        History.run(f.genesis(), f.world(), f.config(), YEARS, (r, w) -> {
            for (RealmEvent e : r.events()) annals.line(e).ifPresent(lines::add);
        });
        System.out.println("=== A chronicle of 300 years (seed 7) ===");
        lines.forEach(System.out::println);
        System.out.println("=== " + lines.size() + " lines ===");
        assertTrue(lines.size() >= 300, "a substantial chronicle");
        assertTrue(lines.size() <= 300 * 4 * 12, "not a flood");
        assertTrue(lines.get(0).startsWith("Year -300"), "dated from the start");
        assertTrue(lines.stream().allMatch(l -> l.matches("Year +-?\\d+, \\w+ +\\| .+")), "every line is dated");
        assertTrue(lines.stream().anyMatch(l -> l.contains("made war")), "wars are told");
        assertTrue(lines.stream().anyMatch(l -> l.contains("succeeded")), "successions are told");
        for (String l : lines) {
            assertFalse(l.contains("#c:"), "a material tag in words: " + l);
            assertFalse(l.contains("["), "terms in prose: " + l);
            assertFalse(l.contains("Vale "), "a place by its name: " + l);
            assertFalse(l.matches(".*\\b\\d+(st|nd|rd|th)\\b.*"), "no ordinal on a house: " + l);
            assertFalse(l.matches(".*House [^ ]*\\d.*"), "no number in a house name: " + l);
            assertFalse(l.matches(".*(the [A-Z][a-z]+) was named \\1.*"), "an epithet told once: " + l);
        }
        RealmState end = History.run(f.genesis(), f.world(), f.config(), YEARS, (r, w) -> { }).state();
        end.houses().forEach(h -> assertFalse(h.nameKey().matches(".*\\d.*"), "house name " + h.nameKey()));
    }
}
