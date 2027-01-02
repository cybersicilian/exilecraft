package com.cybersicilian.exile.rules.spellcraft;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OvercastTest {
    @Test void onlyExactlyOneAboveTheChannelingCap() {
        assertFalse(Overcast.admits(1, 1));
        assertTrue(Overcast.admits(1, 2));
        assertFalse(Overcast.admits(1, 3));
        assertTrue(Overcast.admits(12, 2));
        assertTrue(Overcast.admits(13, 3));
        assertFalse(Overcast.admits(13, 2));
        assertTrue(Overcast.admits(85, 9));
        assertFalse(Overcast.admits(97, 9));
        assertFalse(Overcast.admits(0, 2));
        assertFalse(Overcast.admits(1, 10));
    }

    @Test void checksTheShapedShotWithoutClampingExcessRaisers() {
        var first = new Shot.Leaf(new Card.Sentence(1, 0, Set.of(School.ICE)));
        var twin = new Shot.Together(List.of(first, first), true);
        assertTrue(Overcast.admits(1, twin));
        assertFalse(Overcast.admits(1, new Shot.Together(List.of(twin, first), true)));
        var ninth = new Shot.Leaf(new Card.Named("test:ninth", School.FIRE, 4, false));
        assertFalse(Overcast.admits(85, new Shot.Together(List.of(ninth, first), true)));
    }
}
