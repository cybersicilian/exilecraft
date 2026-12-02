package com.cybersicilian.exile.rules.resist;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.resist.Resists.Part;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ResistsTest {
    private static Resists of(Resist r, int n) { return new Resists(Map.of(r, n)); }

    @Test
    void pipsAddUpToThree() {
        Resists two = of(Resist.FIRE, 1).plus(of(Resist.FIRE, 1)).plus(of(Resist.COLD, -1));
        assertEquals(2, two.get(Resist.FIRE));
        assertEquals(-1, two.get(Resist.COLD));
        assertEquals(0, two.get(Resist.ACID));
        Resists spare = of(Resist.FIRE, 3).plus(of(Resist.FIRE, 2));
        assertEquals(3, spare.get(Resist.FIRE));
        assertEquals(3, spare.plus(of(Resist.FIRE, -2)).get(Resist.FIRE), "a spare pip cancels a weakness");
        assertTrue(of(Resist.FIRE, 1).plus(of(Resist.FIRE, -1)).isEmpty());
    }

    @Test
    void eachPipLetsLessThrough() {
        assertEquals(1, Resists.lands(0));
        assertEquals(0.5, Resists.lands(1));
        assertEquals(0.2, Resists.lands(9));
        assertEquals(1.5, Resists.lands(-1));
        for (int n = Resists.MIN; n < Resists.MAX; n++) assertTrue(Resists.lands(n + 1) < Resists.lands(n));
    }

    @Test
    void aSetGivesItsPipsAndNoMore() {
        for (int n = Resists.MIN; n <= Resists.MAX; n++) {
            Resists sum = Resists.NONE;
            for (Part p : Part.values()) sum = sum.plus(of(Resist.DECAY, n).piece(p));
            assertEquals(n, sum.get(Resist.DECAY));
        }
        assertEquals(1, of(Resist.DECAY, 1).piece(Part.CHEST).get(Resist.DECAY));
        assertTrue(of(Resist.DECAY, 1).piece(Part.LEGS).isEmpty());
    }

    @Test
    void marksAndDoses() {
        assertEquals("++", Resists.marks(2));
        assertEquals("−", Resists.marks(-1));
        assertEquals("", Resists.marks(0));
        assertEquals(Optional.of(Resist.RADIATION), Resist.against(Sickness.RADIATION_SICKNESS));
        assertEquals(Optional.empty(), Resist.against(Sickness.INFECTION));
    }
}
