package com.cybersicilian.exile.rules.bestiary;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class KinshipTest {
    @Test
    void aTreeIsKnownByItsLeavesAndLog() {
        assertEquals(Map.of("a:oak_leaves", "oak", "a:oak_log", "oak", "a:stripped_oak_log", "oak"),
                Kinship.parts(Map.of("a:oak_sapling", "oak"), List.of("a:oak_sapling", "a:oak_leaves", "a:oak_log", "a:stripped_oak_log", "a:oak_planks", "b:oak_leaves")));
    }

    @Test
    void aBlockOrCarpetIsOnlyOfThePlantItself() {
        assertEquals(Map.of("a:fen_moss_carpet", "moss", "a:dead_horn_coral_fan", "coral"),
                Kinship.parts(Map.of("a:fen_moss", "moss", "a:horn_coral", "coral", "a:slime_sapling", "slime"), List.of("a:fen_moss_carpet", "a:dead_horn_coral_fan", "a:slime_block")));
    }

    @Test
    void aNameTwoPlantsShareIsNeithers() {
        assertEquals(Map.of(), Kinship.parts(Map.of("a:palm_sapling", "date", "a:palm_log", "coconut"), List.of("a:palm_leaves")));
    }

    @Test
    void nearnessIsTheRanksSharedFromTheTop() {
        assertEquals(3, Kinship.shared(List.of("Plantae", "Liliopsida", "Poales", "Poaceae"), List.of("Plantae", "Liliopsida", "Poales", "Typhaceae")));
        assertEquals(0, Kinship.shared(List.of(), List.of("Plantae")));
    }
}
