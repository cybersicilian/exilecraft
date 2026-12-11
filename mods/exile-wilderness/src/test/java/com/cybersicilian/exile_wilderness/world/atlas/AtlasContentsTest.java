package com.cybersicilian.exile_wilderness.world.atlas;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AtlasContentsTest {
    @Test
    void adjacentSheetsCoverTheirSharedEdgesExactlyOnce() {
        var west = new AtlasContents.Sheet(1, 0, 0, 1, "minecraft:overworld");
        var east = new AtlasContents.Sheet(2, 256, 0, 1, "minecraft:overworld");
        assertFalse(west.covers("minecraft:overworld", 128, 0));
        assertTrue(east.covers("minecraft:overworld", 128, 0));
        assertTrue(west.covers("minecraft:overworld", -128, -128));
        assertFalse(west.covers("minecraft:overworld", 0, 128));
        assertFalse(west.covers("minecraft:the_nether", 0, 0));
    }
}
