package com.cybersicilian.exile.rules.bestiary;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class PlantNamesTest {
    static final PlantNames HERBARIUM = new PlantNames(Map.of(
            "minecraft:oak_sapling", "Quercus robur",
            "minecraft:dark_oak_sapling", "Quercus velutina",
            "minecraft:birch_log", "Betula pendula",
            "minecraft:poppy", "Papaver rhoeas",
            "dynamictrees:oak_seed", "Quercus robur",
            "dtterralith:jacaranda_seed", "Jacaranda mimosifolia",
            "bloomingnature:aspen_sapling", "Populus tremula",
            "crabbersdelight:palm_sapling", "Cocos nucifera",
            "exile_core:palm_seed", "Phoenix dactylifera"));

    @Test
    void theHerbariumsOwnIdsComeFirst() {
        assertEquals("Quercus robur", HERBARIUM.taxon("minecraft:oak_sapling"));
        assertEquals("Papaver rhoeas", HERBARIUM.taxon("minecraft:potted_poppy"));
    }

    @Test
    void everyPartOfATreeCarriesItsName() {
        for (String id : new String[] {"minecraft:oak_leaves", "minecraft:oak_log", "minecraft:stripped_oak_wood",
                "minecraft:potted_oak_sapling", "dynamictrees:oak_branch", "dynamictrees:stripped_oak_branch",
                "dynamictrees:oak_undergrowth_leaves"}) {
            assertEquals("Quercus robur", HERBARIUM.taxon(id), id);
        }
        assertEquals("Quercus velutina", HERBARIUM.taxon("minecraft:dark_oak_leaves"), "the longer stem, not oak's");
    }

    @Test
    void wrappedStemsFindTheirTree() {
        assertEquals("Jacaranda mimosifolia", HERBARIUM.taxon("dtterralith:dark_oak_jacaranda_leaves"), "own namespace first");
        assertEquals("Quercus velutina", HERBARIUM.taxon("dtterralith:dark_oak_canopy_leaves"), "a shape word after vanilla's tree");
        assertEquals("Quercus robur", HERBARIUM.taxon("chipped:bundled_oak_log"), "a variant word before vanilla's tree");
        assertEquals("Betula pendula", HERBARIUM.taxon("quark:hollow_birch_log"));
    }

    @Test
    void anotherModsTreeByItsOnlyName() {
        assertEquals("Populus tremula", HERBARIUM.taxon("exile_core:aspen_branch"));
        assertEquals("Phoenix dactylifera", HERBARIUM.taxon("exile_core:palm_leaves"), "own namespace before anywhere");
        assertNull(HERBARIUM.taxon("spawn:palm_log"), "two palms: no guess");
    }

    @Test
    void worksAndNonPartsStayUnnamed() {
        assertNull(HERBARIUM.taxon("minecraft:oak_planks"));
        assertNull(HERBARIUM.taxon("minecraft:stone"));
        assertNull(HERBARIUM.taxon("minecraft:_log"));
    }
}
