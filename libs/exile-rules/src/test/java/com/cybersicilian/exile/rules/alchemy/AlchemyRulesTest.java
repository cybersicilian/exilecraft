package com.cybersicilian.exile.rules.alchemy;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.SkillRules;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AlchemyRulesTest {
    static final AlchemyConfig CFG = AlchemyConfig.DEFAULTS;

    @Test
    void vectorsRotateClockwiseAndHaveBearings() {
        assertTrue(new Vec2(0, 1).rotate(90).near(new Vec2(1, 0), 1e-12));
        assertTrue(new Vec2(1, 0).rotate(90).near(new Vec2(0, -1), 1e-12));
        assertEquals(0, new Vec2(0, 3).bearing(), 1e-9);
        assertEquals(90, new Vec2(3, 0).bearing(), 1e-9);
        assertEquals(270, new Vec2(-3, 0).bearing(), 1e-9);
        assertEquals(new Vec2(0, 1), AlchemyProperty.RESTORATIVE.heading());
        assertEquals(new Vec3(-2, 0, 0), AlchemyProperty.VOLATILE.leg(2));
        assertEquals(AlchemyProperty.TOXIC, AlchemyProperty.byId("Toxic").orElseThrow());
    }

    @Test
    void skillUnlocksFollowTheSkillsTab() {
        assertEquals(0, AlchemySkill.fogRingsCleared(0));
        assertEquals(1, AlchemySkill.fogRingsCleared(1));
        assertEquals(2, AlchemySkill.fogRingsCleared(20));
        assertEquals(3, AlchemySkill.fogRingsCleared(45));
        assertEquals(4, AlchemySkill.fogRingsCleared(70));
        assertFalse(AlchemySkill.previewsPath(9));
        assertTrue(AlchemySkill.previewsPath(10));
        assertEquals(1.0, AlchemySkill.Brewer.of(30).catchMultiplier(), 1e-9, "no step at 30; the flat bonus widens");
        assertEquals(1, AlchemySkill.finishingSlots(1, false));
        assertEquals(2, AlchemySkill.finishingSlots(45, false));
        assertEquals(3, AlchemySkill.finishingSlots(85, false));
        assertEquals(4, AlchemySkill.finishingSlots(90, true));
        assertEquals(0, AlchemySkill.gradeBonus(59));
        assertEquals(1, AlchemySkill.gradeBonus(60));
        assertFalse(AlchemySkill.canMasterwork(98));
        assertTrue(AlchemySkill.canMasterwork(99));
        assertEquals(3, AlchemySkill.tolerance(59));
        assertEquals(4, AlchemySkill.tolerance(60));
        assertFalse(AlchemySkill.canDrink(3, 1, false));
        assertTrue(AlchemySkill.canDrink(3, 1, true), "stabilised draughts don't count");
        assertTrue(AlchemySkill.canDrink(3, 60, false));
    }

    @Test
    void gradesByAccuracyWithBonusesCapped() {
        assertEquals(3, AlchemyPotency.baseGrade(0.9, CFG));
        assertEquals(2, AlchemyPotency.baseGrade(0.5, CFG));
        assertEquals(1, AlchemyPotency.baseGrade(0.1, CFG));
        assertEquals(4, AlchemyPotency.grade(0.9, 60, 0, CFG));
        assertEquals(5, AlchemyPotency.grade(0.9, 60, 1, CFG));
        assertEquals(5, AlchemyPotency.grade(1.0, 99, 3, CFG), "capped at the max grade");
        assertEquals(3, AlchemyPotency.regrade(2, 1, CFG));
    }

    @Test
    void potencyNumbers() {
        assertEquals(10, AlchemyPotency.magnitude(10, 1, 1, CFG), 1e-9);
        assertEquals(15, AlchemyPotency.magnitude(10, 3, 1, CFG), 1e-9);
        assertEquals(0, AlchemyPotency.amplifier(1, 1));
        assertEquals(2, AlchemyPotency.amplifier(3, 1));
        assertEquals(1, AlchemyPotency.amplifier(3, 0.75), "splash is weaker on each target");
        assertEquals(0, AlchemyPotency.amplifier(1, 0.25));
        assertEquals(4800, AlchemyPotency.durationTicks(240, 1, false, CFG));
        assertEquals(9600, AlchemyPotency.durationTicks(240, 1, true, CFG), "masterwork doubles duration");
        assertEquals(1, AlchemyPotency.charges(1, -1), "a flask keeps one charge");
        assertEquals(40, AlchemyPotency.hits(20, 1, 2, CFG));
        assertEquals(30, AlchemyPotency.hits(20, 3, 1, CFG));
    }

    @Test
    void finishesFoldInOrder() {
        AlchemyFinish.Stats none = AlchemyFinish.stats(List.of(), false);
        assertEquals(AlchemyFinish.Stats.NONE, none);
        AlchemyFinish.Stats s = AlchemyFinish.stats(List.of(AlchemyFinish.SEALED, AlchemyFinish.CONCENTRATED), false);
        assertEquals(0.75, s.durationMult(), 1e-9);
        assertEquals(0.9, s.strengthMult(), 1e-9);
        assertEquals(1, s.gradeDelta());
        assertEquals(0.75, AlchemyFinish.stats(List.of(AlchemyFinish.SPLASH), false).strengthMult(), 1e-9);
        assertEquals(1.0, AlchemyFinish.stats(List.of(AlchemyFinish.SPLASH), true).strengthMult(), 1e-9, "Volatile Mastery");
        assertEquals(1.0, AlchemyFinish.stats(List.of(AlchemyFinish.LINGERING), true).strengthMult(), 1e-9, "Volatile Mastery");
        AlchemyFinish.Stats linger = AlchemyFinish.stats(List.of(AlchemyFinish.LINGERING, AlchemyFinish.RESONANT), false);
        assertTrue(linger.thrown());
        assertTrue(linger.lingering());
        assertEquals(30, linger.cloudSeconds(), 1e-9);
        assertEquals(2, linger.radiusMult(), 1e-9);
        AlchemyFinish.Stats stab = AlchemyFinish.stats(List.of(AlchemyFinish.STABILISED), false);
        assertFalse(stab.countsTolerance());
        assertEquals(2.0 / 3.0, stab.durationMult(), 1e-9);
        AlchemyFinish.Stats flask = AlchemyFinish.stats(List.of(AlchemyFinish.QUICK, AlchemyFinish.DEEP), false);
        assertTrue(flask.instant());
        assertEquals(0, flask.chargeDelta());
        assertEquals(1.5, flask.drinkTimeMult(), 1e-9);
        assertEquals(2, AlchemyFinish.stats(List.of(AlchemyFinish.TACKY), false).hitsMult(), 1e-9);
    }

    @Test
    void finishChecks() {
        List<AlchemyFinish> none = List.of();
        assertEquals(AlchemyFinish.Check.OK, AlchemyFinish.canAdd(none, AlchemyFinish.SEALED, BrewKind.FLASK, false, 1));
        assertEquals(AlchemyFinish.Check.NO_SLOT,
                AlchemyFinish.canAdd(List.of(AlchemyFinish.SEALED), AlchemyFinish.CONCENTRATED, BrewKind.DRAUGHT, false, 1));
        assertEquals(AlchemyFinish.Check.DUPLICATE,
                AlchemyFinish.canAdd(List.of(AlchemyFinish.SEALED), AlchemyFinish.SEALED, BrewKind.DRAUGHT, false, 3));
        assertEquals(AlchemyFinish.Check.WRONG_KIND, AlchemyFinish.canAdd(none, AlchemyFinish.QUICK, BrewKind.DRAUGHT, false, 3));
        assertEquals(AlchemyFinish.Check.WRONG_KIND, AlchemyFinish.canAdd(none, AlchemyFinish.TACKY, BrewKind.FLASK, false, 3));
        assertEquals(AlchemyFinish.Check.WRONG_KIND, AlchemyFinish.canAdd(none, AlchemyFinish.SPLASH, BrewKind.COATING, false, 3));
        assertEquals(AlchemyFinish.Check.NOT_THROWN, AlchemyFinish.canAdd(none, AlchemyFinish.RESONANT, BrewKind.DRAUGHT, false, 3));
        assertEquals(AlchemyFinish.Check.ALREADY_THROWN,
                AlchemyFinish.canAdd(List.of(AlchemyFinish.SPLASH), AlchemyFinish.LINGERING, BrewKind.DRAUGHT, false, 3));
        assertEquals(AlchemyFinish.Check.OK,
                AlchemyFinish.canAdd(List.of(AlchemyFinish.SPLASH), AlchemyFinish.RESONANT, BrewKind.DRAUGHT, false, 3));
        assertEquals(AlchemyFinish.Check.SLUDGE, AlchemyFinish.canAdd(none, AlchemyFinish.SEALED, BrewKind.DRAUGHT, true, 3));
        assertEquals(AlchemyFinish.SEALED, AlchemyFinish.byId("sealed").orElseThrow());
    }

    @Test
    void giltSharesADraughtAndHalvesItsDose() {
        AlchemyFinish.Stats gilded = AlchemyFinish.stats(List.of(AlchemyFinish.GILDED), false);
        assertTrue(gilded.shared());
        assertEquals(AlchemyFinish.SHARED_DURATION, gilded.durationMult(), 1e-9);
        assertTrue(gilded.countsTolerance());
        assertEquals(false, AlchemyFinish.Stats.NONE.shared());
        assertEquals(AlchemyFinish.Check.OK, AlchemyFinish.canAdd(List.of(), AlchemyFinish.GILDED, BrewKind.DRAUGHT, false, 3));
        assertEquals(AlchemyFinish.Check.WRONG_KIND, AlchemyFinish.canAdd(List.of(), AlchemyFinish.GILDED, BrewKind.FLASK, false, 3));
        assertEquals(AlchemyFinish.Check.SHARED,
                AlchemyFinish.canAdd(List.of(AlchemyFinish.SPLASH), AlchemyFinish.GILDED, BrewKind.DRAUGHT, false, 3));
        assertEquals(AlchemyFinish.Check.SHARED,
                AlchemyFinish.canAdd(List.of(AlchemyFinish.GILDED), AlchemyFinish.LINGERING, BrewKind.DRAUGHT, false, 3));
        assertEquals(AlchemyFinish.Check.OK,
                AlchemyFinish.canAdd(List.of(AlchemyFinish.GILDED), AlchemyFinish.SEALED, BrewKind.DRAUGHT, false, 3));
    }

    static final AlchemyMap RES = new AlchemyMap("resonant", "resonant", 16, 24,
            List.of(new AlchemyMap.Node("tensile", BrewKind.DRAUGHT, new Vec2(0, 20), 1, "tensium", 30)),
            List.of(),
            List.of(new AlchemyMap.FarRegion("tensium", 330, 30), new AlchemyMap.FarRegion("pyrrhium", 30, 90)));

    @Test
    void fogClearsInRingsAndFarRegionsByReagent() {
        assertEquals(1, AlchemyFog.ringOf(RES, new Vec2(0, 1)));
        assertEquals(2, AlchemyFog.ringOf(RES, new Vec2(0, 5)));
        assertEquals(4, AlchemyFog.ringOf(RES, new Vec2(0, 16)));
        assertEquals(0, AlchemyFog.ringOf(RES, new Vec2(0, 20)));
        assertTrue(AlchemyFog.visible(RES, new Vec2(0, 1), 1, Set.of()));
        assertFalse(AlchemyFog.visible(RES, new Vec2(0, 5), 1, Set.of()));
        assertTrue(AlchemyFog.visible(RES, new Vec2(0, 5), 20, Set.of()));
        assertFalse(AlchemyFog.visible(RES, new Vec2(0, 0.5), 0, Set.of()), "level 0 sees nothing");
        assertFalse(AlchemyFog.visible(RES, new Vec2(0, 20), 99, Set.of()), "levels never clear far regions");
        assertTrue(AlchemyFog.visible(RES, new Vec2(0, 20), 1, Set.of("tensium")));
        assertTrue(AlchemyFog.visible(RES, new Vec2(-1, 20), 1, Set.of("tensium")), "the sector wraps through north");
        assertFalse(AlchemyFog.visible(RES, new Vec2(15, 15), 1, Set.of("tensium")));
        assertEquals(8, AlchemyFog.clearRadius(RES, 20), 1e-9);
    }

    @Test
    void xpFullForANewBrewALittleForACardNoneForMachines() {
        AlchemyBrew brew = new AlchemyBrew("resonant", BrewKind.DRAUGHT,
                List.of(new AlchemyBrew.Effect("tensile", 2, 0.5)), false, false);
        assertEquals(30 * SkillRules.FIRST_MULTIPLIER, AlchemyXp.brew(brew, RES, Set.of(), AlchemyXp.Source.HAND, CFG), 1e-9);
        assertEquals(30, AlchemyXp.brew(brew, RES, Set.of("tensile"), AlchemyXp.Source.HAND, CFG), 1e-9);
        assertEquals(30 * CFG.recipeCardShare(), AlchemyXp.brew(brew, RES, Set.of(), AlchemyXp.Source.RECIPE_CARD, CFG), 1e-9,
                "a card never pays the first-time bonus");
        assertEquals(0, AlchemyXp.brew(brew, RES, Set.of(), AlchemyXp.Source.MACHINE, CFG));
        AlchemyBrew sludge = AlchemyBrew.sludge("resonant");
        assertEquals(CFG.sludgeXp(), AlchemyXp.brew(sludge, RES, Set.of(), AlchemyXp.Source.HAND, CFG), 1e-9);
        assertEquals(CFG.finishXp(), AlchemyXp.finish(CFG), 1e-9);
    }

    @Test
    void curdleIntersectionFindsTheEntryPoint() {
        AlchemyMap.Curdle c = new AlchemyMap.Curdle(new Vec2(5, 0), 1);
        assertEquals(0.4, c.firstHit(new Vec3(0, 0, 0), new Vec3(10, 0, 0)), 1e-9);
        assertEquals(-1, c.firstHit(new Vec3(0, 0, 0), new Vec3(3, 0, 0)), 1e-9);
        assertEquals(-1, c.firstHit(new Vec3(0, 1, 0), new Vec3(10, 1, 0)), 1e-9, "grazing the rim is safe");
        assertEquals(0, c.firstHit(new Vec3(5, 0, 0), new Vec3(10, 0, 0)), 1e-9);
    }

    @Test
    void mapsRejectBadData() {
        assertThrows(IllegalArgumentException.class, () -> new AlchemyMap("x", "water", 10, 5, List.of(), List.of(), List.of()));
        AlchemyMap.Node n = new AlchemyMap.Node("a", BrewKind.FLASK, Vec2.ZERO, 1, null, 1);
        assertThrows(IllegalArgumentException.class, () -> new AlchemyMap("x", "water", 10, 10, List.of(n, n), List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new AlchemyMap.Node("a", BrewKind.FLASK, Vec2.ZERO, 0, null, 1));
        assertThrows(IllegalArgumentException.class, () -> new AlchemyIngredient("i", List.of(), null));
    }
}
