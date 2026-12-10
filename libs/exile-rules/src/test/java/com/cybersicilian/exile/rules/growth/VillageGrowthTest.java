package com.cybersicilian.exile.rules.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.growth.VillageGrowth.Building;
import com.cybersicilian.exile.rules.growth.VillageGrowth.Candidate;
import com.cybersicilian.exile.rules.growth.VillageGrowth.Catalogue;
import com.cybersicilian.exile.rules.growth.VillageGrowth.Layout;
import com.cybersicilian.exile.rules.growth.VillageGrowth.Needs;
import com.cybersicilian.exile.rules.growth.VillageGrowth.Slot;
import com.cybersicilian.exile.rules.growth.VillageGrowth.Stage;
import com.cybersicilian.exile.rules.growth.VillageGrowth.State;
import com.cybersicilian.exile.rules.growth.VillageGrowth.Tier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class VillageGrowthTest {
    /** hut: two stages; farm: one; smithy: one, needs a village tag "home" from the hut. */
    private static final Map<String, List<Stage>> PLANS = Map.of(
            "hut", List.of(stage("hut", 0, 50, 2, Set.of(), Set.of("home")), stage("hut", 1, 10, 0, Set.of(), Set.of())),
            "farm", List.of(stage("farm", 0, 50, 0, Set.of("farmer"), Set.of())),
            "smithy", List.of(new Stage("smithy", "a", 0, 50, 0, Set.of("smith"), Set.of(), Set.of(), Set.of(), Set.of("home"))));

    private static final Catalogue CAT = new Catalogue() {
        @Override
        public List<String> variants(String blueprint) {
            return PLANS.containsKey(blueprint) ? List.of("a") : List.of();
        }

        @Override
        public Optional<Stage> stage(String blueprint, String variant, int stage) {
            List<Stage> s = PLANS.get(blueprint);
            return s == null || stage >= s.size() ? Optional.empty() : Optional.of(s.get(stage));
        }
    };

    private static Stage stage(String bp, int n, int priority, int beds, Set<String> trades, Set<String> tags) {
        return new Stage(bp, "a", n, priority, beds, trades, tags, Set.of(), Set.of(), Set.of());
    }

    private static final Layout LAYOUT = new Layout(List.of(
            new Slot("hut", Tier.START, 0), new Slot("farm", Tier.CORE, 0), new Slot("smithy", Tier.CORE, 0),
            new Slot("hut", Tier.SECONDARY, 0)), Set.of(), 1);

    private static final VillageGrowth.Purse RICH = (s, after) -> true, POOR = (s, after) -> false;

    private static Building done(String id, String bp, int stage) {
        return new Building(id, bp, "a", stage, true, bp.equals("hut") ? Set.of("home") : Set.of());
    }

    @Test
    void startTierGoesFirst() {
        State st = new State();
        Candidate c = VillageGrowth.evaluate(st, LAYOUT, CAT, List.of(), 0, Needs.NONE, RICH, 0, new SplittableRandom(1)).orElseThrow();
        assertEquals("hut", c.stage().blueprint());
        assertFalse(c.upgrade());
    }

    @Test
    void villageTagsGateAndUpgradesJoin() {
        List<Building> built = List.of(done("b1", "hut", 0));
        List<Candidate> all = VillageGrowth.candidates(new State(), LAYOUT, CAT, built, Needs.NONE, 0, null, new SplittableRandom(2));
        assertTrue(all.stream().anyMatch(c -> c.stage().blueprint().equals("smithy")), "the hut's tag opens the smithy");
        assertTrue(all.stream().anyMatch(c -> c.upgrade() && c.building().equals("b1")), "the hut may go to stage 1");
        assertTrue(all.stream().noneMatch(c -> c.slot() != null && c.slot().tier() == Tier.SECONDARY), "core gates secondary");
        assertFalse(VillageGrowth.newAllowed(PLANS.get("smithy").get(0), List.of()));
    }

    @Test
    void unaffordableWaitsAsPending() {
        State st = new State();
        assertTrue(VillageGrowth.evaluate(st, LAYOUT, CAT, List.of(), 0, Needs.NONE, POOR, 0, new SplittableRandom(3)).isEmpty());
        assertNotNull(st.pending);
        assertEquals("hut", st.pending.blueprint());
        Candidate c = VillageGrowth.evaluate(st, LAYOUT, CAT, List.of(), 0, Needs.NONE, RICH, 10, new SplittableRandom(3)).orElseThrow();
        assertEquals("hut", c.stage().blueprint());
        assertNull(st.pending);
    }

    @Test
    void fallbackBuildsWhatTheStoresCanPayAfterClaims() {
        State st = new State();
        List<Building> built = List.of(done("b1", "hut", 0));
        // Only the farm is affordable after claims; whatever is drawn first, the farm (or nothing) starts.
        VillageGrowth.Purse farmOnly = (s, after) -> s.blueprint().equals("farm");
        for (int seed = 0; seed < 20; seed++) {
            State s = new State();
            Optional<Candidate> c = VillageGrowth.evaluate(s, LAYOUT, CAT, built, 0, Needs.NONE, farmOnly, 0, new SplittableRandom(seed));
            assertTrue(c.isEmpty() || c.get().stage().blueprint().equals("farm"));
        }
        assertTrue(st.pending == null);
    }

    @Test
    void stalledADayOpensTheNextTier() {
        State st = new State();
        st.pending = new VillageGrowth.Pending("farm", "a", 0, null);
        List<Building> built = List.of(done("b1", "hut", 0));
        for (long t = 0; t <= VillageGrowth.STALL_VALVE + VillageGrowth.IDLE_STEP; t += VillageGrowth.IDLE_STEP) VillageGrowth.idle(st, 0, t);
        assertEquals(Tier.SECONDARY, VillageGrowth.valveTier(st, LAYOUT, CAT, built, 0));
        VillageGrowth.idle(st, 1, 0);
        assertEquals(0, st.idleTicks, "a work under way is not a stall");
    }

    @Test
    void strikesCoolAndStrikeOut() {
        State st = new State();
        assertEquals(VillageGrowth.STRIKE_COOLDOWN, st.struck("hut", 0));
        assertTrue(st.cooling("hut", 10));
        for (int i = 1; i < VillageGrowth.STRIKE_OUT - 1; i++) st.struck("hut", 0);
        assertEquals(VillageGrowth.STRUCK_OUT_COOLDOWN, st.struck("hut", 0));
        assertTrue(st.struckOut("hut"));
        assertEquals(Tier.CORE, VillageGrowth.lowestOpenTier(st, LAYOUT, CAT, List.of(), 0), "a struck-out start slot no longer holds its tier");
        st.placed("hut");
        assertFalse(st.struckOut("hut"));
    }

    @Test
    void needsWeighCandidates() {
        Stage hut = PLANS.get("hut").get(0), farm = PLANS.get("farm").get(0);
        assertEquals(50 * 6, VillageGrowth.weight(50, 6, hut, Needs.NONE));
        assertEquals(50 * 6 * 3, VillageGrowth.weight(50, 6, hut, new Needs(1, Set.of())));
        assertEquals(50 * 4 * 3, VillageGrowth.weight(50, 4, farm, new Needs(0, Set.of("farmer"))));
    }

    @Test
    void fullTownWaitsBeforeLookingAgain() {
        List<Building> built = new ArrayList<>(List.of(done("b1", "hut", 1), done("b2", "farm", 0), done("b3", "smithy", 0), done("b4", "hut", 1)));
        State st = new State();
        assertTrue(VillageGrowth.evaluate(st, LAYOUT, CAT, built, 0, Needs.NONE, RICH, 5, new SplittableRandom(4)).isEmpty());
        assertEquals(5 + VillageGrowth.NO_PROJECTS_WAIT, st.noProjectsUntil);
        st.finished();
        assertEquals(0, st.noProjectsUntil);
    }

    @Test
    void maxConstructionsHolds() {
        assertTrue(VillageGrowth.evaluate(new State(), LAYOUT, CAT, List.of(), 1, Needs.NONE, RICH, 0, new SplittableRandom(5)).isEmpty());
    }
}
