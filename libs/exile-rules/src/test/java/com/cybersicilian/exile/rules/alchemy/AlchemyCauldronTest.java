package com.cybersicilian.exile.rules.alchemy;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AlchemyCauldronTest {
    static final AlchemyConfig CFG = AlchemyConfig.DEFAULTS;

    /** Ten-unit water map: a draught node due north at 5, a flask node due east at 5, a curdle to the south-west. */
    static final AlchemyMap WATER = new AlchemyMap("water", "water", 10, 10,
            List.of(new AlchemyMap.Node("north_draught", BrewKind.DRAUGHT, new Vec2(0, 5), 1.0, null, 10),
                    new AlchemyMap.Node("east_flask", BrewKind.FLASK, new Vec2(5, 0), 1.0, null, 8),
                    new AlchemyMap.Node("north_far", BrewKind.DRAUGHT, new Vec2(0, 8), 1.0, null, 12),
                    new AlchemyMap.Node("tensile", BrewKind.DRAUGHT, new Vec2(-5, 5), 1.0, "tensium", 30)),
            List.of(new AlchemyMap.Curdle(new Vec2(-4, -4), 1.5)),
            List.of());

    static final AlchemyIngredient NORTH5 = new AlchemyIngredient("north5", List.of(AlchemyProperty.RESTORATIVE.leg(5)), null);
    static final AlchemyIngredient EAST5 = new AlchemyIngredient("east5", List.of(AlchemyProperty.STIMULANT.leg(5)), null);
    static final AlchemyIngredient NORTH3 = new AlchemyIngredient("north3", List.of(AlchemyProperty.RESTORATIVE.leg(3)), null);
    static final AlchemyIngredient SOUTHWEST = new AlchemyIngredient("southwest",
            List.of(AlchemyProperty.TOXIC.leg(4), AlchemyProperty.VOLATILE.leg(4)), null);
    static final AlchemyIngredient TENSIUM = new AlchemyIngredient("tensium_reagent",
            List.of(AlchemyProperty.VOLATILE.leg(5), AlchemyProperty.RESTORATIVE.leg(5)), "tensium");
    static final Map<String, AlchemyIngredient> ALL = Map.of("north5", NORTH5, "east5", EAST5, "north3", NORTH3,
            "southwest", SOUTHWEST, "tensium_reagent", TENSIUM);

    static AlchemyCauldron fresh(int level) { return new AlchemyCauldron(WATER, CFG, AlchemySkill.Brewer.of(level)); }

    static void stirAll(AlchemyCauldron c) {
        for (int i = 0; i < 100 && c.stir() == AlchemyCauldron.StirOutcome.MOVED; i++) { }
    }

    static void heatFull(AlchemyCauldron c) {
        for (int i = 0; i < CFG.heatPumps(); i++) c.heat();
    }

    @Test
    void markerStartsAtCentreAndFollowsTheIngredientPath() {
        AlchemyCauldron c = fresh(1);
        assertEquals(Vec3.ZERO, c.marker());
        c.add(NORTH5, 1);
        assertEquals(1, c.pendingPath().size());
        assertEquals(AlchemyCauldron.StirOutcome.MOVED, c.stir());
        assertTrue(c.marker().near(new Vec3(0, 1, 0), 1e-9));
        stirAll(c);
        assertTrue(c.marker().near(new Vec3(0, 5, 0), 1e-9));
        assertTrue(c.pendingPath().isEmpty());
        assertEquals(AlchemyCauldron.StirOutcome.NO_PATH, c.stir());
    }

    @Test
    void pathsQueueOneAfterAnother() {
        AlchemyCauldron c = fresh(1);
        c.add(NORTH5, 1);
        c.add(EAST5, 1);
        assertEquals(new Vec3(5, 5, 0), c.pendingPath().get(1));
        c.stir(7);
        assertTrue(c.marker().near(new Vec3(2, 5, 0), 1e-9), "stir crosses from one path into the next");
    }

    @Test
    void grindingLengthensThePath() {
        AlchemyCauldron unground = fresh(1);
        unground.add(NORTH5, 0);
        stirAll(unground);
        assertEquals(5 * CFG.ungroundScale(), unground.marker().y(), 1e-9);
        assertEquals(1.0, AlchemyIngredient.scaleFor(1, CFG), 1e-9);
        assertEquals(1.0, AlchemyIngredient.grindOnce(0.9, CFG), 1e-9);
        assertEquals(0.25, AlchemyIngredient.grindOnce(0, CFG), 1e-9);
    }

    @Test
    void heatingOnANodeBrewsItsEffect() {
        AlchemyCauldron c = fresh(1);
        c.add(NORTH5, 1);
        stirAll(c);
        assertEquals(AlchemyCauldron.HeatOutcome.HEATING, c.heat().outcome());
        assertEquals(AlchemyCauldron.HeatOutcome.HEATING, c.heat().outcome());
        AlchemyCauldron.HeatResult r = c.heat();
        assertEquals(AlchemyCauldron.HeatOutcome.BREWED, r.outcome());
        assertEquals("north_draught", r.nodeId());
        AlchemyBrew brew = c.result().orElseThrow();
        assertEquals(BrewKind.DRAUGHT, brew.kind());
        assertEquals(3, brew.effects().get(0).grade(), "dead centre is grade III");
        assertEquals(1.0, brew.effects().get(0).accuracy(), 1e-9);
        assertFalse(brew.masterwork(), "masterwork needs Alchemy 99");
        assertEquals(AlchemyCauldron.HeatOutcome.NOTHING, c.heat().outcome(), "a node brews once");
    }

    @Test
    void heatingOffANodeDoesNothingAndLosesHeat() {
        AlchemyCauldron c = fresh(1);
        c.add(NORTH3, 1);
        stirAll(c);
        assertEquals(AlchemyCauldron.HeatOutcome.NOTHING, c.heat().outcome());
        assertTrue(c.result().isEmpty(), "nothing brewed is still plain base");
    }

    @Test
    void fartherNodeWithLargerRadiusCanCatchMarker() {
        AlchemyMap map = new AlchemyMap("wide", "water", 10, 10, List.of(
                new AlchemyMap.Node("small", BrewKind.DRAUGHT, new Vec2(1, 0), 0.5, null, 1),
                new AlchemyMap.Node("wide", BrewKind.DRAUGHT, new Vec2(2, 0), 3, null, 1)), List.of(), List.of());
        AlchemyCauldron c = new AlchemyCauldron(map, CFG, AlchemySkill.Brewer.of(1));
        c.add(PINCH, 1);   // in, not yet stirred: the marker is still at the centre
        assertEquals("wide", c.catching().orElseThrow().id());
    }

    /** An ingredient whose path barely moves the marker. */
    static final AlchemyIngredient PINCH = new AlchemyIngredient("pinch", List.of(new Vec3(0.01, 0, 0)), null);

    @Test
    void theBareBaseBrewsNothingEvenOverANode() {
        AlchemyMap map = new AlchemyMap("over", "water", 10, 10, List.of(
                new AlchemyMap.Node("centre", BrewKind.DRAUGHT, new Vec2(0, 0), 2, null, 1)), List.of(), List.of());
        AlchemyCauldron c = new AlchemyCauldron(map, CFG, AlchemySkill.Brewer.of(1));
        assertTrue(c.catching().isEmpty(), "nothing is in, so no field is taken");
        for (int i = 0; i < CFG.heatPumps(); i++) assertEquals(AlchemyCauldron.HeatOutcome.NOTHING, c.heat().outcome());
        assertTrue(c.result().isEmpty(), "pumping plain water leaves plain water");
        c.add(PINCH, 1);
        heatFull(c);
        assertEquals("centre", c.result().orElseThrow().effects().get(0).id(), "one ingredient in, and it brews");
        Optional<List<AlchemyStep>> solved = AlchemySolver.solve(map, CFG, AlchemySkill.Brewer.of(1), List.of("centre"),
                Map.of("pinch", PINCH), List.of());
        assertTrue(solved.orElseThrow().stream().anyMatch(s -> s instanceof AlchemyStep.Add), "the solver puts one in");
    }

    @Test
    void leavingAndReturningToNodeLosesHeatEvenWithoutPumpingOutside() {
        AlchemyCauldron c = fresh(1);
        c.add(NORTH5, 1);
        stirAll(c);
        c.heat();
        c.ladle();
        c.ladle();
        c.add(new AlchemyIngredient("return", List.of(new Vec3(0, 2, 0)), null), 1);
        stirAll(c);
        assertEquals(1, c.heat().progress());
    }

    @Test
    void strengthFallsWithDistance() {
        AlchemyCauldron c = fresh(1);
        c.add(NORTH5, 1);
        c.add(EAST5, (0.5 - CFG.ungroundScale()) / (1 - CFG.ungroundScale())); // 2.5 east
        stirAll(c);
        // Too far: 2.5 from the node with radius 1
        assertEquals(AlchemyCauldron.HeatOutcome.NOTHING, c.heat().outcome());

        AlchemyCauldron near = fresh(1);
        near.add(new AlchemyIngredient("n", List.of(new Vec3(0.7, 5, 0)), null), 1);
        stirAll(near);
        heatFull(near);
        AlchemyBrew.Effect e = near.result().orElseThrow().effects().get(0);
        assertEquals(0.3, e.accuracy(), 1e-9);
        assertEquals(1, e.grade(), "landing at the edge is grade I");
    }

    @Test
    void widerCatchReachesFartherButGradesByTheBaseRadius() {
        assertTrue(landOff(1.2, AlchemySkill.Brewer.of(30)).isEmpty(), "1.2 away misses a radius-1 node; no step at 30 (#98)");
        AlchemyBrew.Effect e = landOff(1.2, new AlchemySkill.Brewer(30, false, false, 0.25, 0)).orElseThrow().effects().get(0);
        assertEquals(0.0, e.accuracy(), 1e-9);
        assertEquals(1, e.grade());
    }

    /** Brews one landing {@code off} east of the north node (radius 1) by {@code brewer}; empty when it misses. */
    static java.util.Optional<AlchemyBrew> landOff(double off, AlchemySkill.Brewer brewer) {
        AlchemyCauldron c = new AlchemyCauldron(WATER, CFG, brewer);
        c.add(new AlchemyIngredient("off", List.of(new Vec3(off, 5, 0)), null), 1);
        stirAll(c);
        heatFull(c);
        return c.result();
    }

    @Test
    void catchRadiusBonusWidensTheCatch() {   // #744
        assertTrue(landOff(1.2, AlchemySkill.Brewer.of(1)).isEmpty());
        assertTrue(landOff(1.2, new AlchemySkill.Brewer(1, false, false, 0.25, 0)).isPresent());
        assertEquals(1.5, new AlchemySkill.Brewer(30, false, false, 0.5, 0).catchMultiplier(), 1e-9);
    }

    @Test
    void brewStrengthGradesALandingNearerTheCentreButKeepsItsAccuracy() {   // #744
        AlchemyBrew.Effect plain = landOff(0.7, AlchemySkill.Brewer.of(1)).orElseThrow().effects().get(0);
        AlchemyBrew.Effect strong = landOff(0.7, new AlchemySkill.Brewer(1, false, false, 0, 0.4)).orElseThrow().effects().get(0);
        assertEquals(0.3, strong.accuracy(), 1e-9, "the landing is where it fell");
        assertEquals(AlchemyPotency.baseGrade(0.3 + 0.4 * 0.7, CFG), strong.grade());
        assertTrue(strong.grade() >= plain.grade());
        AlchemyBrew.Effect full = landOff(0.7, new AlchemySkill.Brewer(1, false, false, 0, 1)).orElseThrow().effects().get(0);
        assertEquals(3, full.grade(), "full strength grades as a dead-centre landing");
    }

    @Test
    void brewStrengthAlsoLengthensTheBrew() {   // #744, Ian 30 Nov: stronger and longer
        AlchemyBrew plain = landOff(0.7, AlchemySkill.Brewer.of(1)).orElseThrow();
        AlchemyBrew strong = landOff(0.7, new AlchemySkill.Brewer(1, false, false, 0, 0.4)).orElseThrow();
        assertEquals(1, plain.lasting(), 1e-9);
        assertEquals(1.4, strong.lasting(), 1e-9);
        int base = AlchemyPotency.durationTicks(30, 1, false, plain.lasting(), CFG);
        assertEquals(600, base);
        assertEquals(base, AlchemyPotency.durationTicks(30, 1, false, CFG), "no lasting is the old duration");
        assertEquals(840, AlchemyPotency.durationTicks(30, 1, false, strong.lasting(), CFG));
        assertEquals(Math.round(30 * 0.5 * CFG.masterworkDuration() * 1.4 * 20),
                AlchemyPotency.durationTicks(30, 0.5, true, strong.lasting(), CFG), "stacks with finishes and masterwork");
        assertEquals(1, AlchemyBrew.sludge("water").lasting(), 1e-9);
        assertEquals(1, new AlchemyBrew("water", BrewKind.DRAUGHT, List.of(), false, false, 0.2).lasting(), 1e-9,
                "never shorter than unskilled");
    }

    @Test
    void brewerBonusesDefaultToNoneAndClamp() {
        AlchemySkill.Brewer old = new AlchemySkill.Brewer(40, true, true);
        assertEquals(0, old.catchBonus());
        assertEquals(0, old.strength());
        AlchemySkill.Brewer wild = new AlchemySkill.Brewer(1, false, false, -1, 2);
        assertEquals(0, wild.catchBonus());
        assertEquals(1, wild.strength());
    }

    @Test
    void levelSixtyAddsAGradeAndNinetyNineMakesMasterworks() {
        AlchemyCauldron c = new AlchemyCauldron(WATER, CFG, AlchemySkill.Brewer.of(99));
        c.add(NORTH5, 1);
        stirAll(c);
        heatFull(c);
        AlchemyBrew b = c.result().orElseThrow();
        assertEquals(4, b.effects().get(0).grade());
        assertTrue(b.masterwork());
    }

    @Test
    void upToThreeEffectsInTurnAndOnlyOneKind() {
        AlchemyCauldron c = fresh(70);
        c.add(NORTH5, 1);
        stirAll(c);
        heatFull(c);
        c.add(NORTH3, 1);
        stirAll(c);
        heatFull(c);
        assertEquals(2, c.landings().size());
        // Walk to the flask node: a draught brew can't take a flask effect.
        for (int i = 0; i < 20; i++) c.ladle();
        assertEquals(Vec3.ZERO, c.marker());
        c.add(EAST5, 1);
        stirAll(c);
        assertEquals(AlchemyCauldron.HeatOutcome.NOTHING, c.heat().outcome());
        assertEquals(BrewKind.DRAUGHT, c.result().orElseThrow().kind());
    }

    @Test
    void fourEffectsWithLongerDurationFromCompoundLore() {
        AlchemyMap dense = new AlchemyMap("d", "water", 10, 10,
                List.of(node("a", 0, 1), node("b", 0, 2), node("c", 0, 3), node("d", 0, 4)), List.of(), List.of());
        AlchemyIngredient up1 = new AlchemyIngredient("up1", List.of(new Vec3(0, 1, 0)), null);
        for (boolean lore : new boolean[] {false, true}) {
            AlchemyCauldron c = new AlchemyCauldron(dense, CFG, new AlchemySkill.Brewer(1, false, lore));
            for (int i = 0; i < 4; i++) {
                c.add(up1, 1);
                stirAll(c);
                heatFull(c);
            }
            assertEquals(4, c.landings().size());
            assertEquals(lore ? 1.3 : 1, c.result().orElseThrow().lasting(), 1e-9);
            var card = AlchemyRecipeCard.of(c).orElseThrow();
            for (int level : List.of(1, 20, 45, 70, 99, 1)) {
                var brewer = new AlchemySkill.Brewer(level, false, false, 0.5 * level / 99, 0.4 * level / 99);
                var replay = card.repeat(dense, CFG, brewer, ignored -> up1);
                assertTrue(card.matches(replay));
                assertEquals(brewer.lasting(), replay.result().orElseThrow().lasting(), 1e-9);
                assertEquals(AlchemyFinish.Check.OK, AlchemyFinish.canAdd(List.of(AlchemyFinish.SPLASH),
                        AlchemyFinish.RESONANT, BrewKind.DRAUGHT, false, AlchemySkill.FINISH_SLOTS));
            }
        }
    }

    @Test
    void recoverAnIntermediateCatchWithoutGainingTheAuthorsQualityOrExtraEffects() {
        // The first field is just out of novice reach. Maximum reach would mix in the second.
        var map = new AlchemyMap("dense", "water", 10, 10, List.of(
                new AlchemyMap.Node("one", BrewKind.DRAUGHT, new Vec2(0, 6.05), 1, null, 5),
                new AlchemyMap.Node("two", BrewKind.DRAUGHT, new Vec2(0, 6.11), 1, null, 5)), List.of(), List.of());
        var maker = new AlchemySkill.Brewer(99, false, true, 0.2, 0.4);
        var master = new AlchemyCauldron(map, CFG, maker);
        master.add(NORTH5, 1);
        stirAll(master);
        heatFull(master);
        var card = AlchemyRecipeCard.of(master).orElseThrow();
        assertEquals(List.of("one"), card.effectIds());
        for (double reach : new double[]{0.0, 0.5}) {
            var hand = new AlchemySkill.Brewer(1, false, false, reach, 0);
            var saved = card.repeat(map, CFG, hand, ALL::get);
            assertTrue(card.matches(saved));
            assertEquals(1, saved.brewer().level());
            assertEquals(1, saved.result().orElseThrow().lasting(), 1e-9);
            assertTrue(card.matches(AlchemyCauldron.replay(map, CFG, saved.brewer(), saved.steps(), ALL::get)));
            var absent = new AlchemyRecipeCard(card.mapId(), card.steps(), card.kind(), List.of("missing"));
            assertFalse(absent.matches(absent.repeat(map, CFG, hand, ALL::get)));
            var wrong = new AlchemyRecipeCard(card.mapId(), card.steps(), BrewKind.FLASK, card.effectIds());
            assertFalse(wrong.matches(saved));
            assertFalse(AlchemySolver.makes(card, map, CFG, hand, Map.of()));
        }
    }

    @Test
    void legacyThreeEffectCardAndSavedBrewKeepTheirExactOrder() {
        var dense = new AlchemyMap("d", "water", 10, 10,
                List.of(node("a", 0, 5), node("b", 0, 5), node("c", 0, 5), node("d", 0, 5)), List.of(), List.of());
        var old = new AlchemySkill.Brewer(1, false, false, 0, 0, false, false, 3);
        var c = new AlchemyCauldron(dense, CFG, old);
        c.add(NORTH5, 1);
        stirAll(c);
        heatFull(c);
        var card = AlchemyRecipeCard.of(c).orElseThrow();
        assertEquals(List.of("a", "b", "c"), card.effectIds());
        var replay = card.repeat(dense, CFG, AlchemySkill.Brewer.of(1), ALL::get);
        assertTrue(card.matches(replay));
        assertEquals(3, replay.brewer().recordedLimit());
        assertEquals(c.result(), AlchemyCauldron.replay(dense, CFG, replay.brewer(), replay.steps(), ALL::get).result());
        assertFalse(new AlchemyRecipeCard("d", card.steps(), card.kind(), List.of("c", "b", "a")).matches(replay));
    }

    static AlchemyMap.Node node(String id, double x, double y) {
        return new AlchemyMap.Node(id, BrewKind.DRAUGHT, new Vec2(x, y), 0.4, null, 5);
    }

    @Test
    void crossingACurdlePatchSpoilsToSludge() {
        AlchemyCauldron c = fresh(1);
        c.add(SOUTHWEST, 1);
        stirAll(c);
        assertTrue(c.isSludge());
        assertTrue(WATER.inCurdle(c.marker()) || c.marker().distance(new Vec3(-4, -4, 0)) <= 1.5 + 1e-9);
        assertEquals(AlchemyCauldron.StirOutcome.SLUDGE, c.stir());
        assertFalse(c.add(NORTH5, 1));
        AlchemyBrew b = c.result().orElseThrow();
        assertTrue(b.sludge());
        assertEquals(AlchemyBrew.SLUDGE_ID, b.effects().get(0).id());
    }

    @Test
    void sludgeEffectIsSeededAndNeverACoating() {
        AlchemyMap.Node a = AlchemyBrew.sludgeEffect(WATER, 42);
        assertEquals(a, AlchemyBrew.sludgeEffect(WATER, 42));
        for (long s = 0; s < 50; s++) assertNotEquals(BrewKind.COATING, AlchemyBrew.sludgeEffect(WATER, s).kind());
    }

    @Test
    void ladlePullsMarkerAndPathTowardTheCentre() {
        AlchemyCauldron c = fresh(1);
        c.add(NORTH5, 1);
        c.add(EAST5, 1);
        c.stir(5);
        c.ladle();
        assertTrue(c.marker().near(new Vec3(0, 4, 0), 1e-9));
        assertTrue(c.pendingPath().get(0).near(new Vec3(5, 4, 0), 1e-9), "the queued path moves with the marker");
        AlchemyCauldron centre = fresh(1);
        assertEquals(AlchemyCauldron.StirOutcome.NO_PATH, centre.ladle());
    }

    @Test
    void saltTurnsMarkerAndPathClockwise() {
        AlchemyCauldron c = fresh(1);
        c.add(NORTH5, 1);
        c.add(NORTH3, 1);
        c.stir(5);
        assertTrue(c.previewSalt(90).near(new Vec3(5, 0, 0), 1e-9));
        c.salt("sea_salt", 90);
        assertTrue(c.marker().near(new Vec3(5, 0, 0), 1e-9), "north turned 90 clockwise is east");
        assertTrue(c.pendingPath().get(0).near(new Vec3(8, 0, 0), 1e-9));
        heatFull(c);
        assertEquals(BrewKind.FLASK, c.result().orElseThrow().kind());
    }

    @Test
    void saltThroughACurdleSpoils() {
        AlchemyCauldron c = fresh(1);
        c.add(SOUTHWEST, 0); // ends short of the patch
        stirAll(c);
        assertFalse(c.isSludge());
        // Marker at (-1.4,-1.4) unground; walk it out so the arc sweeps the patch at radius ~5.66
        AlchemyCauldron far = fresh(1);
        far.add(new AlchemyIngredient("e", List.of(new Vec3(5.66, 0, 0)), null), 1);
        stirAll(far);
        far.salt("rock_salt", 180);
        assertTrue(far.isSludge(), "a half turn from east sweeps through the south-west patch");
    }

    @Test
    void markerStopsAtTheMapEdge() {
        AlchemyCauldron c = fresh(1);
        c.add(new AlchemyIngredient("long", List.of(new Vec3(0, 15, 0)), null), 1);
        AlchemyCauldron.StirOutcome last = null;
        for (int i = 0; i < 30; i++) last = c.stir();
        assertEquals(AlchemyCauldron.StirOutcome.AT_EDGE, last);
        assertEquals(10, c.marker().flat().length(), 1e-9);
        c.ladle();
        assertEquals(9, c.marker().y(), 1e-9);
    }

    @Test
    void farNodesAnswerToPositionNotToTheirElement() {
        // Ian, 1 Dec 2026: any ingredients that bring the brew there make the same potion, element reagent or not.
        AlchemyIngredient toTensile = new AlchemyIngredient("plain",
                List.of(AlchemyProperty.VOLATILE.leg(5), AlchemyProperty.RESTORATIVE.leg(5)), null);
        AlchemyCauldron without = fresh(70);
        without.add(toTensile, 1);
        stirAll(without);
        heatFull(without);
        assertEquals("tensile", without.result().orElseThrow().effects().get(0).id());
        assertTrue(without.elements().isEmpty());

        AlchemyCauldron with = fresh(70);
        with.add(TENSIUM, 1);
        stirAll(with);
        heatFull(with);
        assertEquals("tensile", with.result().orElseThrow().effects().get(0).id());
        assertEquals(Set.of("tensium"), with.elements());
    }

    @Test
    void replayingTheStepsRebuildsTheSameBrew() {
        AlchemyCauldron c = fresh(45);
        c.add(NORTH5, 0.75);
        c.add(EAST5, 0.5);
        c.stir();
        c.stir();
        c.salt("sea_salt", 15);
        stirAll(c);
        c.ladle();
        c.heat();
        c.add(NORTH5, 1);
        stirAll(c);
        heatFull(c);
        AlchemyCauldron r = AlchemyCauldron.replay(WATER, CFG, c.brewer(),
                AlchemyStep.decodeAll(AlchemyStep.encodeAll(c.steps())), ALL::get);
        assertEquals(c.marker(), r.marker());
        assertEquals(c.landings(), r.landings());
        assertEquals(c.result(), r.result());
        assertEquals(c.steps(), r.steps());
    }

    @Test
    void stepsRoundTripThroughText() {
        List<AlchemyStep> steps = List.of(new AlchemyStep.Add("exile_core:sunwort", 0.75), new AlchemyStep.Stir(0.5),
                new AlchemyStep.Ladle(), new AlchemyStep.Salt("sea_salt", -15), new AlchemyStep.Heat());
        assertEquals(steps, AlchemyStep.decodeAll(AlchemyStep.encodeAll(steps)));
        assertEquals("add:exile_core:sunwort:0.75", steps.get(0).encode());
        assertThrows(IllegalArgumentException.class, () -> AlchemyStep.decode("pour"));
    }

    @Test
    void recipeCardRepeatsTheBrew() {
        AlchemyCauldron c = fresh(1);
        c.add(NORTH5, 1);
        c.add(NORTH5, 0);
        stirAll(c);
        c.ladle();
        c.ladle();
        heatFull(c);
        AlchemyRecipeCard card = AlchemyRecipeCard.of(c).orElseThrow();
        assertEquals(List.of("north_draught"), card.effectIds());
        assertEquals(Map.of("north5", 2), card.ingredients());
        AlchemyCauldron again = card.repeat(WATER, CFG, AlchemySkill.Brewer.of(1), ALL::get);
        assertEquals(c.result(), again.result());

        AlchemyMap other = new AlchemyMap("tincture", "tincture", 16, 16, List.of(), List.of(), List.of());
        assertThrows(IllegalArgumentException.class, () -> card.repeat(other, CFG, AlchemySkill.Brewer.of(1), ALL::get));
    }

    @Test
    void sludgeMakesNoRecipeCard() {
        AlchemyCauldron c = fresh(1);
        c.add(SOUTHWEST, 1);
        stirAll(c);
        assertTrue(AlchemyRecipeCard.of(c).isEmpty());
        assertTrue(AlchemyRecipeCard.of(fresh(1)).isEmpty());
    }

    @Test
    void steadyPaddleStirsInFinerSteps() {
        AlchemyCauldron c = new AlchemyCauldron(WATER, CFG, new AlchemySkill.Brewer(1, true, false));
        c.add(NORTH5, 1);
        c.stir();
        assertEquals(CFG.fineStirStep(), c.marker().y(), 1e-9);
    }

    @Test
    void aClayCauldronCutsTheMapToItsReach() {
        AlchemyMap clay = WATER.within(6);
        assertEquals("water", clay.id());
        assertEquals(6, clay.outerRadius(), 1e-9);
        assertTrue(clay.node("north_draught").isPresent());
        assertTrue(clay.node("north_far").isEmpty());
        assertEquals(1, clay.curdles().size());
        assertSame(WATER, WATER.within(10));

        AlchemyCauldron c = new AlchemyCauldron(clay, CFG, AlchemySkill.Brewer.of(1));
        c.add(NORTH5, 1);
        c.add(NORTH3, 1);
        stirAll(c);
        assertEquals(AlchemyCauldron.StirOutcome.AT_EDGE, c.stir());
        assertTrue(c.marker().near(new Vec3(0, 6, 0), 1e-9), "the marker stops at the clay rim, short of north_far");
    }
}
