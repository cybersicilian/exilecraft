package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.story.Bond;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NemesisRulesTest {
    @Test
    void promotesHollowedAndBanditsWithPeoplesNameRankAndNemesisBond() {
        assertTrue(NemesisRules.isEligible("minecraft:pillager"));
        assertTrue(NemesisRules.isEligible("minecraft:vindicator"));
        assertTrue(NemesisRules.isEligible("exile_frontier:hollowed_defector"));
        assertTrue(NemesisRules.isEligible("some_mod:highway_bandit"));
        assertFalse(NemesisRules.isEligible("minecraft:zombie"));

        Path namingDir = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/naming");
        Peoples peoples = Peoples.load(namingDir);
        UUID charId = UUID.randomUUID();

        NemesisRules.Promotion first = NemesisRules.promote(peoples, 42L, 0, 7, charId, "minecraft:pillager", 12);
        assertEquals(NemesisRules.Rank.TRACKER, first.rank());
        assertEquals(1, first.kills());
        assertFalse(first.name().isBlank());
        assertNotEquals(Peoples.NAMELESS, first.name());
        assertEquals(Bond.Kind.NEMESIS, first.bond().kind());
        assertEquals(charId, first.bond().player());
        assertEquals(7, first.bond().other().v());

        assertEquals(NemesisRules.Rank.REAVER, NemesisRules.rankForKills(2));
        assertEquals(NemesisRules.Rank.CAPTAIN, NemesisRules.rankForKills(3));
        assertEquals(NemesisRules.Rank.WARCHIEF, NemesisRules.rankForKills(4));
        assertEquals("Captain " + first.name(), NemesisRules.displayName(first.name(), NemesisRules.Rank.CAPTAIN));
    }
}
