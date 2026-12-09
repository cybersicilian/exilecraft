package com.cybersicilian.exile.rules.sense;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FiguresTest {
    @Test
    void keepsFewerFiguresTheLessPrecise() {
        assertEquals(1, Figures.kept(0));
        assertEquals(1, Figures.kept(19));
        assertEquals(2, Figures.kept(Figures.BALLPARK));
        assertEquals(2, Figures.kept(44));
        assertEquals(0, Figures.kept(Figures.DEAD_ON));
        assertEquals(0, Figures.kept(99));
    }

    @Test
    void readsOneFigureThenTwoThenExactly() {
        assertEquals("100ish", Figures.read(137, 0, false, 1));
        assertEquals("140ish", Figures.read(137, 0, false, 25));
        assertEquals("137", Figures.read(137, 0, false, 50));
        assertEquals("0.4ish", Figures.read(0.37, 2, false, 0));
        assertEquals("0.37", Figures.read(0.37, 2, false, 99));
        assertEquals("1,200ish", Figures.read(1234, 0, true, 30));
        assertEquals("1,234", Figures.read(1234, 0, true, 45));
        assertEquals("100ish", Figures.read(95, 0, false, 0));
        assertEquals("0ish", Figures.read(0, 0, false, 0));
    }

    @Test
    void neverShowsMoreDecimalsThanItHad() {
        assertEquals("7ish", Figures.read(7, 0, false, 30));
        assertEquals("7.4ish", Figures.read(7.35, 2, false, 30));
        assertEquals("3,000ish", Figures.read(2500, 0, true, 0));
    }

    @Test
    void roundsEveryFigureInALine() {
        assertEquals("+8ish Attack Damage", Figures.line("+7.5 Attack Damage", 0));
        assertEquals("+7.5ish Attack Damage", Figures.line("+7.5 Attack Damage", 20));
        assertEquals("+7.5 Attack Damage", Figures.line("+7.5 Attack Damage", 45));
        assertEquals("Durability: 1,000ish / 3,000ish", Figures.line("Durability: 1,234 / 2,500", 0));
        assertEquals("20ish% faster", Figures.line("15% faster", 0));
        assertEquals("Cooldown 2s-ish", Figures.line("Cooldown 1.5s", 0));
        assertEquals("-3ish Speed", Figures.line("-3 Speed", 0));
    }

    @Test
    void leavesNamesClocksAndOrdinalsAlone() {
        for (String s : new String[] {"Tier 3 tool", "Act 2", "Needs Level 45", "Iron Mk2", "Opens at 12:30", "3rd row",
                "Patch #41", "Copper", ""}) {
            assertEquals(s, Figures.line(s, 0), s);
        }
        assertFalse(Figures.hasFigure("Tier 3 tool"));
        assertTrue(Figures.hasFigure("Tier 3, +2 Armor"));
        assertEquals("Tier 3, +2ish Armor", Figures.line("Tier 3, +2 Armor", 0));
    }

    @Test
    void unlocksShowWearThenShares() {
        assertFalse(Figures.showsWear(69));
        assertTrue(Figures.showsWear(Figures.FINE_PRINT));
        assertFalse(Figures.showsShare(98));
        assertTrue(Figures.showsShare(Figures.SPLITTING_HAIRS));
    }

    @Test
    void sharesAreSignedAndWhole() {
        assertEquals("+25%", Figures.share(2, 8));
        assertEquals("-50%", Figures.share(-4, 8));
        assertEquals("", Figures.share(3, 0));
    }
}
