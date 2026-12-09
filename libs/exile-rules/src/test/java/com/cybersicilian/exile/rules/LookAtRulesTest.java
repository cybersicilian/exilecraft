package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.LookAtRules.Line;
import com.cybersicilian.exile.rules.LookAtRules.Need;
import com.cybersicilian.exile.rules.LookAtRules.Show;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LookAtRulesTest {
    static final Line HEALTH = skill("minecraft:entity_health", "hunting 10", "observation 20");
    static final Line AE2 = skill("ae2:*", "engineering 20", "observation 70");
    static final Line REST = skill("*", "observation 1");

    static Line skill(String pattern, String... needs) {
        return new Line(pattern, Show.SKILL, List.of(needs).stream().map(Need::parse).toList(), "item:minecraft:wheat");
    }

    static LookAtRules rules() {
        return LookAtRules.of(List.of("jade:object_name"), List.of("jade:*"), List.of(HEALTH, AE2, REST),
                Need.parse("observation 99"));
    }

    static BitSet known(Map<String, Integer> levels, double ease) {
        return rules().known(s -> levels.getOrDefault(s, 0), ease);
    }

    @Test
    void anIdTakesItsOwnEntryThenItsNamespaceThenTheCatchAll() {
        LookAtRules r = rules();
        assertEquals(0, r.match("jade:object_name"));
        assertEquals(1, r.match("jade:mod_name"));
        assertEquals(2, r.match("minecraft:entity_health"));
        assertEquals(3, r.match("ae2:crafting"));
        assertEquals(4, r.match("supplementaries:jar"));
    }

    @Test
    void withoutACatchAllAnUncoveredIdIsAlwaysShown() {
        LookAtRules r = LookAtRules.of(List.of(), List.of(), List.of(HEALTH), null);
        assertEquals(-1, r.match("supplementaries:jar"));
    }

    @Test
    void aNewcomerReadsOnlyTheAlwaysLines() {
        BitSet k = known(Map.of(), 0);
        assertTrue(k.get(0));
        assertFalse(k.get(1));
        assertFalse(k.get(2));
        assertFalse(k.get(3));
        assertFalse(k.get(4));
    }

    @Test
    void anyOneNeedReadsALine() {
        assertTrue(known(Map.of("hunting", 10), 0).get(2));
        assertTrue(known(Map.of("observation", 20), 0).get(2));
        assertFalse(known(Map.of("hunting", 9, "observation", 19), 0).get(2));
        assertTrue(known(Map.of("observation", 1), 0).get(4));
    }

    @Test
    void easeTakesAFractionOffEveryNeed() {
        assertEquals(7, Need.parse("hunting 10").eased(0.3));
        assertEquals(1, Need.parse("observation 1").eased(0.3));
        assertEquals(0, Need.parse("observation 0").eased(0.3));
        assertTrue(known(Map.of("hunting", 7), 0.3).get(2));
        assertFalse(known(Map.of("hunting", 6), 0.3).get(2));
    }

    @Test
    void theAllNeedReadsEverySkillLineButNotCreativeOnes() {
        BitSet k = known(Map.of("observation", 99), 0);
        assertTrue(k.get(2));
        assertTrue(k.get(3));
        assertFalse(k.get(1));
        assertEquals(rules().lines().size(), rules().everything().cardinality());
    }

    @Test
    void skillsListsEveryNamedSkillOnce() {
        assertEquals(List.of("hunting", "observation", "engineering"), List.copyOf(rules().skills()));
    }

    @Test
    void badTablesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new LookAtRules(List.of(HEALTH, HEALTH), null));
        assertThrows(IllegalArgumentException.class, () -> new Line("x:y", Show.SKILL, List.of(), null));
        assertThrows(IllegalArgumentException.class, () -> Need.parse("hunting"));
    }
}
