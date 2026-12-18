package com.cybersicilian.exile.rules.gadget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GadgetTest {
    private static final V UP = new V(0, 1, 0);

    @Test
    void noTwoPiecesOfAFamilyShareAVerbOrAnId() {
        Set<Object> seen = new HashSet<>();
        for (Wings.Wing w : Wings.ALL) assertTrue(seen.add(w.verb()) && seen.add(w.id()), w.id());
        for (Jetpacks.Pack p : Jetpacks.ALL) assertTrue(seen.add(p.verb()) && seen.add(p.id()), p.id());
        for (Hooks.Hook h : Hooks.ALL) assertTrue(seen.add(h.verb()) && seen.add(h.id()), h.id());
        assertEquals(Wings.Verb.values().length, Wings.ALL.size());
        assertEquals(Jetpacks.Verb.values().length, Jetpacks.ALL.size());
        assertEquals(Hooks.Verb.values().length, Hooks.ALL.size());
    }

    @Test
    void aClimbGathersToTheWingsSpeedAndNoFurther() {
        Wings.Wing w = Wings.byId("waxwing_pinions");
        V v = new V(0.1, -0.5, 0);
        for (int i = 0; i < 60; i++) v = Wings.step(w, Wings.Mode.CLIMB, v, UP);
        assertEquals(w.climb(), v.y(), 1e-3);
        assertEquals(0.1, v.x(), 1e-9);
    }

    @Test
    void aGlideCapsTheFallAndLeavesARiseAlone() {
        Wings.Wing w = Wings.byId("waxwing_pinions");
        assertEquals(-Wings.GLIDE_FALL, Wings.step(w, Wings.Mode.GLIDE, new V(0, -2, 0), UP).y(), 1e-9);
        assertEquals(0.3, Wings.step(w, Wings.Mode.GLIDE, new V(0, 0.3, 0), UP).y(), 1e-9);
    }

    @Test
    void dragonflyWingsDriveAlongTheLook() {
        Wings.Wing w = Wings.byId("dragonfly_wings");
        V look = new V(1, 0, 0);
        V v = V.ZERO;
        for (int i = 0; i < 60; i++) v = Wings.step(w, Wings.Mode.CLIMB, v, look);
        assertEquals(w.climb() * 1.5, v.x(), 1e-3);
        assertEquals(0, v.y(), 1e-3);
    }

    @Test
    void theVerbsChangeWhatABeatCosts() {
        Wings.Wing plain = Wings.byId("waxwing_pinions"), moth = Wings.byId("duskmoth_wings"),
                petrel = Wings.byId("petrel_wings"), aurora = Wings.byId("aurora_wings"), bat = Wings.byId("cavebat_wings");
        assertEquals(plain.cost() / 20f, Wings.tickCost(plain, Wings.Mode.CLIMB, 0, true), 1e-6);
        assertEquals(moth.cost() / 40f, Wings.tickCost(moth, Wings.Mode.CLIMB, 3, false), 1e-6);
        assertEquals(moth.cost() / 20f, Wings.tickCost(moth, Wings.Mode.CLIMB, 12, false), 1e-6);
        assertEquals(0f, Wings.tickCost(petrel, Wings.Mode.CLIMB, 12, true));
        assertTrue(Wings.tickCost(petrel, Wings.Mode.CLIMB, 12, false) > 0);
        assertEquals(0f, Wings.tickCost(aurora, Wings.Mode.GLIDE, 12, false));
        assertTrue(Wings.tickCost(plain, Wings.Mode.GLIDE, 12, false) > 0);
        assertTrue(Wings.allows(bat, Wings.Mode.HOVER));
        assertFalse(Wings.allows(plain, Wings.Mode.HOVER));
    }

    @Test
    void aPackRefuelsToItsTankAndNoFurther() {
        Jetpacks.Pack p = Jetpacks.byId("kettle_pack");
        assertEquals(p.burn(), Jetpacks.refuel(p, 0, 1));
        assertEquals(p.tank(), Jetpacks.refuel(p, p.tank() - 1, 3));
        assertEquals(p.tank() / p.burn(), Jetpacks.room(p, 0));
        assertEquals(0, Jetpacks.room(p, p.tank()));
        assertEquals(13, Jetpacks.bar(p, p.tank(), 13));
    }

    @Test
    void aBlastThrowsUpAndTheArcPackFliesTheLook() {
        Jetpacks.Pack powder = Jetpacks.byId("powder_harness"), arc = Jetpacks.byId("arc_pack");
        V after = Jetpacks.burst(powder, new V(0.2, -1.5, 0));
        assertEquals(powder.thrust(), after.y(), 1e-9);
        assertEquals(0.2, after.x(), 1e-9);
        V v = V.ZERO;
        for (int i = 0; i < 80; i++) v = Jetpacks.step(arc, v, new V(0, 0, 1));
        assertEquals(arc.thrust(), v.z(), 1e-3);
    }

    @Test
    void theGrapnelDrawsInThenHangsAndJumpLetsGo() {
        Hooks.Hook h = Hooks.byId("hemp_grapnel");
        V anchor = new V(0, 10, 0);
        Hooks.Step far = Hooks.step(h, V.ZERO, new V(0, -0.5, 0), anchor, 10, 12, false, false);
        assertEquals(h.speed(), far.velocity().y(), 1e-9);
        assertFalse(far.release());
        Hooks.Step near = Hooks.step(h, new V(0, 9, 0), new V(0, 0.5, 0), anchor, 1, 12, false, false);
        assertEquals(0, near.velocity().length(), 1e-9);
        assertTrue(Hooks.step(h, new V(0, 9, 0), V.ZERO, anchor, 1, 12, true, false).release());
    }

    @Test
    void theSilkLineIsSlackInsideItsLengthAndTautPastIt() {
        Hooks.Hook h = Hooks.byId("silk_line");
        V anchor = new V(0, 10, 0);
        V falling = new V(0.3, -0.6, 0);
        assertEquals(falling, Hooks.step(h, new V(0, 5, 0), falling, anchor, 8, 16, false, false).velocity());
        Hooks.Step taut = Hooks.step(h, new V(0, 1.5, 0), falling, anchor, 8, 16, false, false);
        assertTrue(taut.velocity().y() > 0, "the line stops the fall and draws back");
        assertEquals(0.3, taut.velocity().x(), 1e-9);
        assertEquals(8, taut.length(), 1e-9);
    }

    @Test
    void theWinchWindsInAndPaysOutWithinItsLine() {
        Hooks.Hook h = Hooks.byId("reel_winch");
        V anchor = new V(0, 10, 0);
        assertEquals(8 - h.speed(), Hooks.step(h, new V(0, 2, 0), V.ZERO, anchor, 8, 24, true, false).length(), 1e-9);
        assertEquals(8 + h.speed(), Hooks.step(h, new V(0, 2, 0), V.ZERO, anchor, 8, 24, false, true).length(), 1e-9);
        assertEquals(24, Hooks.step(h, new V(0, 2, 0), V.ZERO, anchor, 24, 24, false, true).length(), 1e-9);
        assertEquals(Hooks.MIN_LINE, Hooks.step(h, new V(0, 9, 0), V.ZERO, anchor, Hooks.MIN_LINE, 24, true, false).length(), 1e-9);
        assertFalse(Hooks.step(h, new V(0, 2, 0), V.ZERO, anchor, 8, 24, true, false).release());
    }

    @Test
    void theSlingLetsGoNearThePointWithItsSpeedKept() {
        Hooks.Hook h = Hooks.byId("sinew_sling");
        V anchor = new V(10, 0, 0);
        V pos = V.ZERO, v = V.ZERO;
        Hooks.Step s = null;
        for (int i = 0; i < 100; i++) {
            s = Hooks.step(h, pos, v, anchor, 10, 18, false, false);
            v = s.velocity();
            if (s.release()) break;
            pos = pos.add(v);
        }
        assertNotNull(s);
        assertTrue(s.release(), "it lets go by the point");
        assertTrue(v.x() > 0.8, "and the wearer is still moving fast: " + v.x());
    }

    @Test
    void aLineBreaksFarPastItsReach() {
        Hooks.Hook h = Hooks.byId("silk_line");
        assertTrue(Hooks.step(h, V.ZERO, V.ZERO, new V(0, 30, 0), 16, 16, false, false).release());
    }

    @Test
    void aBarbedHookBringsSmallCreaturesAndGoesToLargeOnes() {
        assertTrue(Hooks.comes(0.4, 0.7, 0.6, 1.8));
        assertFalse(Hooks.comes(1.4, 1.4, 0.6, 1.8));
    }
}
