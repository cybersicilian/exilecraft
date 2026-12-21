package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.AffixTable.Affix;
import com.cybersicilian.exile.rules.AffixTable.Entry;
import com.cybersicilian.exile.rules.AffixTable.Row;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class AffixTableTest {
    private static final List<Entry> ALL_ENTRIES = List.of(
            Entry.of(Affix.SHARD_SHOT),
            Entry.of(Affix.SPLIT),
            Entry.of(Affix.SOURING_BOLT),
            Entry.of(Affix.CLIMB),
            Entry.of(Affix.BURNING),
            Entry.of(Affix.VENOMOUS),
            Entry.of(Affix.CHARGED),
            Entry.of(Affix.BULWARK),
            Entry.of(Affix.SHIELDING),
            Entry.of(Affix.RALLYING),
            Entry.of(Affix.HUSHED),
            Entry.of(Affix.SIPHONING),
            Entry.of(Affix.FRENZY),
            Entry.of(Affix.DISPLACING));

    @Test
    void eachActOpensItsExpectedAffixes() {
        Row apothic = new Row("apothic", ALL_ENTRIES, 1, "", "", "", false, "resonance/dissonant", 2, 0, false, "", "", "", true);

        List<Affix> act1 = apothic.availableAt(1);
        assertTrue(act1.containsAll(List.of(Affix.BURNING, Affix.VENOMOUS)));
        assertTrue(act1.containsAll(List.of(Affix.SHARD_SHOT, Affix.SPLIT, Affix.SOURING_BOLT, Affix.CLIMB)));
        assertFalse(act1.contains(Affix.CHARGED));
        assertFalse(act1.contains(Affix.BULWARK));
        assertFalse(act1.contains(Affix.SHIELDING));
        assertFalse(act1.contains(Affix.RALLYING));
        assertFalse(act1.contains(Affix.HUSHED));
        assertFalse(act1.contains(Affix.SIPHONING));
        assertFalse(act1.contains(Affix.FRENZY));
        assertFalse(act1.contains(Affix.DISPLACING));

        List<Affix> act3 = apothic.availableAt(3);
        assertTrue(act3.contains(Affix.CHARGED));
        assertFalse(act3.contains(Affix.BULWARK));

        List<Affix> act4 = apothic.availableAt(4);
        assertTrue(act4.contains(Affix.BULWARK));
        assertFalse(act4.contains(Affix.SHIELDING));

        List<Affix> act5 = apothic.availableAt(5);
        assertTrue(act5.containsAll(List.of(Affix.SHIELDING, Affix.RALLYING)));
        assertFalse(act5.contains(Affix.HUSHED));

        List<Affix> act6 = apothic.availableAt(6);
        assertTrue(act6.contains(Affix.HUSHED));
        assertFalse(act6.contains(Affix.SIPHONING));

        List<Affix> act7 = apothic.availableAt(7);
        assertTrue(act7.contains(Affix.SIPHONING));
        assertFalse(act7.contains(Affix.FRENZY));
        assertFalse(act7.contains(Affix.DISPLACING));

        List<Affix> act8 = apothic.availableAt(8);
        assertEquals(ALL_ENTRIES.size(), act8.size());
        assertTrue(act8.containsAll(List.of(Affix.FRENZY, Affix.DISPLACING)));
    }

    @Test
    void aRowWithOnlyLaterAffixesStaysClosedUntilItsAct() {
        List<Entry> entries = List.of(Entry.of(Affix.CHARGED), new Entry(Affix.BURNING, 5));
        assertTrue(AffixTable.filterByAct(entries, 1).isEmpty());
        assertEquals(List.of(Affix.CHARGED), AffixTable.filterByAct(entries, 3));
        assertEquals(List.of(Affix.CHARGED, Affix.BURNING), AffixTable.filterByAct(entries, 5));
    }

    @Test
    void rollRespectsActGatesAndBandUpScalesCorrectly() {
        Row dissonant = new Row("dissonant", List.of(
                Entry.of(Affix.SHARD_SHOT), Entry.of(Affix.SPLIT), Entry.of(Affix.BURNING), Entry.of(Affix.CHARGED)),
                1, "#exile_core:dissonant_ground", "#exile_core:is_dissonance", "", false,
                "killed/minecraft:ender_dragon", 2, 0, false, "exile_frontier:shardling", "exile_frontier:sour_soil", "", false);
        Random rng = new Random(42L);
        for (int i = 0; i < 25; i++) {
            List<Affix> rolled = dissonant.rollAt(2, 2, rng);
            assertEquals(2, rolled.size());
            assertFalse(rolled.contains(Affix.CHARGED), "Act 2 roll must never pick Act 3+ charged");
        }
        assertTrue(AffixTable.bandUp(10, 1) >= Scaling.ACT_BANDS[1][0]);
        assertEquals(Scaling.MAX_LEVEL, AffixTable.bandUp(Scaling.MAX_LEVEL, 1));
    }
}
