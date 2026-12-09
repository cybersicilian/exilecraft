package com.cybersicilian.exile.rules.sense;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LegibilityTest {
    static final String SIGN = "Beware the collapsing bridge beyond Whitmarsh, 120 paces";

    @Test
    void anUntrainedReaderMakesOutMostOfANearOriginal() {
        assertEquals(Legibility.UNTRAINED, Legibility.clarity(0, 1, 15, 0), 1e-9);
        assertEquals(1, Legibility.clarity(Legibility.PLAIN_PRINT, 1, 15, 0), 1e-9);
        double mid = Legibility.clarity(10, 1, 15, 0);
        assertTrue(mid > Legibility.UNTRAINED && mid < 1);
    }

    @Test
    void signsReadFartherWithTraining() {
        assertEquals(1, Legibility.far(0, Legibility.REACH_UNTRAINED));
        assertEquals(0.5, Legibility.far(0, Legibility.REACH_UNTRAINED * 1.5), 1e-9);
        assertEquals(0, Legibility.far(0, Legibility.REACH_UNTRAINED * 2));
        assertEquals(Legibility.REACH_TRAINED, Legibility.reach(Legibility.WELL_READ - 1), 1e-9);
        assertEquals(1, Legibility.sign(Legibility.WELL_READ, 500, 15, false));
    }

    @Test
    void darkSmudgesUntilLamplightAndGlowInkIsAlwaysLit() {
        assertEquals(0, Legibility.dark(0, Legibility.DIM));
        assertEquals(Legibility.DARK_LOSS, Legibility.dark(0, 0), 1e-9);
        assertTrue(Legibility.dark(50, 0) < Legibility.dark(20, 0));
        assertEquals(0, Legibility.dark(Legibility.LAMPLIGHT, 0));
        assertEquals(Legibility.sign(30, 2, 15, false), Legibility.sign(30, 2, 0, true));
        assertTrue(Legibility.sign(30, 2, 0, false) < 1);
    }

    @Test
    void copiesSmudgeUntilFairCopyAndTatteredUntilWellRead() {
        assertTrue(Legibility.book(30, 15, 2, false) < Legibility.book(30, 15, 1, false));
        assertEquals(1, Legibility.book(Legibility.FAIR_COPY, 15, 2, false));
        assertTrue(Legibility.book(Legibility.FAIR_COPY, 15, Legibility.TATTERED, false) < 1);
        assertEquals(1, Legibility.book(Legibility.WELL_READ, 0, Legibility.TATTERED, false));
        assertEquals(1, Legibility.book(0, 0, Legibility.TATTERED, true), "your own hand always reads");
    }

    @Test
    void wholeTextIsReturnedAsIs() {
        assertSame(SIGN, Legibility.read(SIGN, 1));
    }

    @Test
    void shortWordsDigitsAndPunctuationAlwaysRead() {
        String read = Legibility.read(SIGN, 0);
        assertEquals(SIGN.length(), read.length());
        assertTrue(read.contains(" the ") && read.contains(", 120 "), read);
        for (int i = 0; i < SIGN.length(); i++) {
            if (!Character.isLetter(SIGN.charAt(i))) assertEquals(SIGN.charAt(i), read.charAt(i));
        }
    }

    @Test
    void misreadWordsKeepTheirShapeAndAreAlwaysTheSame() {
        String read = Legibility.read(SIGN, 0);
        assertNotEquals(SIGN, read);
        assertEquals(read, Legibility.read(SIGN, 0));
        String word = "collapsing", wrong = Legibility.misread(word, 0.2);
        assertEquals(word.length(), wrong.length());
        assertEquals('c', wrong.charAt(0));
        assertNotEquals(word, wrong);
        assertEquals('W', Legibility.misread("Whitmarsh", 1).charAt(0));
        assertTrue(Character.isUpperCase(Legibility.lookAlike('B', 0)));
    }

    @Test
    void longerWordsAreHarderAndMoreClarityReadsMore() {
        assertEquals(0, Legibility.hardness("the"));
        int at40 = 0, at80 = 0;
        for (String w : SIGN.split("[^A-Za-z]+")) {
            if (Legibility.madeOut(w, 0.4)) at40++;
            if (Legibility.madeOut(w, 0.8)) at80++;
        }
        assertTrue(at80 >= at40);
        double sumShort = 0, sumLong = 0;
        String[] shorts = {"rope", "gate", "well", "mill", "road", "inn", "ford", "barn"};
        String[] longs = {"apothecary", "cartographer", "watchtower", "embankment", "quarantine", "fortification"};
        for (String w : shorts) sumShort += Legibility.hardness(w);
        for (String w : longs) sumLong += Legibility.hardness(w);
        assertTrue(sumLong / longs.length > sumShort / shorts.length);
    }
}
