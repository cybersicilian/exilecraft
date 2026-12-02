package com.cybersicilian.exile.rules.bestiary;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.bestiary.Drops.Drop;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DropsTest {
    private static List<Drop> read(String json) { return Drops.read(json, id -> ""); }

    @Test
    void theZombieTable() {
        List<Drop> drops = read("""
                {"type": "minecraft:entity", "pools": [
                  {"rolls": 1.0, "entries": [{"type": "minecraft:item", "name": "minecraft:rotten_flesh",
                    "functions": [{"function": "minecraft:set_count", "add": false,
                                   "count": {"type": "minecraft:uniform", "min": 0.0, "max": 2.0}}]}]},
                  {"rolls": 1.0, "conditions": [{"condition": "minecraft:killed_by_player"},
                     {"condition": "minecraft:random_chance_with_enchanted_bonus", "unenchanted_chance": 0.03}],
                   "entries": [{"type": "minecraft:item", "name": "minecraft:iron_ingot"},
                               {"type": "minecraft:item", "name": "minecraft:carrot"}]}]}
                """);
        assertEquals(new Drop("minecraft:rotten_flesh", 0, 2, 1), drops.get(0));
        assertEquals("minecraft:iron_ingot", drops.get(1).item());
        assertEquals(0.015, drops.get(1).chance(), 1e-9);
        assertEquals(3, drops.size());
    }

    @Test
    void weightsRollsAndGroups() {
        List<Drop> drops = read("""
                {"pools": [{"rolls": 2.0, "entries": [
                   {"type": "minecraft:item", "name": "a:rare", "weight": 1},
                   {"type": "minecraft:empty", "weight": 3}]},
                  {"rolls": 1.0, "entries": [{"type": "minecraft:alternatives", "children": [
                     {"type": "minecraft:item", "name": "a:cooked", "conditions": [{"condition": "a:on_fire"}]},
                     {"type": "minecraft:item", "name": "a:raw"}]}]}]}
                """);
        assertEquals(1 - 0.75 * 0.75, drops.get(0).chance(), 1e-9);
        assertEquals(List.of("a:rare", "a:cooked", "a:raw"), drops.stream().map(Drop::item).toList());
    }

    @Test
    void nestedTablesAreFollowedAndLoopsEnd() {
        Map<String, String> tables = Map.of("a:bones", """
                {"pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "a:bone"},
                                                     {"type": "minecraft:loot_table", "value": "a:bones"}]}]}
                """);
        List<Drop> drops = Drops.read("""
                {"pools": [{"rolls": 1, "entries": [{"type": "minecraft:loot_table", "value": "a:bones"}]}]}
                """, id -> tables.getOrDefault(id, ""));
        assertEquals(List.of("a:bone"), drops.stream().map(Drop::item).toList());
        assertEquals(0.5, drops.get(0).chance(), 1e-9);
    }

    @Test
    void anEmptyTableDropsNothing() {
        assertEquals(List.of(), read("{\"type\": \"minecraft:entity\"}"));
    }
}
