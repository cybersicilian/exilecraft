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

    @Test void eitherSupportAllowsStudy() throws IOException {
        var rule = roster().get("dyslexia");
        assertEquals(FlawTrigger.Cost.STUDY, rule.cost());
        assertTrue(rule.matches(FlawTrigger.Action.READ, key -> false));
        assertFalse(rule.matches(FlawTrigger.Action.READ, "reference"::equals));
        assertFalse(rule.matches(FlawTrigger.Action.READ, "reread"::equals));
    }
}
