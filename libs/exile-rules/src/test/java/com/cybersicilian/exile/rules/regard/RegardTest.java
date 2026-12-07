package com.cybersicilian.exile.rules.regard;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The one regard rule (#2490 M3): every standing moves, grows, fades and reads the same way. */
class RegardTest {
    @Test
    void goodDeedsGrowWithWarmthBadOnesDoNot() {
        assertEquals(15, Regard.move(10, 5, 0, 0.9));
        assertEquals(17, Regard.move(10, 5, 0.5, 0.9));   // 7.5: the half lost on this roll
        assertEquals(18, Regard.move(10, 5, 0.5, 0.1));   // and kept on this one
        assertEquals(-30, Regard.move(10, -40, 0.5, 0));
    }

    @Test
    void clampsAndFadesTowardRest() {
        assertEquals(100, Regard.move(95, 20, 0, 0));
        assertEquals(-100, Regard.move(-95, -20, 0, 0));
        assertEquals(4, Regard.fade(5, 0));
        assertEquals(-4, Regard.fade(-5, 0));
        assertEquals(11, Regard.fade(10, 20));
        assertEquals(20, Regard.fade(20, 20));
    }

    @Test
    void levelsAndPrices() {
        assertEquals(Regard.Level.HOSTILE, Regard.level(-60));
        assertEquals(Regard.Level.WARY, Regard.level(-50));
        assertEquals(Regard.Level.FRIENDLY, Regard.level(25));
        assertEquals(Regard.Level.DEVOTED, Regard.level(100));
        assertEquals(0.8, Regard.priceFactor(100), 1e-9);
        assertEquals(1.2, Regard.priceFactor(-100), 1e-9);
    }

    @Test
    void tradeEarnsByWorthAndGiftsFourfold() {
        assertEquals(0, Regard.traded(0, false, 0));
        assertEquals(2, Regard.traded(250, false, 0.9));   // 2.5: the half lost on this roll
        assertEquals(3, Regard.traded(250, false, 0.1));   // and kept on this one
        assertEquals(4, Regard.traded(100, true, 0.9));    // a gift counts four times
        assertEquals(Regard.DEAL_CAP, Regard.traded(1_000_000, true, 0));
    }

    @Test
    void hostileHoldersWontTrade() {
        assertEquals(true, Regard.trades(Regard.TRADE_FLOOR));
        assertEquals(false, Regard.trades(Regard.TRADE_FLOOR - 1));
    }
}
