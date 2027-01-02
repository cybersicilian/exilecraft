package com.cybersicilian.exile.rules.station;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The bench family's ladder as docs/crafting-stations.md sets it, and the bill and workroom rules under it. */
class StationLadderTest {
    static final StationLadder BENCH = new StationLadder("joinery", "joinery", List.of(
            new StationTier(1, "exile_core:workbench", 1, Skill.CONSTRUCTION, 0, 4, 3, ForgeQuality.PLAIN, 4, Set.of(), false),
            new StationTier(2, "exile_core:workbench", 2, Skill.CONSTRUCTION, 20, 6, 4, ForgeQuality.FINE, 6, Set.of("carpenters_table"), true),
            new StationTier(3, "exile_core:engineering_bench", 4, Skill.ENGINEERING, 45, 9, 5, ForgeQuality.SUPERIOR, 9, Set.of(), true),
            new StationTier(4, "exile_core:grand_assembly_table", 7, Skill.ENGINEERING, 70, 12, 6, ForgeQuality.MASTERWORK, 24,
                    Set.of("press", "arm"), true)));

    @Test
    void aBareWorkbenchIsTierOneUntilItsWorkroomAndGrindstoneStand() {
        int bench = BENCH.blockRank("exile_core:workbench");
        assertEquals(2, bench);
        assertEquals(1, BENCH.built(bench, Set.of(), false));
        assertEquals(1, BENCH.built(bench, Set.of("carpenters_table"), false), "a carpenter's table in the open is not a workroom");
        assertEquals(1, BENCH.built(bench, Set.of(), true), "a workroom with no carpenter's table");
        assertEquals(2, BENCH.built(bench, Set.of("carpenters_table"), true));
    }

    @Test
    void theGrandTableWithoutItsPressAndArmWorksOneTierLower() {
        int grand = BENCH.blockRank("exile_core:grand_assembly_table");
        assertEquals(3, BENCH.built(grand, Set.of("press"), true));
        assertEquals(4, BENCH.built(grand, Set.of("press", "arm", "storage"), true));
        assertEquals(1, BENCH.built(grand, Set.of("press", "arm"), false), "out of its workroom nothing past tier one stands");
    }

    @Test
    void upgradesInPlaceNameTheNextBlock() {
        assertEquals("exile_core:engineering_bench", BENCH.upgrade("exile_core:workbench").orElseThrow().station());
        assertEquals("exile_core:grand_assembly_table", BENCH.upgrade("exile_core:engineering_bench").orElseThrow().station());
        assertTrue(BENCH.upgrade("exile_core:grand_assembly_table").isEmpty());
        assertTrue(BENCH.upgrade("exile_core:crafting_stump").isEmpty());
    }

    @Test
    void aCrafterWorksNoHigherThanTheirAct() {
        assertEquals(4, BENCH.usable(4, 7));
        assertEquals(3, BENCH.usable(4, 6));
        assertEquals(1, BENCH.usable(4, 1));
        assertEquals(1, BENCH.usable(4, 0), "tier one is always there");
    }

    @Test
    void aRecipeNeedsTheFirstTierItsKindsAndPatternFit() {
        assertEquals(OptionalInt.of(1), BENCH.needs(3, 3));
        assertEquals(OptionalInt.of(2), BENCH.needs(3, 5), "five kinds need six places");
        assertEquals(OptionalInt.of(2), BENCH.needs(4, 5), "the engineering bench's own 4x4 at the workbench");
        assertEquals(OptionalInt.of(4), BENCH.needs(6, 2));
        assertTrue(BENCH.needs(3, 13).isEmpty());
    }

    @Test
    void gradeFallsATierPerTenLevelsShort() {
        assertEquals(ForgeQuality.MASTERWORK, BENCH.grade(4, 70));
        assertEquals(ForgeQuality.SUPERIOR, BENCH.grade(4, 65));
        assertEquals(ForgeQuality.FINE, BENCH.grade(4, 55));
        assertEquals(ForgeQuality.ROUGH, BENCH.grade(4, 0), "never below rough");
        assertEquals(ForgeQuality.PLAIN, BENCH.grade(1, 0));
    }

