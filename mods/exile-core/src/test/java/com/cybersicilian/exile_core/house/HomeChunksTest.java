package com.cybersicilian.exile_core.house;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class HomeChunksTest {
    @Test void editsStayLocalEvenWithOverlapsAndOversizeBounds() {
        var index = new HomeChunks<Integer>();
        for (int i = 0; i < 1000; i++) index.add("a", i * 64, 1, i * 64 + 8, 8, 2, i);
        assertEquals(List.of(0), index.candidates("a", -2, -1));
        assertTrue(index.candidates("b", 1, 1).isEmpty());
        index.add("a", -16, -16, 5, 5, 2, 1000);
        index.add("a", -30000000, -30000000, 30000000, 30000000, 2, 1001);
        assertEquals(List.of(0, 1000, 1001), index.candidates("a", -2, -1));
        assertEquals(List.of(1000, 1001), index.candidates("a", -18, -18));
    }

    @Test void movingRescanningAndForgettingRebuildTheIndex() {
        var data = new HouseData();
        var h = data.claim(UUID.randomUUID());
        h.dimension = "a";
        h.bed = new BlockPos(-1, 10, -1);
        assertTrue(data.candidates("a", BlockPos.ZERO).contains(h));
        data.bounds(h, new int[]{48, 0, 0, 52, 20, 4});
        assertTrue(data.candidates("a", BlockPos.ZERO).isEmpty());
        var wall = new BlockPos(46, 12, -2);
        assertTrue(data.candidates("a", wall).contains(h));
        assertTrue(h.near("a", wall, 2));
        assertFalse(h.near("a", wall.above(20), 2));
        data.claim(h.owner).dimension = "b";
        assertTrue(data.candidates("a", wall).isEmpty());
        assertTrue(data.candidates("b", wall).contains(h));
        data.forget(h.owner);
        assertTrue(data.candidates("b", wall).isEmpty());
    }
}
