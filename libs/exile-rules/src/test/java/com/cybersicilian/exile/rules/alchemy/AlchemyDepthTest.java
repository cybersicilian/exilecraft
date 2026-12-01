package com.cybersicilian.exile.rules.alchemy;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * #1219 and Ian's 1 Dec 2026 calls: reagents move the brew up or down, position alone decides what brews (any reagents
 * that add up to a node's depth reach it), and nodes are fields that blend where they overlap.
 */
class AlchemyDepthTest {
    static final AlchemyConfig CFG = AlchemyConfig.DEFAULTS;

    static AlchemyIngredient plain(String id, double x, double y) { return new AlchemyIngredient(id, List.of(new Vec3(x, y, 0)), null); }

    static AlchemyIngredient reagent(String id, double rise) { return new AlchemyIngredient(id, List.of(new Vec3(0, 0, rise)), null); }

    static final Map<String, AlchemyIngredient> ALL = Map.ofEntries(
            Map.entry("east1", plain("east1", 1, 0)), Map.entry("east3", plain("east3", 3, 0)),
            Map.entry("north4", plain("north4", 0, 4)), Map.entry("west4", plain("west4", -4, 0)),
            Map.entry("west375", plain("west375", -3.75, 0)),
            Map.entry("lime", reagent("lime", 2)), Map.entry("ash", reagent("ash", 2)), Map.entry("potash", reagent("potash", 1)),
            Map.entry("quicksilver", reagent("quicksilver", -3)), Map.entry("lead", reagent("lead", -3)),
            Map.entry("up7", reagent("up7", 7)), Map.entry("down7", reagent("down7", -7)));

    static AlchemyMap.Node node(String id, double x, double y, double z, double r) {
        return new AlchemyMap.Node(id, BrewKind.DRAUGHT, new Vec3(x, y, z), r, null, 5);
    }

    /** A ten-unit pot (depth 5): a raised node, a sunk one, two overlapping fields to the west, a curdle sphere below north. */
    static final AlchemyMap POT = new AlchemyMap("pot", "water", 10, 10,
            List.of(node("lift", 3, 0, 2, 1), node("deep", -4, 0, -3, 1), node("a", -3, 0, 0, 1.2), node("b", -4.5, 0, 0, 1.2)),
            List.of(new AlchemyMap.Curdle(new Vec3(0, 4, -3), 1.0)),
            List.of());

    static AlchemyCauldron brew(String... ids) {
        AlchemyCauldron c = new AlchemyCauldron(POT, CFG, AlchemySkill.Brewer.of(1));
        for (String id : ids) {
            c.add(ALL.get(id), 1);
            for (int i = 0; i < 100 && c.stir() == AlchemyCauldron.StirOutcome.MOVED; i++) { }
        }
        return c;
    }

    static AlchemyCauldron.HeatResult pump(AlchemyCauldron c) {
        AlchemyCauldron.HeatResult r = null;
        for (int i = 0; i < CFG.heatPumps(); i++) r = c.heat();
        return r;
    }

    static String landed(AlchemyCauldron c) {
        pump(c);
        return c.landings().isEmpty() ? null : c.landings().get(0).nodeId();
    }

    @Test
    void reagentsMoveTheBrewUpOrDown() {
        assertEquals(new Vec3(0, 0, 2), ALL.get("lime").end());
        assertTrue(ALL.get("lime").reagent());
        assertFalse(ALL.get("east3").reagent());
        assertEquals(-3, ALL.get("lead").rise(), 1e-12);
        assertTrue(brew("east3", "lime").marker().near(new Vec3(3, 0, 2), 1e-9));
    }

    @Test
    void anyReagentsThatAddUpReachARaisedNode() {
        assertEquals("lift", landed(brew("east3", "lime")), "the ideal reagent");
        assertEquals("lift", landed(brew("east3", "ash")), "another reagent of the same lift");
        assertEquals("lift", landed(brew("east3", "potash", "potash")), "a weaker reagent, twice");
        assertNull(landed(brew("east3")), "on the surface below the node: too far down");
        AlchemyCauldron half = new AlchemyCauldron(POT, CFG, AlchemySkill.Brewer.of(1));
        half.add(ALL.get("east3"), 1);
        half.add(ALL.get("lime"), 0);   // unground: rises only 0.7, short of the node's field
        for (int i = 0; i < 100 && half.stir() == AlchemyCauldron.StirOutcome.MOVED; i++) { }
        assertNull(landed(half));
    }

    @Test
    void twoDifferentSinkingReagentsBrewTheSameDeepNode() {
        assertEquals("deep", landed(brew("west4", "lead")));
        assertEquals("deep", landed(brew("west4", "quicksilver")));
    }

    @Test
    void aCurdleSphereSpoilsAnyBrewThatEntersIt() {
        assertFalse(brew("north4").isSludge(), "on the surface, above the patch");
        assertTrue(brew("north4", "lead").isSludge(), "sinking into it");
        assertTrue(brew("north4", "quicksilver").isSludge());
        assertTrue(POT.inCurdle(new Vec3(0, 4, -3)));
    }

    @Test
    void betweenTwoFieldsTheBrewTakesWeakerVersionsOfBoth() {
        AlchemyCauldron c = brew("west375");
        AlchemyCauldron.HeatResult r = pump(c);
        assertEquals(AlchemyCauldron.HeatOutcome.BREWED, r.outcome());
        assertEquals("a", r.nodeId(), "equal strength: ties go by id");
        assertEquals(List.of("b"), r.blended());
        assertEquals(2, c.landings().size());
        for (AlchemyCauldron.Landing l : c.landings()) assertEquals(1 - 0.75 / 1.2, l.accuracy(), 1e-9);
    }

