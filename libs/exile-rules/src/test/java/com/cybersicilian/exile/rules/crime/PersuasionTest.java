package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.crime.Persuasion.Approach;
import org.junit.jupiter.api.Test;

/** Talking a witness or a guard round: the chances, the price, and what a failure costs (docs/crime/talk.md). */
class PersuasionTest {
    private static final double EPS = 1e-9;

    @Test
    void aNoviceBribesAPettyWitnessAboutHalfTheTime() {
        assertEquals(0.55, Persuasion.chance(Approach.BRIBE, 0, 0, 1, 0, 1, false), EPS);
        assertEquals(0.40, Persuasion.chance(Approach.INTIMIDATE, 0, 0, 1, 0, 1, false), EPS);
    }

    @Test
    void aLieWorksWorseTheClearerTheySawIt() {
        double dim = Persuasion.chance(Approach.LIE, 0, 0, 0, 0, 1, false);
        double plain = Persuasion.chance(Approach.LIE, 0, 0, 1, 0, 1, false);
        assertEquals(0.45, dim, EPS);
        assertEquals(0.10, plain, EPS);
        assertTrue(plain < Persuasion.chance(Approach.LIE, 0, 0, 0.5, 0, 1, false));
    }

    @Test
    void skillBonusesAndRegardHelpGraveCrimesAndGuardsHinder() {
        for (Approach a : Approach.values()) {
            double base = Persuasion.chance(a, 0, 0, 0.5, 0, 2, false);
            assertTrue(Persuasion.chance(a, 99, 0, 0.5, 0, 2, false) > base, a + " skill");
            assertTrue(Persuasion.chance(a, 0, 0.2, 0.5, 0, 2, false) > base, a + " bonus");
            assertTrue(Persuasion.chance(a, 0, 0, 0.5, 0, 5, false) < base, a + " grave");
            assertTrue(Persuasion.chance(a, 0, 0, 0.5, 0, 2, true) < base, a + " guard");
        }
        assertTrue(Persuasion.chance(Approach.BRIBE, 0, 0, 1, 80, 2, false) > Persuasion.chance(Approach.BRIBE, 0, 0, 1, 0, 2, false));
        assertTrue(Persuasion.chance(Approach.INTIMIDATE, 0, 0, 1, 80, 2, false) < Persuasion.chance(Approach.INTIMIDATE, 0, 0, 1, 0, 2, false));
    }

    @Test
    void nothingIsCertainOrHopeless() {
        for (Approach a : Approach.values()) {
            assertEquals(0.95, Persuasion.chance(a, 99, 1, 0, 100, 1, false), EPS, a + " top");
            assertEquals(0.05, Persuasion.chance(a, 0, 0, 1, a == Approach.INTIMIDATE ? 100 : -100, 5, true), EPS, a + " floor");
        }
    }

    @Test
    void theBribeIsTheWitnessPriceLessTheSkillsDiscount() {
        assertEquals(10, Persuasion.witnessPrice(0, 1));
        assertEquals(250, Persuasion.witnessPrice(0, 5));
        assertEquals(90, Persuasion.witnessPrice(100, 2));
        assertEquals(250, Persuasion.witnessPrice(0, 9));
        assertEquals(10, Persuasion.witnessPrice(-50, 0));
        assertEquals(100, Persuasion.bribeCost(100, 0, 0));
        assertEquals(75, Persuasion.bribeCost(100, 99, 0));
        assertEquals(20, Persuasion.bribeCost(100, 99, 1));
        assertEquals(1, Persuasion.bribeCost(0, 0, 0));
    }

    @Test
    void aFailedLieCostsTheCrimesSeverityAndTheRestOne() {
        assertEquals(1, Persuasion.failHeat(Approach.BRIBE, 5, 0));
        assertEquals(1, Persuasion.failHeat(Approach.INTIMIDATE, 5, 0));
        assertEquals(4, Persuasion.failHeat(Approach.LIE, 4, 0));
        assertEquals(3, Persuasion.failHeat(Approach.LIE, 4, 0.3));
        assertEquals(0, Persuasion.failHeat(Approach.INTIMIDATE, 5, 1));
    }

    @Test
    void threatsCostRegardAndAmendsBuyItBack() {
        assertEquals(15, Persuasion.threatRegard(0));
        assertEquals(11, Persuasion.threatRegard(0.3));
        assertEquals(0, Persuasion.threatRegard(1));
        assertEquals(4, Persuasion.amendsCost(0));
        assertEquals(60, Persuasion.amendsCost(15));
    }

    @Test
    void percentRoundsAndClamps() {
        assertEquals(64, Persuasion.percent(0.644));
        assertEquals(100, Persuasion.percent(1.2));
        assertEquals(0, Persuasion.percent(-0.1));
    }
}
