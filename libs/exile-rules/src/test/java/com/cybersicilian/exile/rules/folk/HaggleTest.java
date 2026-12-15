package com.cybersicilian.exile.rules.folk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.folk.Haggle.Answer;
import com.cybersicilian.exile.rules.folk.Haggle.Buyer;
import com.cybersicilian.exile.rules.folk.Haggle.Custom;
import com.cybersicilian.exile.rules.folk.Haggle.Reply;
import com.cybersicilian.exile.rules.folk.Haggle.Temper;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HaggleTest {
    private static Buyer buyer(int bartering, double fluency, boolean home) {
        return new Buyer(20, bartering, fluency, home, true, false, false);
    }

    @Test
    void theSameTraderGivesMoreForTheirTongueAndForBartering() {
        int broken = Haggle.gives(Temper.FAIR, Custom.OPEN, 60, buyer(0, 0.2, false));
        int fluent = Haggle.gives(Temper.FAIR, Custom.OPEN, 60, buyer(0, 1.0, true));
        int skilled = Haggle.gives(Temper.FAIR, Custom.OPEN, 60, buyer(50, 1.0, true));
        assertTrue(fluent > broken, broken + " < " + fluent);
        assertTrue(skilled > fluent, fluent + " < " + skilled);
        assertTrue(skilled <= Temper.FAIR.most);
        int common = Haggle.gives(Temper.FAIR, Custom.OPEN, 60, buyer(50, 1.0, false));
        assertTrue(common < skilled, "perfect common is still not their own tongue");
    }

    @Test
    void temperSetsTheMostAnyoneGets() {
        Buyer best = new Buyer(100, 100, 1.0, true, true, true, true);
        for (Temper t : Temper.values()) assertEquals(t.most, Haggle.gives(t, Custom.OPEN, 100, best));
        assertTrue(Temper.STINGY.most < Temper.FAIR.most && Temper.FAIR.most < Temper.GULLIBLE.most);
    }

    @Test
    void anAskWithinTheGiveIsTakenPastItCounteredOnceThenRefused() {
        Buyer b = buyer(50, 1.0, true);
        int gives = Haggle.gives(Temper.FAIR, Custom.OPEN, 60, b);
        assertEquals(new Reply(Answer.TAKEN, gives, 0, 0), Haggle.answer(Temper.FAIR, Custom.OPEN, 60, b, gives, false));
        assertEquals(new Reply(Answer.COUNTERED, gives, 0, 0),
                Haggle.answer(Temper.FAIR, Custom.OPEN, 60, b, gives + 2, false));
        assertEquals(Answer.REFUSED, Haggle.answer(Temper.FAIR, Custom.OPEN, 60, b, gives + 2, true).answer());
        assertEquals(Answer.TAKEN, Haggle.answer(Temper.FAIR, Custom.OPEN, 60, b, 0, false).answer());
    }

    @Test
    void pushingTooHardSoursGoodwillAndTheProudBearLeast() {
        Buyer b = buyer(50, 1.0, true);
        int gives = Haggle.gives(Temper.PROUD, Custom.OPEN, 60, b);
        int push = gives * 2;
        Reply proud = Haggle.answer(Temper.PROUD, Custom.OPEN, 60, b, push, false);
        assertEquals(Answer.OFFENDED, proud.answer());
        assertEquals(-Haggle.OFFENCE_GOODWILL, proud.goodwill());
        assertEquals(Haggle.OFFENCE_DAYS, proud.sourDays());
        assertEquals(Answer.COUNTERED, Haggle.answer(Temper.FAIR, Custom.OPEN, 60, b, push, false).answer(),
                "a fair trader counters the same push");
    }

    @Test
    void aFixedPricePeopleRefusesToHaggleAndRemembersTheOffer() {
        Buyer b = new Buyer(100, 100, 1.0, true, true, true, false);
        assertEquals(0, Haggle.gives(Temper.GULLIBLE, Custom.FIXED_PRICE, 100, b));
        Reply r = Haggle.answer(Temper.GULLIBLE, Custom.FIXED_PRICE, 100, b, 1, false);
        assertEquals(Answer.OFFENDED, r.answer());
        assertEquals(Haggle.FIXED_REMEMBERED_DAYS, r.sourDays());
        assertEquals(Answer.TAKEN, Haggle.answer(Temper.GULLIBLE, Custom.FIXED_PRICE, 100, b, 0, false).answer());
    }

    @Test
    void customsGateTheGive() {
        Buyer stranger = new Buyer(0, 50, 1.0, true, false, false, false);
        assertEquals(0, Haggle.gives(Temper.SOFT, Custom.GIFT_FIRST, 80, stranger));
        assertEquals(0, Haggle.gives(Temper.SOFT, Custom.TEA_FIRST, 80, stranger));
        assertEquals(0, Haggle.gives(Temper.SOFT, Custom.BARTER_ONLY, 80, stranger));
        assertTrue(Haggle.gives(Temper.SOFT, Custom.OPEN, 80, stranger) > 0);
        Buyer kin = new Buyer(0, 0, 0.0, false, false, true, false);
        assertEquals(Temper.SOFT.most, Haggle.gives(Temper.SOFT, Custom.KIN_CREDIT, 0, kin));
        Buyer goods = new Buyer(0, 50, 1.0, true, false, false, true);
        assertTrue(Haggle.gives(Temper.SOFT, Custom.BARTER_ONLY, 80, goods)
                > Haggle.gives(Temper.SOFT, Custom.OPEN, 80, goods));
    }

    @Test
    void tempersAndCustomsAreDrawnOnceAndVary() {
        Set<Temper> tempers = EnumSet.noneOf(Temper.class);
        for (int i = 0; i < 200; i++) {
            UUID id = new UUID(i * 7919L, i * 104729L + 3);
            assertEquals(Haggle.temper(id), Haggle.temper(id));
            tempers.add(Haggle.temper(id));
        }
        assertEquals(EnumSet.allOf(Temper.class), tempers);
        Set<Custom> customs = EnumSet.noneOf(Custom.class);
        for (long seed = 0; seed < 200; seed++) customs.add(Haggle.custom(seed));
        assertEquals(EnumSet.allOf(Custom.class), customs);
    }

    @Test
    void aDealNeverGoesUnderOneCopper() {
        assertEquals(90, Haggle.price(100, 10));
        assertEquals(1, Haggle.price(1, 50));
        assertEquals(100, Haggle.price(100, -5));
    }
}
