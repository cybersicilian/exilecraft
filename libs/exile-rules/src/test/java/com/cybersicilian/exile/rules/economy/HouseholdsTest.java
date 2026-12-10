package com.cybersicilian.exile.rules.economy;

import static com.cybersicilian.exile.rules.economy.EconomyCurvesTest.app;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HouseholdsTest {
    private static final Appetite.Kind NEED = Appetite.Kind.NEED;
    private static final Appetite.Kind WANT = Appetite.Kind.WANT;

    @Test
    void needsAreSharedOutWhenShortAndTheTownCoversThePoor() {
        Map<String, Households.Buyer> folk = new LinkedHashMap<>();
        folk.put("rich", new Households.Buyer(app("fuel", 1, NEED), 100));
        folk.put("poor", new Households.Buyer(app("fuel", 1, NEED), 0));
        Till till = new Till(Map.of("fuel", 1.0), Map.of("fuel", 4L));
        var r = Households.day(folk, till, g -> true);
        assertEquals(0.5, r.content().get("rich").needs(), 1e-9, "one unit of fuel shared by two");
        assertEquals(0.5, r.content().get("poor").needs(), 1e-9, "the same share for the poor");
        assertEquals(2, r.spent(), "the rich pay for their half");
        assertEquals(2, r.alms(), "the town covers the poor's");
        assertEquals(98, folk.get("rich").purse());
        assertEquals(2, till.paid);
    }

    @Test
    void wantsGoOnlyAsFarAsThePurseReaches() {
        Map<String, Households.Buyer> folk = new LinkedHashMap<>();
        folk.put("thirsty", new Households.Buyer(app("drink", 1, WANT), 4)); // half a day's drink at 8
        Till till = new Till(Map.of("drink", 10.0), Map.of("drink", 8L));
        var r = Households.day(folk, till, g -> true);
        assertEquals(0.5, r.content().get("thirsty").wants(), 1e-9);
        assertEquals(0, folk.get("thirsty").purse());
        assertEquals(9.5, till.stock("drink"), 1e-9);
    }

    @Test
    void needsComeBeforeWantsOfTheSameGood() {
        Map<String, Households.Buyer> folk = new LinkedHashMap<>();
        folk.put("wanter", new Households.Buyer(app("salt", 1, WANT), 100));
        folk.put("needer", new Households.Buyer(app("salt", 1, NEED), 100));
        Till till = new Till(Map.of("salt", 1.0), Map.of("salt", 1L));
        var r = Households.day(folk, till, g -> true);
        assertEquals(1, r.content().get("needer").needs(), 1e-9);
        assertEquals(0, r.content().get("wanter").wants(), 1e-9, "the last salt went to the one who needs it");
    }

    @Test
    void aSmallDailyBuyIsPaidToTheWholeCopper() {
        Map<String, Households.Buyer> folk = Map.of("a", new Households.Buyer(app("salt", 0.05, NEED), 10));
        var r = Households.day(folk, new Till(Map.of("salt", 5.0), Map.of("salt", 2L)), g -> true);
        assertEquals(1, r.spent(), "a twentieth of a unit at 2 copper is still a copper");
    }

    private static final class Till implements Households.Till {
        final Map<String, Double> stock;
        final Map<String, Long> price;
        long paid;

        Till(Map<String, Double> stock, Map<String, Long> price) {
            this.stock = new HashMap<>(stock);
            this.price = price;
        }

        @Override public double stock(String good) {
            return stock.getOrDefault(good, 0.0);
        }

        @Override public void take(String good, double units) {
            stock.merge(good, -units, Double::sum);
        }

        @Override public double ratio(String good) {
            return 1;
        }

        @Override public long price(String good) {
            return price.getOrDefault(good, 1L);
        }

        @Override public void pay(long copper) {
            paid += copper;
        }
    }
}
