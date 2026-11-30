package com.cybersicilian.exile.rules.bestiary;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.bestiary.SpawnRange.Places;
import com.cybersicilian.exile.rules.bestiary.SpawnRange.Presence;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SpawnRangeTest {
    /** A world with forests and plains but no jungle, no swamp and no swamp hut. */
    static final SpawnRange WORLD = new SpawnRange(
            new Places(Set.of("minecraft:overworld", "minecraft:the_nether"), Set.of("minecraft:overworld", "minecraft:the_nether")),
            new Places(Set.of("minecraft:forest", "minecraft:plains", "minecraft:jungle", "minecraft:swamp"),
                    Set.of("minecraft:forest", "minecraft:plains")),
            new Places(Set.of("minecraft:is_forest", "minecraft:is_jungle", "c:is_swamp"), Set.of("minecraft:is_forest")),
            new Places(Set.of("minecraft:village_plains", "minecraft:swamp_hut"), Set.of("minecraft:village_plains")),
            new Places(Set.of("minecraft:village"), Set.of("minecraft:village")),
            Set.of("minecraft:zombie", "alexsmobs:frog_in_the_wrong_place"));

    @Test
    void placesTheWorldHasArePresent() {
        assertEquals(Presence.PRESENT, WORLD.presence("minecraft:forest"));
        assertEquals(Presence.PRESENT, WORLD.presence("#minecraft:is_forest"));
        assertEquals(Presence.PRESENT, WORLD.presence("minecraft:village_plains"));
        assertEquals(Presence.PRESENT, WORLD.presence("#minecraft:village"));
        assertEquals(Presence.PRESENT, WORLD.presence("minecraft:the_nether"));
    }

    @Test
    void knownPlacesTheWorldLacksAreAbsent() {
        assertEquals(Presence.ABSENT, WORLD.presence("minecraft:jungle"));
        assertEquals(Presence.ABSENT, WORLD.presence("#minecraft:is_jungle"));
        assertEquals(Presence.ABSENT, WORLD.presence("minecraft:swamp_hut"));
    }

    @Test
    void idsTheGameDoesNotKnowAreUnknown() {
        assertEquals(Presence.UNKNOWN, WORLD.presence("spawn:tide_pool"));
        assertEquals(Presence.UNKNOWN, WORLD.presence("#spawn:tide_pools"));
        // A tag is never read as a plain id, nor a plain id as a tag.
        assertEquals(Presence.UNKNOWN, WORLD.presence("#minecraft:forest"));
        assertEquals(Presence.UNKNOWN, WORLD.presence("minecraft:is_forest"));
    }

    @Test
    void aCreatureWhoseEveryHabitatIsMissingNeverSpawns() {
        assertFalse(WORLD.canSpawn("alexsmobs:anaconda", List.of("#minecraft:is_jungle", "minecraft:swamp")));
        assertFalse(WORLD.canSpawn("minecraft:witch", List.of("minecraft:swamp_hut")));
    }

    @Test
    void oneHabitatTheWorldHasIsEnough() {
        assertTrue(WORLD.canSpawn("alexsmobs:grizzly_bear", List.of("minecraft:jungle", "#minecraft:is_forest")));
        assertTrue(WORLD.canSpawn("minecraft:villager", List.of("#minecraft:village")));
        assertTrue(WORLD.canSpawn("minecraft:phantom", List.of("minecraft:overworld")));
    }

    @Test
    void cautiousWhereTheWorldCannotTell() {
        assertTrue(WORLD.canSpawn("spawn:clam", List.of("spawn:tide_pool")), "an unknown habitat keeps the page");
        assertTrue(WORLD.canSpawn("exile:drifter", List.of()), "no habitat keeps the page");
        assertTrue(WORLD.canSpawn("alexsmobs:frog_in_the_wrong_place", List.of("minecraft:jungle")),
                "a present biome's spawn list wins over a wrong habitat");
    }

    @Test
    void beforeAWorldExistsEverythingCanSpawn() {
        assertTrue(SpawnRange.ANYWHERE.canSpawn("alexsmobs:anaconda", List.of("minecraft:jungle")));
        assertEquals(Presence.UNKNOWN, SpawnRange.ANYWHERE.presence("minecraft:jungle"));
    }
}
