package com.cybersicilian.exile.rules.multiblock.plan;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class BlockPlanTest {
    private static final Function<String, List<String>> TAGS = tag -> switch (tag) {
        case "minecraft:planks" -> List.of("minecraft:oak_planks", "minecraft:spruce_planks");
        case "minecraft:logs" -> List.of("minecraft:oak_log");
        default -> List.of();
    };

    private static List<BlockMatcher> m(String... texts) {
        return java.util.Arrays.stream(texts).map(BlockMatcher::parse).toList();
    }

    /** Two layers, front to the south: a floor of planks, then a wall row behind an open doorway (D) and the controller. */
    private static MultiblockPattern hut(boolean controllerKeyed) {
        Map<Character, List<BlockMatcher>> keys = new java.util.HashMap<>(Map.of(
                'F', m("#minecraft:planks", "minecraft:cobblestone"),
                'W', m("#minecraft:logs"),
                'D', m("air", "#minecraft:doors"),
                'I', m("any")));
        if (controllerKeyed) keys.put('C', m("minecraft:bricks"));
        return new MultiblockPattern(List.of(List.of("FFF", "FFF"), List.of("WIW", "DCW")), 'C', keys, Set.of(), List.of());
    }

    @Test
    void choosesTheFirstAllowedBlockWhenNothingIsCarried() {
        assertEquals(Optional.of("minecraft:oak_planks"), BlockPlan.choose(m("#minecraft:planks", "minecraft:cobblestone"), TAGS, id -> true, id -> 0));
    }

    @Test
    void choosesWhatTheBuilderCarriesMostOf() {
        Map<String, Integer> bag = Map.of("minecraft:spruce_planks", 3, "minecraft:cobblestone", 20);
        assertEquals(Optional.of("minecraft:cobblestone"),
                BlockPlan.choose(m("#minecraft:planks", "minecraft:cobblestone"), TAGS, id -> true, id -> bag.getOrDefault(id, 0)));
    }

    @Test
    void skipsBlocksThisGameDoesNotHave() {
        assertEquals(Optional.of("minecraft:smoker"),
                BlockPlan.choose(m("farmersdelight:stove", "minecraft:smoker"), TAGS, id -> !id.startsWith("farmersdelight:"), id -> 0));
    }

    @Test
    void anEmptyTagAllowsNothing() {
        assertEquals(Optional.empty(), BlockPlan.choose(m("#exile_core:nothing"), TAGS, id -> true, id -> 0));
    }

    @Test
    void leavesOpenCellsOutAndCountsFromTheCorner() {
        BlockPlan plan = BlockPlan.of(hut(true), Optional.empty(), TAGS, id -> true, id -> 0);
        assertTrue(plan.complete());
        assertEquals(List.of(3, 2, 2), List.of(plan.sizeX(), plan.sizeY(), plan.sizeZ()));
        assertEquals(6 + 3 + 1, plan.cells().size(), "six floor cells, three walls, the controller; doorway and interior open");
        BlockPlan.Cell controller = plan.cells().stream().filter(c -> c.key() == 'C').findFirst().orElseThrow();
        assertEquals(List.of(1, 1, 1), List.of(controller.x(), controller.y(), controller.z()));
        assertEquals("minecraft:bricks", controller.block());
        assertTrue(plan.cells().stream().allMatch(c -> c.x() >= 0 && c.y() >= 0 && c.z() >= 0
                && c.x() < plan.sizeX() && c.y() < plan.sizeY() && c.z() < plan.sizeZ()));
        assertTrue(plan.cells().stream().noneMatch(c -> c.key() == 'D' || c.key() == 'I'));
    }

    @Test
    void aControllerWithoutAKeyTakesTheGivenBlock() {
        BlockPlan plan = BlockPlan.of(hut(false), Optional.of("exile_core:storehouse"), TAGS, id -> true, id -> 0);
        assertTrue(plan.complete());
        assertTrue(plan.cells().stream().anyMatch(c -> c.key() == 'C' && c.block().equals("exile_core:storehouse")));
    }

    @Test
    void aControllerWithNoBlockLeavesThePlanIncomplete() {
        BlockPlan plan = BlockPlan.of(hut(false), Optional.empty(), TAGS, id -> true, id -> 0);
        assertFalse(plan.complete());
        assertEquals(Set.of('C'), plan.unresolved());
    }
}
