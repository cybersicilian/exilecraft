package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.genome.Mutation;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MutationTest {
    private final Mutation m = new Mutation("meadow", "forest", "wildwood", 0.1, List.of("biome:forest", "humid"));

    private static Random rolling(double v) {
        return new Random() {
            @Override public double nextDouble() { return v; }
        };
    }

    @Test void parentsAreUnordered() {
        assertTrue(m.matches("forest", "meadow"));
        assertFalse(m.matches("meadow", "meadow"));
    }

    @Test void unmetConditionsAreListedAndBlockTheTry() {
        assertEquals(List.of("humid"), m.unmet(Set.of("biome:forest")));
        assertEquals(Optional.empty(), m.attempt(Set.of("biome:forest"), 50, rolling(0)));
    }

    @Test void visibleOnlyAfterBothParentsSeen() {
        assertFalse(m.visible(Set.of("meadow")));
        assertTrue(m.visible(Set.of("meadow", "forest")));
    }

    @Test void badLuckFloorGuaranteesTheTenthTry() {
        Set<String> met = Set.of("biome:forest", "humid");
        assertEquals(Optional.empty(), m.attempt(met, 0, rolling(0.999)));
        assertEquals(Optional.of("wildwood"), m.attempt(met, 9, rolling(0.999)));
    }
}
