package com.cybersicilian.exile_core.client.perf;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PackedMapTest {
    private static final Gson JSON = new Gson();
    private static final TypeToken<Map<String, Rule>> RULES = new TypeToken<>() {};

    static final class Rule {
        String display;
        float amount = -0f;
        List<JsonElement> nested = new ArrayList<>();
    }

    @Test void independentAndOrdered() throws IOException {
        Map<String, Rule> live = new LinkedHashMap<>();
        for (int i = 0; i < 1100; i++) {
            var rule = new Rule();
            rule.display = i % 17 == 0 ? "🌿 & <火> \u00a7a" : null;
            rule.amount = i == 0 ? Float.MIN_VALUE : i * -0.0f;
            rule.nested.add(JsonParser.parseString("[4.25,true,null,{}]"));
            live.put("local:example/" + i, rule);
        }
        live.put("absent", null);
        var snapshot = new PackedMap<>(JSON, RULES, live);
        Map<String, Rule> reference = JSON.fromJson(JSON.toJsonTree(live, RULES.getType()), RULES);
        live.get("local:example/0").nested.clear();
        live.clear();
        assertEquals(JSON.toJson(reference, RULES.getType()), JSON.toJson(snapshot, RULES.getType()));
        assertEquals(1100, snapshot.size());
        assertNotNull(snapshot.remove("local:example/1"));
        assertFalse(snapshot.containsKey("local:example/1"));
        snapshot.put("late", new Rule());
        assertFalse(live.containsKey("late"));
        assertEquals(1100, snapshot.entrySet().size());
    }

    @Test void reportsUnencodableInputSoTheCallerCanUseTheOriginalCopy() {
        var bad = new Rule();
        bad.display = String.valueOf((char) 0xd800);
        assertThrows(IOException.class, () -> new PackedMap<>(JSON, RULES, Map.of("bad", bad)));
    }
}