    @Test
    void trainingImprovesQualityWithinTheActAndEquipmentCap() {
        int grade = -1;
        for (int level : new int[]{1, 20, 45, 70, 99}) {
            int made = BENCH.grade(4,4,level).ordinal();
            assertTrue(made>=grade);
            grade=made;
        }
        assertTrue(BENCH.grade(4,4,1).ordinal()<grade);
        assertEquals(ForgeQuality.FINE, BENCH.grade(4, 2, 99), "an Act 2 crafter at a finished grand table works at tier two");
    }

    @Test
    void experienceImprovesTheExtraPieceWithoutReducingTheRecipe() {
        for (int rating : new int[]{1, 20, 45, 70, 99}) {
            double chance = 0;
            for (int level : new int[]{1, 20, 45, 70, 99}) {
                double factor=StationLadder.yieldFactor(rating,level);
                assertTrue(factor>=chance && factor<=1);
                assertEquals(level>=rating,factor==1);
                chance=factor;
            }
        }
    }

    @Test
    void strokesGrowWithTheBillAndShrinkWithTheTier() {
        assertEquals(1, BENCH.strokes(1, 4));
        assertEquals(3, BENCH.strokes(1, 9));
        assertEquals(1, BENCH.strokes(4, 20));
        assertEquals(1, BENCH.strokes(1, 0));
        assertEquals(0.3, StationLadder.extraChance(ForgeQuality.MASTERWORK), 1e-9);
        assertEquals(0, StationLadder.extraChance(ForgeQuality.PLAIN), 1e-9);
    }

    @Test
    void aLadderNeverStepsBack() {
        assertThrows(IllegalArgumentException.class, () -> new StationLadder("x", "x", List.of(
                new StationTier(1, "a", 1, Skill.CONSTRUCTION, 0, 6, 3, ForgeQuality.PLAIN, 4, Set.of(), false),
                new StationTier(2, "a", 2, Skill.CONSTRUCTION, 0, 4, 3, ForgeQuality.PLAIN, 4, Set.of(), false))));
        assertThrows(IllegalArgumentException.class, () -> new StationLadder("x", "x", List.of(
                new StationTier(2, "a", 1, Skill.CONSTRUCTION, 0, 6, 3, ForgeQuality.PLAIN, 4, Set.of(), false))));
    }

    @Test
    void aWorkroomIsEnclosedAndHoldsOneFamily() {
        assertTrue(Workroom.dedicated(true, Set.of("joinery"), "joinery"));
        assertTrue(Workroom.dedicated(true, Set.of(), "joinery"), "the station itself may be the only one");
        assertFalse(Workroom.dedicated(true, Set.of("joinery", "kitchen"), "joinery"));
        assertFalse(Workroom.dedicated(false, Set.of("joinery"), "joinery"));
    }

    // ---- Bill ----------------------------------------------------------------------------------------------

    /** Units and places as letters: a unit takes a place holding its letter, or any letter for '*'. */
    private static int[] bill(String units, String places, int... counts) {
        return Bill.assign(units.length(), counts, (u, p) -> units.charAt(u) == '*' || units.charAt(u) == places.charAt(p));
    }

    @Test
    void aBillIgnoresTheShape() {
        // three planks and two sticks, laid as two stacks: every unit served
        assertArrayEquals(new int[]{0, 0, 0, 1, 1}, bill("PPPSS", "PS", 3, 2));
        assertArrayEquals(new int[]{1, 1, 1, 0, 0}, bill("PPPSS", "SP", 2, 3));
    }

    @Test
    void aShortOrStrayTrayMakesNothing() {
        assertNull(bill("PPPSS", "PS", 2, 2), "a plank short");
        assertNull(bill("PPPSS", "PSC", 3, 2, 1), "cordage nobody asked for lies on the tray");
        assertArrayEquals(new int[]{0, 0}, bill("PP", "PS", 2, 0), "a bare place is no stray");
    }

    @Test
    void moreLaidThanOneSetNeedsIsABatchNotAStray() {
        assertArrayEquals(new int[]{0, 1}, bill("PS", "PS", 64, 64));
    }

    @Test
    void overlappingIngredientsStillFindTheirPlaces() {
        // a wildcard unit must leave the only place a named unit can use; a greedy pass would take it
        int[] got = bill("*A", "AB", 1, 1);
        assertArrayEquals(new int[]{1, 0}, got);
        assertNull(bill("AA", "AB", 1, 1), "two of A, one A laid");
    }
}
