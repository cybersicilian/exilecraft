package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Naming a tag from the hand (#897). */
class NamingTest {
    @Test
    void cleansTrimsAndCaps() {
        assertEquals(Optional.of("Bessie"), Naming.clean("  Bessie \n"));
        assertEquals(Optional.of("cBad name"), Naming.clean("\u00a7cBad\u0007 name"), "the section sign and control codes go");
        assertEquals(Naming.MAX_LENGTH, Naming.clean("x".repeat(80)).orElseThrow().length());
    }

    @Test
    void blankClears() {
        assertTrue(Naming.clean("   ").isEmpty());
        assertTrue(Naming.clean("").isEmpty());
        assertTrue(Naming.clean(null).isEmpty());
    }
}
