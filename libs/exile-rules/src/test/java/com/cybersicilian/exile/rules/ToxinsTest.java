package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.GrowRoom.Test;
import com.cybersicilian.exile.rules.Toxins.Load;
import com.cybersicilian.exile.rules.Toxins.Spec;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

class ToxinsTest {
    static final Spec SPEC = Spec.DEFAULT;

    @org.junit.jupiter.api.Test
    void atOrUnderTheTaintLineNothingIsStamped() {
        assertEquals(Load.NONE, Toxins.harvest(0, false, SPEC));
        assertEquals(Load.NONE, Toxins.harvest(0.25, false, SPEC), "the line itself is clean");
        assertFalse(Toxins.tainted(0.25, SPEC));
        assertTrue(Toxins.tainted(0.2501, SPEC));
    }

    @org.junit.jupiter.api.Test
    void pastTheLineTheLoadFollowsThePressureRoundedUp() {
        Load justPast = Toxins.harvest(0.26, false, SPEC);
        assertEquals(new Load(2, 2), justPast, "ceil(6 * 0.26) and ceil(4 * 0.26): a stamped harvest carries some of each");
        assertEquals(new Load(3, 2), Toxins.harvest(0.5, false, SPEC));
        assertEquals(new Load(6, 4), Toxins.harvest(1.0, false, SPEC));
        assertEquals(new Load(6, 4), Toxins.harvest(7.0, false, SPEC), "pressure past 1 is full");
    }

    @org.junit.jupiter.api.Test
    void theLoadNeverFallsAsTheAirWorsens() {
        int last = 0;
        for (double p = 0; p <= 1.0001; p += 0.01) {
            int total = Toxins.harvest(p, false, SPEC).total();
            assertTrue(total >= last, "at pressure " + p);
            last = total;
        }
    }

    @org.junit.jupiter.api.Test
    void aCleanGreenhouseGrowsCleanAndAtFullSpeed() {
        assertEquals(Load.NONE, Toxins.harvest(1.0, true, SPEC));
        assertEquals(1.0, Toxins.growth(0.25, true));
        assertEquals(0.25, Toxins.growth(0.25, false));
        assertEquals(0.0, Toxins.growth(-1, false), "growth is clamped");
    }

    @org.junit.jupiter.api.Test
    void loadsAddUpAndMergeToTheWorse() {
        Load a = new Load(3, 1), b = new Load(1, 2);
        assertEquals(new Load(4, 3), a.plus(b));
        assertEquals(new Load(3, 2), Load.worse(a, b));
        assertTrue(Load.NONE.clean());
        assertFalse(a.clean());
        assertEquals(4, a.total());
        assertEquals(Load.NONE, new Load(-2, -5), "negative amounts clamp to none");
    }

    @org.junit.jupiter.api.Test
    void aBatchPoolsIntoItsSlotRoundedUp() {
        assertEquals(new Load(2, 1), Load.pooled(Load.NONE, 0, new Load(2, 1), 1), "the first batch carries its own");
        assertEquals(new Load(2, 1), Load.pooled(new Load(4, 2), 1, Load.NONE, 1), "a clean batch halves a tainted meal");
        assertEquals(new Load(1, 1), Load.pooled(Load.NONE, 9, new Load(1, 1), 1), "rounded up: metal never washes out");
        Load a = new Load(6, 0), b = new Load(0, 3);
        Load p = Load.pooled(a, 2, b, 1);
        assertEquals(new Load(4, 1), p);
        assertEquals(Load.worse(p, Load.worse(a, b)), Load.worse(a, b), "never worse than the worse of the two");
    }

    @org.junit.jupiter.api.Test
    void badSpecsAreClamped() {
        Spec odd = new Spec(3, -1, -1);
        assertEquals(1.0, odd.taintLine());
        assertEquals(Load.NONE, Toxins.harvest(5, false, odd), "nothing is past a line of 1");
        assertEquals(Load.NONE, Toxins.harvest(0.9, false, new Spec(0.1, 0, 0)), "zero amounts stamp nothing");
    }

