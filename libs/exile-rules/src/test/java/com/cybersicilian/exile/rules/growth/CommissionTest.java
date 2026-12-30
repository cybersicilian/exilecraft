package com.cybersicilian.exile.rules.growth;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.growth.Commission.Demand;
import com.cybersicilian.exile.rules.growth.Commission.Dress;
import com.cybersicilian.exile.rules.growth.Commission.Family;
import com.cybersicilian.exile.rules.growth.Commission.Kind;
import com.cybersicilian.exile.rules.growth.Commission.Made;
import com.cybersicilian.exile.rules.growth.Commission.Recipe;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CommissionTest {
    private static final Kind COTTAGE = new Kind("cottage", List.of(), true, false, 9, 9);
    private static final Kind SMITHY = new Kind("smithy", List.of("smith", "toolsmith"), false, false, 9, 9);
    private static final Kind WORKSHOP = new Kind("workshop", List.of("tailor", "fletcher"), false, false, 9, 9);
    private static final Kind STORE = new Kind("storehouse", List.of(), false, true, 11, 9);
    private static final List<Kind> KINDS = List.of(COTTAGE, SMITHY, WORKSHOP, STORE);

    @Test
    void theTradeWithPeopleWaitingGetsItsBuilding() {
        Demand d = new Demand(Map.of("smith", 2, "tailor", 1), Map.of("tailor", 90), 0, false);
        assertEquals("smithy", Commission.choose(KINDS, d, 11, 9).orElseThrow().kind().id());
        assertEquals("smith", Commission.choose(KINDS, d, 11, 9).orElseThrow().trade());
    }

    @Test
    void skillBreaksATieBetweenEqualNeeds() {
        Demand d = new Demand(Map.of("smith", 1, "tailor", 1), Map.of("tailor", 40, "smith", 12), 0, false);
        assertEquals("workshop", Commission.choose(KINDS, d, 9, 9).orElseThrow().kind().id());
    }

    @Test
    void skillAloneRaisesNothing() {
        Demand d = new Demand(Map.of(), Map.of("smith", 99), 0, false);
        assertEquals("cottage", Commission.choose(KINDS, d, 9, 9).orElseThrow().kind().id());
    }

    @Test
    void bedsAndFullStoresCount() {
        assertEquals("cottage", Commission.choose(KINDS, new Demand(Map.of("smith", 1), Map.of(), 3, false), 11, 9).orElseThrow().kind().id());
        assertEquals("storehouse", Commission.choose(KINDS, new Demand(Map.of(), Map.of(), 0, true), 11, 9).orElseThrow().kind().id());
        assertEquals("storehouse", Commission.choose(KINDS, new Demand(Map.of(), Map.of(), 0, true), 9, 11).orElseThrow().kind().id(),
                "an outline fits either way round");
        assertEquals("cottage", Commission.choose(KINDS, new Demand(Map.of(), Map.of(), 0, true), 9, 9).orElseThrow().kind().id(),
                "too small for a storehouse");
    }

    @Test
    void anOutlineUnderEveryKindIsRefused() {
        assertTrue(Commission.choose(KINDS, new Demand(Map.of("smith", 4), Map.of(), 2, true), 8, 12).isEmpty());
    }

    @Test
    void theBuildingTakesTheMostOfTheOutlineItCan() {
        int[] widths = {7, 9, 11, 13}, depths = {7, 9, 11};
        assertArrayEquals(new int[] {11, 9}, Commission.fit(12, 10, widths, depths).orElseThrow());
        assertArrayEquals(new int[] {13, 11}, Commission.fit(30, 30, widths, depths).orElseThrow());
        assertTrue(Commission.fit(6, 20, widths, depths).isEmpty());
    }

    @Test
    void dressedInWhatTheStoresHoldMostOf() {
        Dress d = Commission.dress(List.of(new Family("minecraft:oak", true, 300), new Family("minecraft:bricks", false, 900),
                new Family("minecraft:spruce", true, 500), new Family("minecraft:birch", true, 10)));
        assertEquals(new Dress("minecraft:bricks", "minecraft:spruce", "minecraft:spruce", "minecraft:oak"), d);
        assertEquals(Dress.OWN, Commission.dress(List.of(new Family("minecraft:oak", true, 63))), "a handful is not common");
        assertEquals(new Dress("minecraft:oak", "minecraft:oak", "minecraft:oak", "minecraft:oak"),
                Commission.dress(List.of(new Family("minecraft:oak", true, 64))));
    }

    @Test
    void craftsfolkMakeTheLackFromStockAndNoMore() {
        Map<String, Recipe> recipes = Map.of("planks", new Recipe(Map.of("log", 1), 4), "door", new Recipe(Map.of("planks", 6), 3),
                "glass", new Recipe(Map.of("sand", 1), 1));
        List<Made> made = Commission.craft(Map.of("planks", 10, "glass", 5, "door", 1), recipes, Map.of("log", 2L, "planks", 6L), 8);
        // door first (by name): one batch from the six planks; glass has no sand; planks: three batches wanted, two logs.
        assertEquals(2, made.size());
        assertEquals(new Made("door", 1, Map.of("planks", 6), 3), made.get(0));
        assertEquals(new Made("planks", 2, Map.of("log", 2), 8), made.get(1));
    }

    @Test
    void aRoundHasABudget() {
        List<Made> made = Commission.craft(Map.of("planks", 100), Map.of("planks", new Recipe(Map.of("log", 1), 4)), Map.of("log", 64L), 3);
        assertEquals(3, made.get(0).batches());
        assertEquals(12, made.get(0).gave());
    }

    @Test void aLightCanStartWithLogsAndOnlySpendsWhatAHeldBatchCanCarry() {
        var recipes = Map.of("torch", new Recipe(Map.of("stick", 1, "coal", 1), 4),
                "stick", new Recipe(Map.of("boards", 2), 4),
                "boards", new Recipe(Map.of("birch", 1), 4),
                "coal", new Recipe(Map.of("coal_block", 1), 9),
                "coal_block", new Recipe(Map.of("coal", 9), 1));
        var supply = Map.of("birch", 3L, "coal", 1L);
        var orders = Commission.supplies(Map.of("torch", 4), k -> supply.getOrDefault(k, 0L),
                k -> java.util.Optional.ofNullable(recipes.get(k)));
        assertEquals(Map.of("torch", 4, "stick", 1, "boards", 2), orders);
        assertEquals(List.of(new Made("boards", 1, Map.of("birch", 1), 4)), Commission.craft(orders, recipes, supply, 8));
        assertEquals(Map.of("torch", 4), Commission.supplies(Map.of("torch", 4), k -> 20,
                k -> java.util.Optional.ofNullable(recipes.get(k))));
        assertEquals(Map.of("coal", 1), Commission.supplies(Map.of("coal", 1), k -> 0,
                k -> java.util.Optional.ofNullable(recipes.get(k))));
    }
}
