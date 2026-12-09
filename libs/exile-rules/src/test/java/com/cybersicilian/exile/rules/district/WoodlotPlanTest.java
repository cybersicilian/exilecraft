package com.cybersicilian.exile.rules.district;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.district.WoodlotPlan.Tree;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class WoodlotPlanTest {
    private static final String OAK = "minecraft:oak_log", BIRCH = "minecraft:birch_log";

    @Test
    void grownTreesFallNearestFirstAndYoungOnesStand() {
        Tree far = new Tree(10, 64, 0, OAK, 6), near = new Tree(2, 64, 0, OAK, 5), young = new Tree(1, 64, 0, OAK, 2);
        assertEquals(List.of(near, far), WoodlotPlan.fell(List.of(far, near, young), 1, 0, 0));
    }

    @Test
    void eightTreesOfASpeciesKeepTheirBiggestAsTheSeedTree() {
        List<Tree> trees = new ArrayList<>();
        for (int i = 0; i < 7; i++) trees.add(new Tree(i, 64, 0, OAK, 5));
        Tree biggest = new Tree(20, 64, 0, OAK, 9);
        trees.add(biggest);
        List<Tree> felled = WoodlotPlan.fell(trees, 1, 0, 0);
        assertEquals(7, felled.size());
        assertTrue(!felled.contains(biggest));
    }

    @Test
    void youngTreesCountTowardTheSeedTree() {
        List<Tree> trees = new ArrayList<>();
        for (int i = 0; i < 6; i++) trees.add(new Tree(i, 64, 0, BIRCH, 1));
        trees.add(new Tree(10, 64, 0, BIRCH, 5));
        trees.add(new Tree(11, 64, 0, BIRCH, 7));
        assertEquals(List.of(new Tree(10, 64, 0, BIRCH, 5)), WoodlotPlan.fell(trees, 1, 0, 0));
    }

    @Test
    void giantTreesWaitForTradeLevelThree() {
        Tree giant = new Tree(0, 64, 0, "exile_wilderness:redwood_log", 120);
        assertEquals(List.of(), WoodlotPlan.fell(List.of(giant), 2, 0, 0));
        assertEquals(List.of(giant), WoodlotPlan.fell(List.of(giant), 3, 0, 0));
    }
}
