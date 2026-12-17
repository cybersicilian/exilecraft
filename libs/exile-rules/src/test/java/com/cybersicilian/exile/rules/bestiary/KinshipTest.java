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
    void aStemIsAFungusTreesLogAndABushsStalk() {
        assertEquals(Map.of("a:stripped_warped_stem", "warped", "a:warped_hyphae", "warped", "a:berry_bush_stem", "berry"),
                Kinship.parts(Map.of("a:warped_stem", "warped", "a:berry_bush", "berry"), List.of("a:stripped_warped_stem", "a:warped_hyphae", "a:berry_bush_stem", "a:mushroom_stem")));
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
    void aLookTeachesTheOnePageAmongItsSet() {
        assertEquals(Map.of("c:droopy_vine", "vine", "c:angry_tuff", "tuff"), Kinship.looks(Map.of("a:vine", "vine", "a:tuff", "tuff"),
                List.of(List.of("a:vine", "c:droopy_vine"), List.of("c:angry_tuff", "a:tuff"), List.of("a:oak_door", "c:barred_oak_door"))));
    }

    @Test
    void aSetOfTwoPagesOrALookInTwoSetsIsNeithers() {
        Map<String, String> known = Map.of("a:chalk", "chalk", "a:marble", "marble");
        assertEquals(Map.of(), Kinship.looks(known, List.of(List.of("a:chalk", "a:marble", "c:pale_tiles"))));
        assertEquals(Map.of("c:marble_tiles", "marble"),
                Kinship.looks(known, List.of(List.of("a:chalk", "c:pale_tiles"), List.of("a:marble", "c:pale_tiles", "c:marble_tiles"))));
    }

    @Test
    void nearnessIsTheRanksSharedFromTheTop() {
        assertEquals(3, Kinship.shared(List.of("Plantae", "Liliopsida", "Poales", "Poaceae"), List.of("Plantae", "Liliopsida", "Poales", "Typhaceae")));
        assertEquals(0, Kinship.shared(List.of(), List.of("Plantae")));
    }
}
