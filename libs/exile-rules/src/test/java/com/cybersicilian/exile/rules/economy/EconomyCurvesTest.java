package com.cybersicilian.exile.rules.economy;

import static org.junit.jupiter.api.Assertions.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EconomyCurvesTest {
    private static final Appetite.Kind NEED = Appetite.Kind.NEED;
    private static final Appetite.Kind WANT = Appetite.Kind.WANT;

    /** The fixture the Rust rules read too: the same curves on both sides. */
    @Test
    void curvesMatchTheSharedFixture() throws Exception {
        var in = getClass().getResourceAsStream("/economy/curves.txt");
        assertNotNull(in, "fixture on the test classpath");
        int checked = 0;
        try (var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] f = line.trim().split("\\s+");
                if (f[0].equals("price")) {
                    assertEquals(Double.parseDouble(f[3]), PriceCurve.multiplier(Double.parseDouble(f[1]),
                            Double.parseDouble(f[2])), 1e-12, line);
                } else {
                    Appetite.Kind kind = f[1].equals("need") ? NEED : WANT;
                    assertEquals(Double.parseDouble(f[3]), DemandCurve.share(kind, Double.parseDouble(f[2])), 1e-12, line);
                }
                checked++;
            }
        }
        assertTrue(checked >= 20);
    }

    @Test
    void aNeedBarelyBendsAndAWantHalvesWhenItsPriceDoubles() {
        assertEquals(1.0, DemandCurve.share(NEED, 1));
        assertTrue(DemandCurve.share(NEED, 2) > 0.85);
        assertEquals(1.0, DemandCurve.share(NEED, 0.3), "a cheap need is not taken beyond the portion");
        assertEquals(0.5, DemandCurve.share(WANT, 2), 1e-12);
        assertEquals(1.5, DemandCurve.share(WANT, 0.25), "a cheap want runs to half again");
    }

    @Test
    void appetitesAddByTraitAndAChildScalesTheWholeDay() {
        Appetites table = new Appetites(List.of(
                new Appetites.Basket("all", app("fuel", 0.2, NEED, "drink", 0.1, WANT)),
                new Appetites.Basket("species:graven", app("drink", 0.2, WANT, "ingots", 0.02, NEED)),
                new Appetites.Basket("climate:cold", app("fuel", 0.2, NEED)),
                new Appetites.Basket("child", Appetite.NONE, 0.5)));
        Appetite human = table.of(Set.of("trade:farmer"));
        assertEquals(0.2, human.perDay("fuel"), 1e-12);
        assertEquals(0.1, human.perDay("drink"), 1e-12);

        Appetite graven = table.of(Set.of("species:graven", "climate:cold"));
        assertEquals(0.4, graven.perDay("fuel"), 1e-12);
        assertEquals(0.3, graven.perDay("drink"), 1e-12);
        assertEquals(NEED, graven.get("ingots").kind());

        Appetite child = table.of(Set.of("child", "climate:cold"));
        assertEquals(0.2, child.perDay("fuel"), 1e-12);
        assertEquals(0, child.perDay("ingots"));
    }

    @Test
    void aNeedOutranksAWantForTheSameGood() {
        Appetite a = app("salt", 0.05, WANT).plus(app("salt", 0.05, NEED));
        assertEquals(NEED, a.get("salt").kind());
        assertEquals(0.1, a.perDay("salt"), 1e-12);
    }

    @Test
    void laterBasketsForOneTraitAddUp() {
        Appetites table = new Appetites(List.of(new Appetites.Basket("tier:town", app("glass", 0.05, WANT))))
                .with(List.of(new Appetites.Basket("tier:town", app("glass", 0.05, WANT, "books", 0.01, WANT))));
        Appetite a = table.of(Set.of("tier:town"));
        assertEquals(0.1, a.perDay("glass"), 1e-12);
        assertEquals(0.01, a.perDay("books"), 1e-12);
    }

    @Test
    void aShortNeedCostsMoodAndAMetWantGivesIt() {
        Appetite human = app("fuel", 1, NEED);
        Appetite drinker = app("fuel", 1, NEED, "drink", 1, WANT);
        Appetite town = Provisioning.total(List.of(human, drinker));
        Larder larder = new Larder(Map.of("fuel", 1.0, "drink", 5.0), Map.of());

        Provisioning.Day day = Provisioning.day(town, larder, g -> true);
        assertEquals(0.5, day.met("fuel"), 1e-12, "one unit of fuel for two");
        assertEquals(1.0, day.met("drink"), 1e-12);
        assertEquals(0, larder.stock("fuel"), 1e-12);

        Provisioning.Content h = Provisioning.content(human, day);
        Provisioning.Content d = Provisioning.content(drinker, day);
        assertFalse(h.hasWants());
        assertEquals(-6, Provisioning.mood(h), 1e-9);
        assertEquals(0, Provisioning.mood(d), 1e-9, "the drink makes up for the cold");
    }

    @Test
    void aDearWantIsTakenLessAndLeftInTheStores() {
        Appetite town = app("drink", 10, WANT);
        Larder dear = new Larder(Map.of("drink", 100.0), Map.of("drink", 2.0));
        Provisioning.Day day = Provisioning.day(town, dear, g -> true);
        assertEquals(5, day.taken().get("drink"), 1e-9);
        assertEquals(95, dear.stock("drink"), 1e-9);
    }

    @Test
    void goodsLeftOutAreNotTouched() {
        Larder larder = new Larder(Map.of("grain", 10.0), Map.of());
        Provisioning.Day day = Provisioning.day(app("grain", 5, NEED), larder, g -> !g.equals("grain"));
        assertTrue(day.taken().isEmpty());
        assertEquals(10, larder.stock("grain"));
    }

    @Test
    void aShopKeepsADayOfANeedBackButNoneOfAWant() {
        assertEquals(3, Provisioning.reserve(new Appetite.Portion(3, NEED)), 1e-12);
        assertEquals(0, Provisioning.reserve(new Appetite.Portion(3, WANT)));
        assertEquals(0, Provisioning.reserve(null));
    }

    @Test
    void moreWantingTheSameStockRaisesThePrice() {
        double perPerson = 0.1, stock = 4;
        double five = PriceCurve.multiplier(stock, PriceCurve.target(perPerson * 10));
        double six = PriceCurve.multiplier(stock, PriceCurve.target(perPerson * 10 + 0.2));
        assertTrue(six > five, "a newcomer who wants it lifts its price at the same stock");
    }

    static Appetite app(Object... kv) {
        Map<String, Appetite.Portion> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 3) {
            m.put((String) kv[i], new Appetite.Portion(((Number) kv[i + 1]).doubleValue(), (Appetite.Kind) kv[i + 2]));
        }
        return new Appetite(m);
    }

    private static final class Larder implements Provisioning.Larder {
        final Map<String, Double> stock;
        final Map<String, Double> ratio;

        Larder(Map<String, Double> stock, Map<String, Double> ratio) {
            this.stock = new HashMap<>(stock);
            this.ratio = ratio;
        }

        @Override public double stock(String good) {
            return stock.getOrDefault(good, 0.0);
        }

        @Override public void take(String good, double units) {
            stock.merge(good, -units, Double::sum);
        }

        @Override public double ratio(String good) {
            return ratio.getOrDefault(good, 1.0);
        }
    }
}
