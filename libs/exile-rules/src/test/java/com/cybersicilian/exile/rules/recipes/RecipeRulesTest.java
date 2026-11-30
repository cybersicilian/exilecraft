package com.cybersicilian.exile.rules.recipes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RecipeRulesTest {
    private record Case(String id, String type, String output, String expect) {}

    private static List<String> lines() throws IOException {
        try (InputStream in = RecipeRulesTest.class.getResourceAsStream("/recipe_rules_cases.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .map(String::trim).filter(l -> !l.isEmpty() && !l.startsWith("#")).toList();
        }
    }

    private static String orNull(String s) { return "-".equals(s) ? null : s; }

    @Test
    void sharedCasesHold() throws IOException {
        Map<String, List<String>> lists = Map.of("remove", new ArrayList<>(), "keep", new ArrayList<>(),
                "remove_types", new ArrayList<>(), "remove_outputs", new ArrayList<>());
        List<Case> cases = new ArrayList<>();
        for (String line : lines()) {
            String[] f = line.split("\\s+");
            if (f[0].equals("case")) cases.add(new Case(f[1], orNull(f[2]), orNull(f[3]), f[4]));
            else lists.get(f[0]).add(f[1]);
        }
        RecipeRules rules = RecipeRules.of(List.of(new RecipeRules.Spec(lists.get("remove"), lists.get("keep"),
                lists.get("remove_types"), lists.get("remove_outputs"))));
        assertFalse(cases.isEmpty());
        for (Case c : cases) {
            String got = rules.removesById(c.id()) ? "id"
                    : rules.removesParsed(c.id(), c.type(), c.output()) ? "parsed" : "kept";
            assertEquals(c.expect(), got, c.toString());
        }
    }

    @Test
    void filesMergeAndKeepWinsAcrossFiles() {
        RecipeRules rules = RecipeRules.of(List.of(
                new RecipeRules.Spec(List.of("m:*"), List.of(), List.of(), List.of()),
                new RecipeRules.Spec(List.of(), List.of("m:saved"), List.of(), List.of())));
        assertTrue(rules.removesById("m:gone"));
        assertFalse(rules.removesById("m:saved"));
        assertFalse(rules.hasParsedRules());
    }

    @Test
    void noRulesRemoveNothing() {
        assertFalse(RecipeRules.NONE.removesById("minecraft:stick"));
        assertFalse(RecipeRules.NONE.removesParsed("minecraft:stick", "minecraft:crafting_shaped", "minecraft:stick"));
    }
}
