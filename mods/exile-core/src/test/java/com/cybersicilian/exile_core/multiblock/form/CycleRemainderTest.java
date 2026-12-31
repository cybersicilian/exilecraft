package com.cybersicilian.exile_core.multiblock.form;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

final class CycleRemainderTest {
    @Test void smallGainsAccumulateAcrossReload() {
        for (double ticks : new double[]{20 / 1.3, 20 / 1.35, 160 / (1 + .25 / 123), 40, 8}) {
            CompoundTag state = new CompoundTag();
            long elapsed = 0;
            for (int i = 1; i <= 4096; i++) {
                if (i == 125) state = state.copy();
                int next = CycleRemainder.preview(state, ticks);
                assertEquals(next, CycleRemainder.preview(state, ticks));
                assertEquals(next, CycleRemainder.take(state, ticks));
                elapsed += next;
                assertTrue(Math.abs(elapsed - ticks * i) < .500001);
            }
        }
    }

    @Test void legacyStoppedAndDamagedState() {
        CompoundTag state = new CompoundTag();
        assertEquals(0, CycleRemainder.preview(state, 0));
        assertTrue(state.isEmpty());
        state.putDouble("cycle_tick_error", Double.NaN);
        assertEquals(80, CycleRemainder.take(state, 80));
        assertTrue(state.isEmpty());
        assertEquals(1, CycleRemainder.take(state, .1));
    }
}
