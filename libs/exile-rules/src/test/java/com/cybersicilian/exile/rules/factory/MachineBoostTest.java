package com.cybersicilian.exile.rules.factory;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MachineBoostTest {
    @Test
    void shardsRushSpeedAndPowerRisesFaster() {
        assertEquals(1, MachineBoost.NONE.speed());
        assertEquals(1, MachineBoost.NONE.power(), 1e-9);
        MachineBoost one = new MachineBoost(1, false), three = new MachineBoost(3, false);
        assertEquals(1.5, one.speed());
        assertEquals(2.5, three.speed());
        assertEquals(1.709, one.power(), 1e-3);
        assertEquals(3.357, three.power(), 1e-3);
        assertTrue(three.power() / three.speed() > one.power() / one.speed(), "each shard costs more energy per item");
        assertEquals(1, three.output());
        assertEquals(three.power(), three.pollution());
    }

    @Test
    void anEchoCoreDoublesOutputAtFourTimesThePower() {
        MachineBoost echo = new MachineBoost(0, true);
        assertEquals(1, echo.speed());
        assertEquals(2, echo.output());
        assertEquals(4, echo.power(), 1e-9);
        assertEquals(4, echo.pollution(), 1e-9);
    }

    @Test
    void theSlotTakesThreeShardsOrOneEchoCore() {
        MachineBoost b = MachineBoost.NONE;
        for (int i = 1; i <= MachineBoost.MAX_SHARDS; i++) {
            b = b.withShard();
            assertEquals(i, b.shards());
        }
        assertNull(b.withShard(), "a fourth shard is refused");
        assertNull(b.withEcho(), "no echo core beside shards");
        MachineBoost echo = MachineBoost.NONE.withEcho();
        assertTrue(echo.echo());
        assertNull(echo.withShard());
        assertNull(echo.withEcho());
        assertThrows(IllegalArgumentException.class, () -> new MachineBoost(4, false));
        assertThrows(IllegalArgumentException.class, () -> new MachineBoost(1, true));
    }

    /** A slot is the pack's one upgrade effect (#2490 M2): read through UpgradeStats it gives the same figures. */
    @Test
    void aSlotIsAnUpgradeEffect() {
        for (MachineBoost b : java.util.List.of(new MachineBoost(1, false), new MachineBoost(3, false), new MachineBoost(0, true))) {
            var stats = com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats.of(java.util.List.of(b.effect()));
            assertEquals(1 / b.speed(), stats.workTime(), 1e-9);
            assertEquals(b.power(), stats.draw(), 1e-9);
            assertEquals(b.output() - 1, stats.yield(), 1e-9);
        }
        assertEquals(com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect.NONE, MachineBoost.NONE.effect());
    }
}
