package com.cybersicilian.exile_scp.gametest;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.ScpRegistry;
import com.cybersicilian.exile_scp.leech.LeechRules;
import com.cybersicilian.exile_scp.leech.PowerLeechEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * EX-004 Power leech (#1057): the drain. Exile: SCP's test run has no block that holds FE (those come from Oritech,
 * Voltaic or Create belts), so the test feeds the leech from a NeoForge {@link EnergyStorage}, the same interface a
 * machine offers it through {@code Capabilities.EnergyStorage.BLOCK}.
 */
@GameTestHolder(ExileScp.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PowerLeechGameTest {
    private PowerLeechGameTest() {}

    @GameTest(template = "specimen_cell")
    public static void aLeechDrainsPowerAndMendsOnIt(GameTestHelper h) {
        CarbuncleGameTest.clear(h, 12);
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        PowerLeechEntity leech = h.spawn(ScpRegistry.POWER_LEECH.get(), new Vec3(1.5, 1, 1.5));
        leech.setNoAi(true);
        leech.setHealth(1.0F);
        int full = 10_000;
        EnergyStorage battery = new EnergyStorage(full, full, full, full);
        int ticks = 20;
        int drawn = 0;
        for (int i = 0; i < ticks; i++) drawn += leech.feedFrom(battery);
        int expected = ticks * LeechRules.DRAIN_PER_TICK;
        if (drawn != expected || battery.getEnergyStored() != full - expected) {
            h.fail("the leech should draw " + expected + " FE in " + ticks + " ticks; drew " + drawn
                    + ", battery holds " + battery.getEnergyStored());
            return;
        }
        float mended = 1.0F + (float) (expected / LeechRules.FE_PER_HEALTH);
        if (leech.getHealth() < mended) {
            h.fail("the leech should mend one health per " + LeechRules.FE_PER_HEALTH + " FE: health " + leech.getHealth()
                    + ", expected " + mended);
            return;
        }
        EnergyStorage flat = new EnergyStorage(full, full, full, 0);
        if (leech.feedFrom(flat) != 0) {
            h.fail("a flat battery gives the leech nothing");
            return;
        }
        h.succeed();
    }
}
