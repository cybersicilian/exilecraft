package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.economy.Appetite;
import com.cybersicilian.exile.rules.economy.Provisioning;
import com.cybersicilian.exile_commons.economy.ShortWord;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Which shortage a townsperson names when talked to, and in what words (#2124). */
class ShortWordTest {
    static final Appetite COLD_MINER = new Appetite(Map.of(
            "fuel", new Appetite.Portion(0.2, Appetite.Kind.NEED),
            "drink", new Appetite.Portion(0.1, Appetite.Kind.WANT),
            "tools", new Appetite.Portion(0.05, Appetite.Kind.NEED)));

    static Provisioning.Day day(Map<String, Double> met) {
        return new Provisioning.Day(Map.of(), met);
    }

    @Test
    void aColdTownWithNoFuelSaysSoWithItsDays() {
        var line = ShortWord.of(COLD_MINER, day(Map.of("fuel", 0.0, "drink", 1.0)), Map.of("fuel", 2)).orElseThrow();
        assertEquals("fuel", line.good());
        assertEquals("exile_commons.talk.short.none_days", line.key());
        assertEquals(2, line.days());
    }

    @Test
    void aFirstShortDayLeavesTheDaysOut() {
        var line = ShortWord.of(COLD_MINER, day(Map.of("fuel", 0.0)), Map.of()).orElseThrow();
        assertEquals("exile_commons.talk.short.none", line.key());
        assertEquals(1, line.days());
    }

    @Test
    void someButNotEnoughIsLow() {
        var line = ShortWord.of(COLD_MINER, day(Map.of("fuel", 0.4)), Map.of("fuel", 1)).orElseThrow();
        assertEquals("exile_commons.talk.short.low", line.key());
    }

    @Test
    void aNeedComesBeforeAWorseMetWant() {
        var line = ShortWord.of(COLD_MINER, day(Map.of("fuel", 0.5, "drink", 0.0)), Map.of()).orElseThrow();
        assertEquals("fuel", line.good());
    }

    @Test
    void theWorstNeedIsNamed() {
        var line = ShortWord.of(COLD_MINER, day(Map.of("fuel", 0.5, "tools", 0.1)), Map.of()).orElseThrow();
        assertEquals("tools", line.good());
    }

    @Test
    void enoughOrNotTheirsSaysNothing() {
        assertTrue(ShortWord.of(COLD_MINER, day(Map.of("fuel", 0.7, "drink", 0.9)), Map.of()).isEmpty());
        assertTrue(ShortWord.of(COLD_MINER, day(Map.of("ore", 0.0)), Map.of()).isEmpty(), "ore is not in their appetite");
        assertTrue(ShortWord.of(Appetite.NONE, day(Map.of("fuel", 0.0)), Map.of()).isEmpty());
    }
}
