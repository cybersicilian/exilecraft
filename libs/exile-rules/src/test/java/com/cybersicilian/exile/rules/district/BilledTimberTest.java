package com.cybersicilian.exile.rules.district;

import com.cybersicilian.exile.rules.district.WoodlotPlan.Tree;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BilledTimberTest {
    @Test void cutOnlyTheRightWoodAndLeaveTheBiggestSeedTreeAndAllSaplings() {
        List<Tree> trees = new ArrayList<>();
        trees.add(new Tree(0, 0, 0, "oak", 5));
        trees.add(new Tree(1, 0, 0, "birch", 11));
        trees.add(new Tree(2, 0, 0, "birch", 3));
        for (int i = 3; i <= 8; i++) trees.add(new Tree(i, 0, 0, "birch", 6));
        assertEquals(trees.getFirst(), WoodlotPlan.fell(trees, 1, 0, 0).getFirst());
        assertEquals(trees.subList(3, 9), WoodlotPlan.fell(trees, 1, 0, 0, Set.of("birch")));
        assertTrue(WoodlotPlan.fell(trees, 1, 0, 0, Set.of("spruce")).isEmpty());
    }
}
