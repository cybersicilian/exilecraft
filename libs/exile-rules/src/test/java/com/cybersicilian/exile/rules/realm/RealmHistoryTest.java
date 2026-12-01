package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.event.Apply;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import org.junit.jupiter.api.Test;

import java.util.*;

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
            Run r = run(seed, 40, false);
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
            Run r = run(seed, 40, false);
            if (r.maxKingdoms() > 0) risen++;
            fallen += r.kingdomsEnded();
        }
        assertTrue(risen >= 1, "a kingdom rose in some seed");
        assertTrue(fallen >= 1, "a kingdom fell in some seed");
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
    }
}
