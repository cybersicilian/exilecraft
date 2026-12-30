package com.cybersicilian.exile_core.character;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Run the actual pack's conditions without a Minecraft world. The event adapters need paired trials. */
class FlawTriggerTest {
    private Map<String, FlawTrigger> roster() throws IOException {
        var rules = new LinkedHashMap<String, FlawTrigger>();
        try (var stream = getClass().getResourceAsStream("/data/exile_core/exile/characters/flaws.json")) {
            assertNotNull(stream);
            var data = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var row : data.getAsJsonArray("flaws")) {
                JsonObject flaw = row.getAsJsonObject();
                if (!flaw.has("trigger")) continue;
                String id = flaw.get("id").getAsString();
                assertNull(rules.put(id, FlawTrigger.read(flaw.getAsJsonObject("trigger"))), id);
            }
        }
        return rules;
    }

    @Test void eachConditionCanTriggerAndEveryRequirementMatters() throws IOException {
        var rules = roster();
        assertTrue(rules.size() >= 324);
        rules.forEach((id, rule) -> {
            var active = new HashSet<String>();
            for (var group : rule.when().need()) active.add(group.iterator().next());
            for (var event : FlawTrigger.Action.values()) {
                assertEquals(event == rule.action(), rule.matches(event, active::contains), id);
            }
            for (var group : rule.when().need()) {
                var inactive = new HashSet<>(active);
                inactive.removeAll(group);
                assertFalse(rule.matches(rule.action(), inactive::contains), id);
                for (String alternative : group) {
                    inactive.add(alternative);
                    assertTrue(rule.matches(rule.action(), inactive::contains), id);
                    inactive.remove(alternative);
                }
            }
            for (String support : rule.when().never()) {
                active.add(support);
                assertFalse(rule.matches(rule.action(), active::contains), id);
                active.remove(support);
            }
        });
    }

    @Test void aCostMustMatterDuringItsActivity() throws IOException {
        var rules = roster();
        for (var entry : rules.entrySet()) {
            var rule = entry.getValue();
            switch (rule.action()) {
                case PLACE, BREAK -> assertFalse(java.util.Set.of(FlawTrigger.Cost.WEAK, FlawTrigger.Cost.LAG)
                        .contains(rule.cost()), entry.getKey());
                case WAKE -> assertTrue(java.util.Set.of(FlawTrigger.Cost.RATIONS, FlawTrigger.Cost.STRAIN,
                        FlawTrigger.Cost.FATIGUE, FlawTrigger.Cost.SLOW, FlawTrigger.Cost.MARK)
                        .contains(rule.cost()), entry.getKey());
                case HIT, HURT -> assertNotEquals(FlawTrigger.Cost.FATIGUE, rule.cost(), entry.getKey());
                default -> {}
            }
        }
        assertEquals(FlawTrigger.Cost.REACH, rules.get("measure_twice").cost());
        assertEquals(FlawTrigger.Cost.LAG, rules.get("hesitation").cost());
        assertEquals(120, rules.get("bedroll_oath").lastingTicks());
        assertEquals(600, rules.get("bowl_ritual").lastingTicks());
        assertEquals(1200, rules.get("night_sweats").lastingTicks());
        assertEquals(12, rules.get("heavy_beams").calories());
        assertEquals(40, rules.get("dry_crust").calories());
        assertEquals(80, rules.get("stone_pillow").calories());
    }

    @Test void slowReloadPricesTheShotEvenOnAMiss() throws IOException {
        var rule = roster().get("slow_reload");
        assertEquals(FlawTrigger.Cost.RELOAD, rule.cost());
        assertTrue(rule.matches(FlawTrigger.Action.SHOT, "off"::equals));
        assertFalse(rule.matches(FlawTrigger.Action.SHOT, s -> false));
        assertFalse(rule.matches(FlawTrigger.Action.HIT, "off"::equals));
        assertFalse(FlawTrigger.fires(false, false, 20));
        assertFalse(FlawTrigger.fires(true, false, 2));
        assertTrue(FlawTrigger.fires(true, false, 3));
        assertTrue(FlawTrigger.fires(true, true, 1));
        assertFalse(FlawTrigger.fires(true, true, -1));
    }

    @Test void soloPlayersCanAdaptWithoutAnotherPlayer() throws IOException {
        var rules = roster();
        var alone = java.util.Set.of("alone");
        assertTrue(rules.get("family_supper").matches(FlawTrigger.Action.EAT, alone::contains));
        assertTrue(rules.get("white_flag").matches(FlawTrigger.Action.HURT, alone::contains));
        assertFalse(rules.get("family_supper").matches(FlawTrigger.Action.EAT,
                java.util.Set.of("alone", "worktable")::contains));
        assertFalse(rules.get("white_flag").matches(FlawTrigger.Action.HURT,
                java.util.Set.of("alone", "sneak")::contains));
    }

    @Test void eitherSupportAllowsStudy() throws IOException {
        var rule = roster().get("dyslexia");
        assertEquals(FlawTrigger.Cost.STUDY, rule.cost());
        assertTrue(rule.matches(FlawTrigger.Action.READ, key -> false));
        assertFalse(rule.matches(FlawTrigger.Action.READ, "reference"::equals));
        assertFalse(rule.matches(FlawTrigger.Action.READ, "reread"::equals));
    }
}
