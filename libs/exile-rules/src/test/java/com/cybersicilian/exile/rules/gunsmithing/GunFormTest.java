package com.cybersicilian.exile.rules.gunsmithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.gunsmithing.GunForm.Change;
import com.cybersicilian.exile.rules.gunsmithing.GunForm.Effect;
import com.cybersicilian.exile.rules.gunsmithing.GunForm.Op;
import com.cybersicilian.exile.rules.gunsmithing.GunForm.Rarity;
import com.cybersicilian.exile.rules.gunsmithing.GunForm.Shot;
import com.cybersicilian.exile.rules.gunsmithing.GunForm.Stat;
import com.cybersicilian.exile.rules.gunsmithing.GunForm.When;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GunFormTest {
    private static Shot shot(boolean sneaking, boolean sprinting, boolean airborne, double health, int sinceShot,
                             int lately, int sinceKill, int left) {
        return new Shot(sneaking, sprinting, airborne, health, sinceShot, lately, sinceKill, left);
    }

    @Test
    void idleHoldsOnlyAlways() {
        for (When w : When.values()) {
            assertEquals(w == When.ALWAYS, w.holds(Shot.IDLE), w.id());
        }
    }

    @Test
    void eachConditionHoldsOnItsOwnCue() {
        assertTrue(When.BRACED.holds(shot(true, false, false, 1, 0, 0, 999, 9)));
        assertTrue(When.RUNNING.holds(shot(false, true, false, 1, 0, 0, 999, 9)));
        assertTrue(When.AIRBORNE.holds(shot(false, false, true, 1, 0, 0, 999, 9)));
        assertTrue(When.HURT.holds(shot(false, false, false, 0.5, 0, 0, 999, 9)));
        assertFalse(When.HURT.holds(shot(false, false, false, 0.51, 0, 0, 999, 9)));
        assertTrue(When.SUSTAINED.holds(shot(false, false, false, 1, 2, 4, 999, 9)));
        assertFalse(When.SUSTAINED.holds(shot(false, false, false, 1, 2, 3, 999, 9)));
        assertTrue(When.PATIENT.holds(shot(false, false, false, 1, 30, 0, 999, 9)));
        assertTrue(When.BLOODED.holds(shot(false, false, false, 1, 0, 0, 100, 9)));
        assertFalse(When.BLOODED.holds(shot(false, false, false, 1, 0, 0, 101, 9)));
        assertTrue(When.LAST_ROUND.holds(shot(false, false, false, 1, 0, 0, 999, 1)));
    }

    @Test
    void beyondIdleIsOnlyWhatTheShotAddsOverTheBuild() {
        List<Effect> kickwell = List.of(
                new Effect(When.ALWAYS, Stat.DAMAGE, Op.MULTIPLY, 1.25),
                new Effect(When.ALWAYS, Stat.SPREAD, Op.MULTIPLY, 1.4),
                new Effect(When.AIRBORNE, Stat.DAMAGE, Op.MULTIPLY, 1.6),
                new Effect(When.AIRBORNE, Stat.PROJECTILES, Op.ADD, 1));
        assertTrue(GunForm.beyondIdle(kickwell, Shot.IDLE).isEmpty());
        Map<Stat, Change> air = GunForm.beyondIdle(kickwell, shot(false, false, true, 1, 0, 0, 999, 9));
        assertEquals(1.6, air.get(Stat.DAMAGE).multiply(), 1e-9);
        assertEquals(0.0, air.get(Stat.DAMAGE).add(), 1e-9);
        assertEquals(1.0, air.get(Stat.PROJECTILES).add(), 1e-9);
        assertFalse(air.containsKey(Stat.SPREAD));
    }

    @Test
    void effectsThatHoldCombineMultipliersAndAdds() {
        List<Effect> effects = List.of(
                new Effect(When.ALWAYS, Stat.DAMAGE, Op.MULTIPLY, 1.5),
                new Effect(When.ALWAYS, Stat.DAMAGE, Op.MULTIPLY, 2.0),
                new Effect(When.ALWAYS, Stat.RICOCHET, Op.ADD, 1),
                new Effect(When.AIRBORNE, Stat.DAMAGE, Op.MULTIPLY, 10));
        Map<Stat, Change> c = GunForm.changes(effects, Shot.IDLE);
        assertEquals(3.0, c.get(Stat.DAMAGE).multiply(), 1e-9);
        assertEquals(1.0, c.get(Stat.RICOCHET).add(), 1e-9);
        assertEquals(31.0, c.get(Stat.DAMAGE).apply(10) + 1, 1e-9);
        assertFalse(c.containsKey(Stat.SPREAD));
    }

    @Test
    void multipliersAreClamped() {
        List<Effect> effects = List.of(new Effect(When.ALWAYS, Stat.SPREAD, Op.MULTIPLY, 0.1),
                new Effect(When.ALWAYS, Stat.DAMAGE, Op.MULTIPLY, 9));
        Map<Stat, Change> c = GunForm.changes(effects, Shot.IDLE);
        assertEquals(GunForm.MIN_MULTIPLY, c.get(Stat.SPREAD).multiply(), 1e-9);
        assertEquals(GunForm.MAX_MULTIPLY, c.get(Stat.DAMAGE).multiply(), 1e-9);
    }

    @Test
    void foldTakesOnlyMultipliersOfTheScaleStats() {
        Map<Stat, Change> c = GunForm.changes(List.of(new Effect(When.ALWAYS, Stat.FIRE_RATE, Op.MULTIPLY, 1.5),
                new Effect(When.ALWAYS, Stat.RICOCHET, Op.ADD, 2)), Shot.IDLE);
        GunStats.Scale s = GunForm.fold(GunStats.Scale.NONE, c);
        assertEquals(1.5, s.fireRate(), 1e-9);
        assertEquals(1.0, s.damage(), 1e-9);
    }

    @Test
    void rarityFollowsGradeAndRelicWins() {
        assertEquals(Rarity.WORN, Rarity.of(0, false));
        assertEquals(Rarity.MASTERWORK, Rarity.of(4, false));
        assertEquals(Rarity.RELIC, Rarity.of(0, true));
    }

    @Test
    void idsRoundTrip() {
        for (Stat s : Stat.values()) {
            assertEquals(s, Stat.byId(s.id()).orElseThrow());
        }
        for (When w : When.values()) {
            assertEquals(w, When.byId(w.id()).orElseThrow());
        }
    }
}