    @Test
    void aFieldBelowTheBlendFloorAddsNothing() {
        AlchemyCauldron c = brew("west4");   // 0.5 from b's centre, 1.0 from a's: a's strength is 1/6, under the floor
        AlchemyCauldron.HeatResult r = pump(c);
        assertEquals("b", r.nodeId());
        assertTrue(r.blended().isEmpty());
        assertEquals(1, c.landings().size());
    }

    @Test
    void cancellingReagentsReturnToTheSurfaceAndDepthIsClamped() {
        AlchemyCauldron c = new AlchemyCauldron(POT, CFG, AlchemySkill.Brewer.of(1));
        c.add(ALL.get("up7"), 1);
        c.add(ALL.get("down7"), 1);
        assertEquals(AlchemyCauldron.StirOutcome.MOVED, c.stir(5));
        assertEquals(5, c.marker().z(), 1e-9, "the pot's depth is half its inner radius");
        for (int i = 0; i < 100 && c.stir() == AlchemyCauldron.StirOutcome.MOVED; i++) { }
        assertEquals(0, c.marker().z(), 1e-9, "queued together, the legs cancel: the queued path is not clamped");
        assertEquals(-2, brew("up7", "down7").marker().z(), 1e-9, "stirred out one at a time, the rise past the rim is lost");
    }

    @Test
    void ladlePullsTowardTheCentreInDepthToo() {
        AlchemyCauldron up = brew("lime");
        up.ladle();
        assertTrue(up.marker().near(new Vec3(0, 0, 1), 1e-9));
        AlchemyCauldron c = brew("east3", "lime");
        c.ladle();
        double k = 1 - 1 / Math.sqrt(13);
        assertTrue(c.marker().near(new Vec3(3 * k, 0, 2 * k), 1e-9));
    }

    @Test
    void saltTurnsAboutTheVerticalAxisAndKeepsDepth() {
        AlchemyCauldron c = brew("east3", "lime");
        c.salt("sea_salt", 90);
        assertTrue(c.marker().near(new Vec3(0, -3, 2), 1e-9), "east turned 90 clockwise is south, at the same depth");
        assertEquals(new Vec3(1, 2, 3).rotate(90).z(), 3, 1e-12);
    }

    @Test
    void replayIsExactInDepth() {
        AlchemyCauldron c = brew("east3", "lime");
        c.ladle();
        c.salt("rock_salt", -15);
        AlchemyCauldron r = AlchemyCauldron.replay(POT, CFG, c.brewer(), c.steps(), ALL::get);
        assertEquals(c.marker(), r.marker());
        assertEquals(c.held(), r.held());
    }

    @Test
    void aSmallerVesselKeepsTheBasesDepth() {
        AlchemyMap clay = POT.within(4);
        assertEquals(POT.depth(), clay.depth(), 1e-12);
        assertEquals(5, POT.depth(), 1e-12);
        assertTrue(clay.node("lift").isPresent(), "a node is kept by its plan distance");
        assertEquals(Vec3.of(new Vec2(1, 2), 0), new AlchemyMap.Node("a", BrewKind.FLASK, new Vec2(1, 2), 1, null, 1).pos());
    }

    @Test
    void anOldCardThatMissesIsReSolved() {
        // Written when lime still walked two units east: east1 then lime landed on lift. Now lime only rises.
        List<AlchemyStep> old = List.of(new AlchemyStep.Add("east1", 1), new AlchemyStep.Add("lime", 1),
                new AlchemyStep.Stir(10), new AlchemyStep.Heat(), new AlchemyStep.Heat(), new AlchemyStep.Heat());
        AlchemyRecipeCard card = new AlchemyRecipeCard("pot", old, BrewKind.DRAUGHT, List.of("lift"));
        AlchemySkill.Brewer b = AlchemySkill.Brewer.of(1);
        assertFalse(AlchemySolver.makes(card, POT, CFG, b, ALL));
        AlchemyRecipeCard fixed = AlchemySolver.resolve(card, POT, CFG, b, ALL);
        assertNotEquals(card, fixed);
        assertTrue(AlchemySolver.makes(fixed, POT, CFG, b, ALL));
        assertEquals(List.of("lift"), fixed.effectIds());
        assertTrue(fixed.ingredients().keySet().stream().anyMatch(id -> ALL.get(id).reagent()), "some reagent lifts the brew");
        AlchemyCauldron again = fixed.repeat(POT, CFG, b, ALL::get);
        assertTrue(again.result().orElseThrow().effects().get(0).accuracy() >= 1 - AlchemySolver.AIM - 1e-9);
    }

    @Test
    void aCardThatStillLandsIsKeptAsItIs() {
        AlchemyCauldron c = brew("east3", "lime");
        landed(c);
        AlchemyRecipeCard card = AlchemyRecipeCard.of(c).orElseThrow();
        assertSame(card, AlchemySolver.resolve(card, POT, CFG, AlchemySkill.Brewer.of(1), ALL));
    }

    @Test
    void theSolverReachesADeepNodeWithWhicheverReagentIsToHand() {
        AlchemySkill.Brewer b = AlchemySkill.Brewer.of(1);
        Map<String, AlchemyIngredient> noLead = new HashMap<>(ALL);
        noLead.remove("lead");
        List<AlchemyStep> steps = AlchemySolver.solve(POT, CFG, b, List.of("deep"), noLead, List.of()).orElseThrow();
        AlchemyCauldron c = AlchemyCauldron.replay(POT, CFG, b, steps, noLead::get);
        assertEquals("deep", c.landings().get(0).nodeId());
        assertTrue(c.held().contains("quicksilver") || c.held().contains("down7"), "another sinking reagent stands in for lead");
        assertTrue(AlchemySolver.solve(POT, CFG, b, List.of("nowhere"), ALL, List.of()).isEmpty());
    }
}
