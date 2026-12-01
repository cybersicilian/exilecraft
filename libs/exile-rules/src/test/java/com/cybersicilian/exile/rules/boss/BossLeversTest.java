package com.cybersicilian.exile.rules.boss;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.boss.ThermalShock.Event;
import com.cybersicilian.exile.rules.boss.ThermalShock.State;
import org.junit.jupiter.api.Test;

/** #1130: each boss lever is a condition any system can meet; these are the rules behind the three built ones. */
class BossLeversTest {
    private static ThermalShock heatedTo(int heat) {
        ThermalShock t = new ThermalShock();
        t.load(heat, State.WORKING.ordinal(), 0);
        return t;
    }

    @Test
    void coldAtWhiteHeatQuenchesThenBrittle() {
        ThermalShock t = heatedTo(ThermalShock.WHITE_HOT - ThermalShock.POUR_HEAT);
        assertEquals(Event.WHITE_HOT, t.pour(ThermalShock.POUR_HEAT));
        assertTrue(t.whiteHot());
        assertEquals(ThermalShock.WHITE_HOT_TAKEN, t.damageTaken(), 1e-9);
        assertEquals(Event.QUENCHED, t.douse());
        assertEquals(0, t.heat());
        assertTrue(t.stands(), "staggered");
        assertFalse(t.canPour());
        for (int i = 1; i < ThermalShock.STAGGER_TICKS; i++) {
            assertEquals(Event.NONE, t.tick(1));
        }
        assertEquals(Event.BRITTLE, t.tick(1));
        assertEquals(ThermalShock.BRITTLE_TAKEN, t.damageTaken(), 1e-9);
        assertEquals(Event.NONE, t.douse(), "cold on brittle iron does nothing more");
        for (int i = 1; i < ThermalShock.BRITTLE_TICKS; i++) {
            t.tick(1);
        }
        assertEquals(Event.COOLED, t.tick(1));
        assertEquals(State.WORKING, t.state());
    }

    @Test
    void quenchNeedsTheGlowColdBelowOnlySteams() {
        ThermalShock hot = heatedTo(ThermalShock.QUENCH_AT);
        assertTrue(hot.quenchable());
        assertEquals(Event.QUENCHED, hot.douse());

        ThermalShock warm = heatedTo(50);
        assertFalse(warm.quenchable());
        assertEquals(Event.STEAMED, warm.douse());
        assertEquals(50 - ThermalShock.STEAM_COOL, warm.heat());
        assertEquals(Event.NONE, warm.douse(), "a running pipe counts once per cooldown");
        for (int i = 0; i < ThermalShock.DOUSE_COOLDOWN; i++) {
            warm.tick(1);
        }
        assertEquals(Event.STEAMED, warm.douse());
    }

    @Test
    void whiteHeatLeftAloneBlowsOutAndAQuenchCancelsIt() {
        ThermalShock t = heatedTo(ThermalShock.WHITE_HOT - 1);
        for (int i = 0; i < 20; i++) {
            t.tick(1);
        }
        assertEquals(State.WHITE_HOT, t.state());
        Event e = Event.NONE;
        for (int i = 0; i < ThermalShock.WHITE_HOT_TICKS && e == Event.NONE; i++) {
            e = t.tick(1);
        }
        assertEquals(Event.BLOWOUT_TELL, e);
        assertTrue(t.stands() && t.whiteHot(), "planted, still glowing");

        ThermalShock saved = heatedTo(0);
        saved.load(ThermalShock.WHITE_HOT, State.BLOWING.ordinal(), 10);
        assertEquals(Event.QUENCHED, saved.douse(), "cold during the tell cancels the blowout");

        for (int i = 1; i < ThermalShock.BLOWOUT_TELL; i++) {
            assertEquals(Event.NONE, t.tick(1));
        }
        assertEquals(Event.BLOWOUT, t.tick(1));
        assertEquals(ThermalShock.AFTER_BLOWOUT, t.heat());
        assertEquals(State.WORKING, t.state());
    }

