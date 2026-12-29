package com.cybersicilian.exile_core.food;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.CalorieReserve;
import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.FoodConfig;
import com.cybersicilian.exile.rules.Prose;
import com.cybersicilian.exile.rules.RulesConfig;
import com.cybersicilian.exile.rules.sense.Fidelity;
import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class ReserveViewTest {
    @Test void aServingAndItsNutrientsSurviveCardFoldWithoutAlt() throws IOException {
        try (var in = getClass().getResourceAsStream("/assets/exile_core/lang/en_us.json")) {
            assertNotNull(in);
            var lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (String key : List.of("serving_calories", "half_calories")) {
                String line = lang.get("exile_core.food." + key).getAsString().formatted(450, "15%");
                assertTrue(line.contains("450 Cal") && line.contains("15%"));
                assertFalse(Prose.is(line, true), line);
            }
            String nutrients = lang.get("exile_core.food.base_nutrients").getAsString().formatted(8, 2, 1, 0);
            assertFalse(Prose.is(nutrients, false), nutrients);
        }
    }

    @Test void lastBiteIsNeverEmptyEvenForAnExpert() {
        for (int level : new int[] {0, 20, 45, 70, 99}) {
            assertTrue(Math.round(70 * Fidelity.felt(ReserveView.visible(.001 / 3000, 70), level)) >= 1);
            assertEquals(0, Fidelity.felt(ReserveView.visible(0, 70), level));
        }
        assertEquals("<1%", ReserveView.percent(.001 / 3000));
        assertEquals("9%", ReserveView.percent(299.99 / 3000));
        assertEquals("24%", ReserveView.percent(749.99 / 3000));
        assertEquals("100%", ReserveView.percent(1));
    }

    @Test void syncKeepsWarningAndFeltBoundaries() {
        assertTrue(ReserveView.same(.6001, .6002));
        assertFalse(ReserveView.same(.60, .599));
        assertFalse(ReserveView.same(.5, .501));
        for (double boundary : new double[] {.25, .10}) {
            assertFalse(ReserveView.same(boundary, boundary - .0001));
            assertNotEquals(ReserveView.colour(boundary), ReserveView.colour(boundary - .0001));
            assertTrue(Cuisine.slowdown(boundary, FoodConfig.DEFAULTS)
                    < Cuisine.slowdown(boundary - .0001, FoodConfig.DEFAULTS));
        }
        assertFalse(ReserveView.same(.0001, 0));
        assertFalse(ReserveView.same(ReserveView.OFF, 0));
    }

    @Test void calorieTextTracksPrecisionAndEveryWholeCalorie() {
        assertEquals("1,000ish", ReserveView.amount(1234.9, 0));
        assertEquals("1,200ish", ReserveView.amount(1234.9, Figures.BALLPARK));
        assertEquals("1,234", ReserveView.amount(1234.9, Figures.DEAD_ON));
        for (int level : new int[] {0, 20, 45}) {
            assertEquals("0", ReserveView.amount(0, level));
            assertEquals("<1", ReserveView.amount(.5, level));
        }
        double max = RulesConfig.DEFAULTS.maxCalories();
        assertEquals("1000ish", ReserveView.hudAmount(1234 / max, 0));
        assertEquals("1200ish", ReserveView.hudAmount(1234 / max, Figures.BALLPARK));
        assertEquals("<1", ReserveView.hudAmount(.5 / max, 0));
        assertEquals("0", ReserveView.hudAmount(0, 0));
        for (int n = 1; n <= max; n++) {
            assertEquals(ReserveView.amount(n, Figures.DEAD_ON), ReserveView.hudAmount(n / max, Figures.DEAD_ON));
            assertFalse(ReserveView.same(n / max, (n - .01) / max));
        }
    }

    @Test void ratesIncludeBodyModifierExactlyOnce() {
        var tank = new CalorieReserve(3000, 2999);
        tank.setBurn(1.5);
        assertEquals(1, tank.eat(300));
        assertEquals(.75, tank.scaledCost(.5));
        assertEquals(tank.scaledCost(.5), tank.drain(.5));
        assertTrue(tank.trySpend(2));
        assertEquals(2996.25, tank.calories());
    }

    private static LedgerView.Meals meals(double reserve, boolean off) {
        return new LedgerView.Meals(reserve, 3000, new double[4], 0, 1, 1, 1, 1.5, 60, 1.5,
                List.of(), off, 0, 0, 0, 0);
    }

    @Test void xpStopsOnlyAtTrueZeroWithActiveNeeds() {
        assertEquals(0, meals(0, false).effectiveXp());
        assertEquals(1.5, meals(.01, false).effectiveXp());
        assertEquals(1.5, meals(0, true).effectiveXp());
    }

    @Test void hudRoundTripSeparatesEmptyLowAndExempt() {
        for (double reserve : new double[] {0, .0001, .1, .25, .7, 1, ReserveView.OFF}) {
            var hud = new Ledger.Hud(1, 2, 3, 4, .5f, 6, reserve);
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                Ledger.Hud.CODEC.encode(buf, hud);
                var decoded = Ledger.Hud.CODEC.decode(buf);
                assertEquals(hud, decoded);
                assertEquals(reserve == 0, decoded.noCalories());
                assertEquals(0, buf.readableBytes());
            } finally {
                buf.release();
            }
        }
    }
}