    @org.junit.jupiter.api.Test
    void cleanAirIsTheCleanRoomsSealedAndFiltered() {
        assertEquals(Set.of(Test.SEALED, Test.FILTERED), GrowRoom.CLEAN_AIR);
        // A closed glass room with one door: sealed. 64 open blocks need one filter.
        RoomSummary noFan = GrowRoomTest.room(true, 32, 0, 1, Map.of("glass", 60));
        assertEquals(Optional.of(Test.FILTERED),
                GrowRoom.judge(noFan, GrowRoom.CLEAN_AIR, GrowRoom.Spec.DEFAULT, GrowRoomTest.CLEAN).failed());
        RoomSummary threeDoors = GrowRoomTest.room(true, 32, 0, 3, Map.of("glass", 60));
        assertEquals(Optional.of(Test.SEALED),
                GrowRoom.judge(threeDoors, GrowRoom.CLEAN_AIR, GrowRoom.Spec.DEFAULT, GrowRoomTest.CLEAN).failed());
        RoomSummary clean = GrowRoomTest.room(true, 32, 0, 2, Map.of("glass", 60, "encased_fan", 1));
        assertTrue(GrowRoom.judge(clean, GrowRoom.CLEAN_AIR, GrowRoom.Spec.DEFAULT, GrowRoomTest.CLEAN).passes(),
                "sealed and filtered; no lamps needed under the sun");
        assertFalse(GrowRoom.judge(null, GrowRoom.CLEAN_AIR, GrowRoom.Spec.DEFAULT, GrowRoomTest.CLEAN).passes(),
                "an open field is no greenhouse");
    }

    @org.junit.jupiter.api.Test
    void aDishCarriesItsIngredientsLoadSharedOverWhatItMakes() {
        Toxins.Load potato = new Toxins.Load(3, 2);
        java.util.List<Toxins.Load> in = java.util.List.of(potato, potato, Toxins.Load.NONE);
        org.junit.jupiter.api.Assertions.assertEquals(new Toxins.Load(6, 4), Toxins.Load.dish(in, 1));
        org.junit.jupiter.api.Assertions.assertEquals(new Toxins.Load(2, 2), Toxins.Load.dish(in, 3), "rounded up");
        org.junit.jupiter.api.Assertions.assertTrue(Toxins.Load.dish(java.util.List.of(Toxins.Load.NONE), 2).clean());
    }

    @org.junit.jupiter.api.Test
    void theLoadFollowsTheChunksOwnMetals() {
        Toxins.Spec spec = Toxins.Spec.DEFAULT;
        org.junit.jupiter.api.Assertions.assertEquals(new Toxins.Load(6, 0), Toxins.harvest(1.0, false, spec, 0.2, 0),
                "a chunk polluted only by a mercury source stamps mercury and no arsenic (#2469)");
        org.junit.jupiter.api.Assertions.assertEquals(Toxins.Load.NONE, Toxins.harvest(1.0, false, spec, 0, 0),
                "wood smoke carries no metal");
        org.junit.jupiter.api.Assertions.assertEquals(new Toxins.Load(2, 1), Toxins.harvest(0.5, false, spec, 0.025, 0.01),
                "half pressure, half the full share of mercury: 6 x 0.5 x 0.5 = 1.5, rounded up; arsenic 4 x 0.5 x 0.2 = 0.4");
        org.junit.jupiter.api.Assertions.assertEquals(Toxins.Load.NONE, Toxins.harvest(1.0, true, spec, 0.5, 0.5), "grown clean");
        org.junit.jupiter.api.Assertions.assertEquals(Toxins.Load.NONE, Toxins.harvest(0.2, false, spec, 0.5, 0.5), "under the taint line");
        org.junit.jupiter.api.Assertions.assertEquals(Toxins.Spec.METAL_SHARE_AT_FULL, new Toxins.Spec(0.25, 6, 4, -1).metalShareAtFull(),
                "a share of 0 or less takes the draft");
    }

    @org.junit.jupiter.api.Test
    void aBodySickensAtItsLineAndClearsSlowly() {
        Toxins.Body body = Toxins.Body.DEFAULT;
        Load held = Load.NONE;
        for (int meal = 0; meal < 4; meal++) held = held.plus(Toxins.harvest(0.26, false, SPEC));
        assertFalse(body.sickens(held), "four meals just past the line: 16 units");
        held = held.plus(Toxins.harvest(0.26, false, SPEC));
        assertTrue(body.sickens(held), "the fifth: 20");
        assertEquals(new Load(9, 9), held.less(1));
        assertEquals(Load.NONE, new Load(1, 0).less(3), "never below none");
    }
}