    @Test
    void phaseTwoHeatsTwiceAsFast() {
        ThermalShock one = heatedTo(0);
        ThermalShock two = heatedTo(0);
        for (int i = 0; i < 200; i++) {
            one.tick(1);
            two.tick(2);
        }
        assertEquals(10, one.heat());
        assertEquals(20, two.heat());
    }

    @Test
    void draughtFollowsThePlansTable() {
        assertEquals(0.35, Draught.taken(4, 4), 1e-9);
        assertEquals(0.5, Draught.taken(3, 4), 1e-9);
        assertEquals(0.7, Draught.taken(2, 4), 1e-9);
        assertEquals(0.9, Draught.taken(1, 4), 1e-9);
        assertEquals(1.0, Draught.taken(0, 0), 1e-9, "no flues, plain damage");
        assertTrue(Draught.taken(1, 2) > Draught.taken(2, 2), "fewer stacks still read the same way");
    }

    @Test
    void chokingEveryFlueGuttersThenBackdraft() {
        Draught d = new Draught();
        assertEquals(Draught.Event.NONE, d.tick(4, 4));
        assertEquals(Draught.Event.GUTTER, d.tick(0, 4));
        assertEquals(Draught.GUTTER_TAKEN, d.damageTaken(), 1e-9);
        assertTrue(d.stands());
        Draught.Event e = Draught.Event.NONE;
        for (int i = 0; i < Draught.GUTTER_TICKS && e == Draught.Event.NONE; i++) {
            e = d.tick(0, 4);
        }
        assertEquals(Draught.Event.BACKDRAFT_TELL, e);
        e = Draught.Event.NONE;
        for (int i = 0; i < Draught.BACKDRAFT_TELL && e == Draught.Event.NONE; i++) {
            e = d.tick(0, 4);
        }
        assertEquals(Draught.Event.BACKDRAFT, e);
        assertEquals(Draught.State.DRAWING, d.state());
    }

    @Test
    void aChokedFlueIsStokedOpenOnTheClock() {
        Draught d = new Draught();
        int tellAt = -1;
        int stokeAt = -1;
        for (int i = 1; i <= Draught.STOKE_PERIOD; i++) {
            Draught.Event e = d.tick(3, 4);
            if (e == Draught.Event.STOKE_TELL) {
                tellAt = i;
            } else if (e == Draught.Event.STOKE) {
                stokeAt = i;
            }
        }
        assertEquals(Draught.STOKE_PERIOD - Draught.STOKE_TELL, tellAt);
        assertEquals(Draught.STOKE_PERIOD, stokeAt);
        Draught none = new Draught();
        for (int i = 0; i < Draught.STOKE_PERIOD; i++) {
            assertEquals(Draught.Event.NONE, none.tick(4, 4), "nothing to stoke with every flue open");
        }
    }

    @Test
    void airIsStoppedOnlyByAFootprintSpanningTheCell() {
        assertTrue(Draught.blocksAir(false, 0, 1, 0, 1), "full block, slab, shut trapdoor, flat sail");
        assertFalse(Draught.blocksAir(false, 0, 1, 0, 0.1875), "an open trapdoor stands on one edge");
        assertFalse(Draught.blocksAir(false, 0.375, 0.625, 0.375, 0.625), "a fence post");
        assertFalse(Draught.blocksAir(true, 0, 1, 0, 1), "no collision at all");
    }

    @Test
    void leeAndBracingAndWeight() {
        assertEquals(1.0, Lee.shove(false, false, false, 0), 1e-9);
        assertEquals(Lee.BRACED, Lee.shove(true, false, false, 0), 1e-9);
        assertEquals(Lee.IN_LEE, Lee.shove(false, true, false, 0), 1e-9);
        assertEquals(0.0, Lee.shove(true, true, false, 0), 1e-9, "braced in lee, nothing");
        assertEquals(1.0, Lee.shove(true, false, true, 0), 1e-9, "a jet ignores the brace");
        assertEquals(Lee.IN_LEE, Lee.shove(true, true, true, 0), 1e-9, "but not the lee");
        assertEquals(0.6, Lee.shove(false, false, false, 0.4), 1e-9);
        assertEquals(1.0 - Lee.MAX_WEIGHT, Lee.shove(false, false, false, 1.0), 1e-9, "weight never pins you");
    }
}
