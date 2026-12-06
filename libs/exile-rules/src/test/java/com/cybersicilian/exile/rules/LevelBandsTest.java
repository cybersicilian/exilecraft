package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.LevelBands.Band;
import com.cybersicilian.exile.rules.LevelBands.Scope;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LevelBandsTest {
    private final List<Band> aether = List.of(
            new Band(Scope.DIMENSION, "aether:the_aether", 36, 45),
            new Band(Scope.STRUCTURE, "aether:silver_dungeon", 45, 55),
            new Band(Scope.ENTITY, "aether:fire_minion", 55, 65));

    private static Band at(List<Band> bands, Set<String> here) {
        return LevelBands.pick(bands, b -> here.contains(b.key())).orElse(null);
    }

    @Test
    void thePlaceComesBeforeTheCreature() {
        assertEquals(36, at(aether, Set.of("aether:the_aether", "aether:zephyr")).min());
        assertEquals(36, at(aether, Set.of("aether:the_aether", "aether:fire_minion")).min());
        assertEquals(55, at(aether, Set.of("minecraft:overworld", "aether:fire_minion")).min());
        assertNull(at(aether, Set.of("minecraft:overworld")));
    }

    @Test
    void aStructureIsAFloor() {
        assertEquals(45, at(aether, Set.of("aether:the_aether", "aether:silver_dungeon", "aether:valkyrie")).min());
        List<Band> rings = List.of(
                new Band(Scope.RING, "hardlands", 35, 55),
                new Band(Scope.RING, "wake", 1, 6),
                new Band(Scope.STRUCTURE, "minecraft:village_plains", 1, 5),
                new Band(Scope.DIMENSION, "minecraft:overworld", 1, 5));
        assertEquals(35, at(rings, Set.of("hardlands", "minecraft:village_plains", "minecraft:overworld")).min());
        assertEquals(1, at(rings, Set.of("wake", "minecraft:village_plains", "minecraft:overworld")).min());
        assertEquals(1, at(rings, Set.of("minecraft:overworld")).min());
    }

    @Test
    void rollsStayInTheBand() {
        Band b = aether.get(1);
        assertEquals(45, LevelBands.roll(b, 0));
        assertEquals(55, LevelBands.roll(b, 0.999999));
        for (double u = 0; u < 1; u += 0.01) {
            int lv = LevelBands.roll(b, u);
            assertTrue(lv >= 45 && lv <= 55, "level " + lv);
        }
    }

    @Test
    void anActNamesItsBand() {
        Band b = Band.ofAct(Scope.BIOME, "#minecraft:is_ocean", 5);
        assertEquals(360, b.min());
        assertEquals(450, b.max());
    }

    @Test
    void badRangesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Band(Scope.BIOME, "x", 50, 40));
        assertThrows(IllegalArgumentException.class, () -> new Band(Scope.BIOME, "x", 0, 4));
    }
}
