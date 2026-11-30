package com.cybersicilian.exile.rules.hunt;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Pos;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WardTest {
    static final String ZOMBIE = "minecraft:zombie";
    static final String SPIDER = "minecraft:spider";

    @Test
    void aMountedTrophyWardsItsSpeciesOnly() {
        Ward w = new Ward();
        assertFalse(w.wards(ZOMBIE));
        w.mount(ZOMBIE, new Pos(0, 64, 0));
        assertTrue(w.wards(ZOMBIE));
        assertFalse(w.wards(SPIDER));
        assertEquals(Set.of(ZOMBIE), w.species());
    }

    @Test
    void theWardHoldsWhileAnyTrophyOfTheSpeciesHangs() {
        Ward w = new Ward();
        Pos a = new Pos(0, 64, 0), b = new Pos(10, 64, 0);
        w.mount(ZOMBIE, a);
        w.mount(ZOMBIE, b);
        assertEquals(Optional.of(ZOMBIE), w.unmount(a));
        assertTrue(w.wards(ZOMBIE), "one zombie trophy still hangs");
        w.unmount(b);
        assertFalse(w.wards(ZOMBIE));
        assertTrue(w.isEmpty());
        assertEquals(Optional.empty(), w.unmount(b), "taking down an empty spot is a no-op");
    }

    @Test
    void mountingOverATrophyReplacesIt() {
        Ward w = new Ward();
        Pos a = new Pos(1, 2, 3);
        w.mount(ZOMBIE, a);
        w.mount(SPIDER, a);
        assertFalse(w.wards(ZOMBIE));
        assertTrue(w.wards(SPIDER));
        assertEquals(Optional.of(SPIDER), w.at(a));
    }

    @Test
    void nearLooksOnlyAtThatSpeciesWithinTheRadius() {
        Ward w = new Ward();
        w.mount(ZOMBIE, new Pos(0, 64, 0));
        w.mount(SPIDER, new Pos(100, 64, 0));
        assertTrue(w.near(ZOMBIE, new Pos(16, 64, 0), Ward.REVEAL_RADIUS), "16 blocks away is in range");
        assertFalse(w.near(ZOMBIE, new Pos(12, 64, 12), Ward.REVEAL_RADIUS), "about 17 blocks diagonally is not");
        assertFalse(w.near(SPIDER, new Pos(0, 64, 0), Ward.REVEAL_RADIUS), "another species' trophy does not count");
        assertFalse(w.near("minecraft:creeper", new Pos(0, 64, 0), Ward.REVEAL_RADIUS));
    }
}
