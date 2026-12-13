package com.cybersicilian.exile.rules.growth;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.growth.BloomStage.Window;
import org.junit.jupiter.api.Test;

class BloomStageTest {
    private static final Window TULIP = new Window(1, 2);

    @Test
    void aFlowerBloomsThenSeedsThenBuds() {
        assertEquals(BloomStage.BUD, BloomStage.at(0, 12, TULIP));
        assertEquals(BloomStage.BLOOM, BloomStage.at(1, 12, TULIP));
        assertEquals(BloomStage.BLOOM, BloomStage.at(2, 12, TULIP));
        assertEquals(BloomStage.SEED, BloomStage.at(3, 12, TULIP));
        assertEquals(BloomStage.SEED, BloomStage.at(5, 12, TULIP));
        assertEquals(BloomStage.BUD, BloomStage.at(6, 12, TULIP));
        assertEquals(BloomStage.BUD, BloomStage.at(11, 12, TULIP));
    }

    @Test
    void aLateBloomWrapsTheYear() {
        Window late = new Window(10, 3);
        assertEquals(BloomStage.BLOOM, BloomStage.at(0, 12, late));
        assertEquals(BloomStage.SEED, BloomStage.at(1, 12, late));
        assertEquals(BloomStage.SEED, BloomStage.at(3, 12, late));
        assertEquals(BloomStage.BUD, BloomStage.at(4, 12, late));
    }

    @Test
    void dyeFromBloomsSeedFromSeedHeads() {
        assertTrue(BloomStage.BLOOM.dropsFlower(false));
        assertFalse(BloomStage.BUD.dropsFlower(false));
        assertFalse(BloomStage.SEED.dropsFlower(false));
        assertTrue(BloomStage.SEED.sows(false));
        assertFalse(BloomStage.BLOOM.sows(false));
        assertTrue(BloomStage.BUD.dropsFlower(true));
        assertFalse(BloomStage.SEED.sows(true));
    }
}
