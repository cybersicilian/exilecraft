package com.cybersicilian.exile.rules.stack;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Protects true x4 and the unstackable-item invariant independently of Minecraft. */
class StackSizesTest {
    @Test
    void preservesUnstackableDefaults() {
        assertEquals(1, StackSizes.defaultSize(1));
    }

    @Test
    void quadruplesEveryStackableDefaultWithoutACapAt99() {
        for (int original = 2; original <= 64; original++) {
            assertEquals(original * 4, StackSizes.defaultSize(original));
        }
        assertEquals(64, StackSizes.defaultSize(16));
        assertEquals(StackSizes.MAX, StackSizes.defaultSize(64));
        assertEquals(396, StackSizes.defaultSize(99));
    }

    @Test
    void cannotSilentlyOverflow() {
        assertThrows(ArithmeticException.class, () -> StackSizes.defaultSize(Integer.MAX_VALUE));
    }
}
