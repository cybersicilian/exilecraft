package com.cybersicilian.exile.rules.boss;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.boss.Compactor.Side;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** #732: the Slider's Compactor closes the bronze hall to 11 by 13, wall by wall, on its tells and spacer. */
class CompactorTest {
    private static final long FAR = -1000;

    @Test
    void closesTheHallToElevenByThirteenTakingTurns() {
        Compactor c = new Compactor(21, 23, Compactor.SHORT, Compactor.LONG, Compactor.EVERY);
        c.begin(0);
        List<Side> moved = new ArrayList<>();
        for (long t = 0; t < 5000 && !c.done(); t++) {
            Side s = c.step(t, false, FAR);
            if (s != null) moved.add(s);
        }
        assertTrue(c.done());
        assertEquals(11, c.width());
        assertEquals(13, c.depth());
        assertEquals(20, moved.size(), "ten blocks off each axis");
        assertEquals(List.of(Side.NORTH, Side.EAST, Side.SOUTH, Side.WEST), moved.subList(0, 4), "round the room");
        assertNull(c.side());
    }

    @Test
    void theShorterAxisClosesToTheShortTarget() {
        Compactor c = new Compactor(23, 21, Compactor.SHORT, Compactor.LONG, Compactor.EVERY);
        assertEquals(13, c.targetWidth());
        assertEquals(11, c.targetDepth());
    }

    @Test
    void eachWallMovesAfterItsTellAndOneWallAHundredTicksApart() {
        Compactor c = new Compactor(21, 23, Compactor.SHORT, Compactor.LONG, Compactor.EVERY);
        c.begin(0);
        assertTrue(c.telling(0));
        for (long t = 0; t < Compactor.TELL; t++) assertNull(c.step(t, false, FAR));
        assertEquals(Side.NORTH, c.step(Compactor.TELL, false, FAR));
        assertFalse(c.telling(Compactor.TELL + 1), "the next tell waits");
        long next = Compactor.TELL + Compactor.EVERY;
        assertTrue(c.telling(next - Compactor.TELL));
        assertNull(c.step(next - 1, false, FAR));
        assertEquals(Side.EAST, c.step(next, false, FAR));
    }

    @Test
    void noWallMovesDuringASlideOrJustAfterItLands() {
        Compactor c = new Compactor(21, 23, Compactor.SHORT, Compactor.LONG, Compactor.EVERY);
        c.begin(0);
        assertNull(c.step(Compactor.TELL, true, FAR), "it is sliding");
        long landed = Compactor.TELL + 3;
        assertNull(c.step(landed, false, landed));
        assertNull(c.step(landed + Compactor.SPACER - 1, false, landed));
        assertEquals(Side.NORTH, c.step(landed + Compactor.SPACER, false, landed));
    }

    @Test
    void aLaneTowardTheWallAboutToMoveIsBanned() {
        Compactor c = new Compactor(21, 23, Compactor.SHORT, Compactor.LONG, Compactor.EVERY);
        c.begin(0);
        assertTrue(c.bans(Side.NORTH, 0));
        assertFalse(c.bans(Side.SOUTH, 0));
        c.step(Compactor.TELL, false, FAR);
        long tell = Compactor.TELL + Compactor.EVERY - Compactor.TELL;
        assertFalse(c.bans(Side.EAST, tell - Compactor.BAN_LEAD - 1));
        assertTrue(c.bans(Side.EAST, tell - Compactor.BAN_LEAD));
    }

    @Test
    void aSavedCompactorGoesOnFromWhereItWas() {
        Compactor c = new Compactor(17, 23, 11, 13, 2, Compactor.EVERY);
        c.begin(0);
        assertEquals(Side.SOUTH, c.side(), "turn 2 is the south wall");
        Compactor small = new Compactor(11, 13, 11, 13, 0, Compactor.EVERY);
        small.begin(0);
        assertTrue(small.done());
        assertNull(small.side());
    }
}
