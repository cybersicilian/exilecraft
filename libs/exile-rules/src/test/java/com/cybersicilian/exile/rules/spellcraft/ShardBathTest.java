package com.cybersicilian.exile.rules.spellcraft;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ShardBathTest {
    @Test void elementsTuneTheirSchoolsAndRespectOpeningActs() {
        School[] expected = {School.EVOCATION, School.LIGHTNING, School.ICE, School.NATURE,
                School.HOLY, School.FIRE, School.BLOOD, School.ELDRITCH};
        ShardBath.Element[] elements = ShardBath.Element.values();
        assertEquals(expected.length, elements.length);
        for (int i = 0; i < elements.length; i++) {
            var tuned = ShardBath.dope(ShardBath.Shard.STARGLASS, elements[i], true).orElseThrow();
            assertEquals(expected[i], tuned.school());
            assertFalse(tuned.canCutAt(expected[i].openAct() - 1));
            assertTrue(tuned.canCutAt(expected[i].openAct()));
        }
    }

    @Test void bathRequiresAcidAndShardglassCannotBeCutBeforeActTwo() {
        assertTrue(ShardBath.dope(ShardBath.Shard.STARGLASS, ShardBath.Element.COPPER, false).isEmpty());
        assertTrue(ShardBath.dope(null, ShardBath.Element.COPPER, true).isEmpty());
        assertTrue(ShardBath.dope(ShardBath.Shard.STARGLASS, null, true).isEmpty());
        var tuned = ShardBath.dope(ShardBath.Shard.SHARDGLASS, ShardBath.Element.CALCIUM, true).orElseThrow();
        assertFalse(tuned.canCutAt(1));
        assertTrue(tuned.canCutAt(2));
    }
}
