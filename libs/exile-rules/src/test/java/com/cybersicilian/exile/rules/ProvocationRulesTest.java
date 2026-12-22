package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.ProvocationRules.Outcome;
import com.cybersicilian.exile.rules.ProvocationRules.Row;
import com.cybersicilian.exile.rules.ProvocationRules.Step;
import com.cybersicilian.exile.rules.ProvocationRules.Tracker;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProvocationRulesTest {
    private static final Row FELLING = new Row("felling", 1, 48, 64, 12000, "creak",
            List.of("exile_wilderness:larvikite_golem", "minecraft:iron_golem"), 1, "");
    private static final Row OVER_HUNTING = new Row("over_hunting", 1, 10, 14, 12000, "prowl",
            List.of("exile_frontier:stormhound", "minecraft:ravager"), 1, "");
    private static final Row DEEP_DRILLING = new Row("deep_drilling", 6, 8, 12, 12000, "tremor",
            List.of("minetorio:medium_biter", "minecraft:silverfish"), 3, "complicated_bees:royal_jelly");

    @Test
    void everyProvocationRowWarnsThenSpawnsAndHonoursCooldown() {
        long region = 17L;
        for (Row row : List.of(FELLING, OVER_HUNTING, DEEP_DRILLING)) {
            Tracker tracker = new Tracker();
            int act = row.minAct();
            // Just below warnAt -> quiet
            Step early = tracker.record(region, row, row.warnAt() - 1, act, 100L);
            assertEquals(Outcome.QUIET, early.outcome());

            // Cross warnAt -> warn
            Step warned = tracker.record(region, row, 1, act, 110L);
            assertEquals(Outcome.WARN, warned.outcome());
            assertEquals(row.warningCue(), warned.row().warningCue());

            // Cross spawnAt -> spawn, counter resets to 0
            Step spawned = tracker.record(region, row, row.spawnAt() - row.warnAt(), act, 120L);
            assertEquals(Outcome.SPAWN, spawned.outcome());
            assertEquals(0, tracker.count(region, row.id()));

            // Within cooldown -> quiet even with huge delta
            Step cooled = tracker.record(region, row, row.spawnAt(), act, 500L);
            assertEquals(Outcome.QUIET, cooled.outcome());
        }
    }

    @Test
    void deepDrillingRequiresActSix() {
        Tracker tracker = new Tracker();
        assertEquals(Outcome.QUIET, tracker.record(5L, DEEP_DRILLING, 20, 5, 100L).outcome());
        assertEquals(0, tracker.count(5L, DEEP_DRILLING.id()));
        assertEquals(Outcome.WARN, tracker.record(5L, DEEP_DRILLING, 8, 6, 120L).outcome());
        assertEquals(Outcome.SPAWN, tracker.record(5L, DEEP_DRILLING, 4, 6, 140L).outcome());
    }
    @Test
    void largeStepsWarnFirstAndSpeciesHaveIndependentCounters() {
        Tracker tracker = new Tracker();
        assertEquals(Outcome.WARN, tracker.record(1, OVER_HUNTING, "sheep", 100, 1, 0).outcome());
        assertEquals(Outcome.QUIET, tracker.record(1, OVER_HUNTING, "cow", 1, 1, 1).outcome());
        assertEquals(Outcome.SPAWN, tracker.record(1, OVER_HUNTING, "sheep", 1, 1, 2).outcome());
        assertEquals(1, tracker.count(1, "cow"));
    }

}
