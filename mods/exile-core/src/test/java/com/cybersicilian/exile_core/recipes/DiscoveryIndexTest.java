package com.cybersicilian.exile_core.recipes;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class DiscoveryIndexTest {
    @Test void releaseOnlyMatchingVariantsInSourceOrder() {
        var waiting = new DiscoveryIndex();
        var iron = ResourceLocation.parse("test:iron");
        waiting.deferItem(iron, 0);
        waiting.deferItem(iron, 79);
        waiting.defer("fluid:test:iron", 50);
        waiting.defer("test:iron", 2);
        waiting.release(List.of("test:iron", "test:iron"));
        assertEquals(0, waiting.poll());
        assertEquals(2, waiting.poll());
        assertEquals(79, waiting.poll());
        assertFalse(waiting.pending());
        waiting.release(List.of("fluid:test:iron"));
        assertEquals(50, waiting.poll());
        assertFalse(waiting.pending());
    }

    @Test void countChangesAndRemovedInputsRevisitOnlyDependentRecipes() {
        var inputs = new RecipeInputs();
        for (int i = 0; i < 10000; i++) inputs.uses(i, "test:" + i);
        inputs.uses(11, "test:5");
        inputs.broad(90);
        inputs.changed(Map.of("test:3", 4, "test:5", 8, "test:6", 1),
                Map.of("test:3", 4, "test:5", 9, "test:12", 1));
        for (int i : new int[]{5, 6, 11, 12, 90}) assertEquals(i, inputs.poll());
        assertFalse(inputs.pending());
    }

    @Test void repeatedEditsBeforeNextFrameDeduplicateWork() {
        var inputs = new RecipeInputs();
        inputs.uses(8, "tin");
        inputs.uses(8, "copper");
        inputs.changed(Map.of(), Map.of("tin", 1));
        inputs.changed(Map.of("tin", 1), Map.of("copper", 1));
        assertEquals(8, inputs.poll());
        assertFalse(inputs.pending());
    }
}
