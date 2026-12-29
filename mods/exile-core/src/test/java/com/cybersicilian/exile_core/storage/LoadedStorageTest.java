package com.cybersicilian.exile_core.storage;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;
import net.minecraft.core.BlockPos;

class LoadedStorageTest {
    @Test void pendingAndLiveSourcesRetainVanillaTraversalOrderAcrossNegativeChunks() {
        var ordered = new ArrayList<BlockPos>();
        var rng = new Random(93);
        for (var p : BlockPos.betweenClosed(new BlockPos(-17, -6, -8), new BlockPos(-1, 10, 8))) {
            if (rng.nextInt(13) == 0) ordered.add(p.immutable());
        }
        var shuffled = new ArrayList<>(ordered);
        Collections.shuffle(shuffled, rng);
        shuffled.sort(LoadedStorage.ORDER);
        assertEquals(ordered, shuffled);
    }
}
