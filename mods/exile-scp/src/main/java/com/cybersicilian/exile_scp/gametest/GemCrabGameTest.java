package com.cybersicilian.exile_scp.gametest;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.ScpRegistry;
import com.cybersicilian.exile_scp.gemcrab.GemCrabEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * EX-005 Gem crab (#1060): the hold. A zombie wading into its pool is clamped, dragged and pinched; a blow to the crab
 * prises the claw open; on dry land (reeled ashore) it holds nothing.
 */
@GameTestHolder(ExileScp.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GemCrabGameTest {
    private GemCrabGameTest() {}

    /** A stone floor at y 0 with water (or air) from y 1 up to {@code top}. */
    private static void pool(GameTestHelper h, int top, boolean water) {
        CarbuncleGameTest.clear(h, 12);
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                if (water) for (int y = 1; y <= top; y++) h.setBlock(new BlockPos(x, y, z), Blocks.WATER);
            }
        }
    }

    @GameTest(template = "specimen_cell", timeoutTicks = 200)
    public static void aGemCrabHoldsAWaderUnderAndABlowPrisesItOpen(GameTestHelper h) {
        pool(h, 5, true);
        GemCrabEntity crab = h.spawn(ScpRegistry.GEM_CRAB.get(), new Vec3(1.5, 1, 1.5));
        Zombie wader = h.spawn(EntityType.ZOMBIE, new Vec3(1.5, 2.5, 1.5));
        float full = wader.getMaxHealth();
        h.startSequence()
                .thenWaitUntil(() -> {
                    if (crab.held() != wader) h.fail("the crab has not clamped the zombie: crab at " + h.relativeVec(crab.position())
                            + " inWater=" + crab.isInWater() + ", zombie at " + h.relativeVec(wader.position())
                            + " inWater=" + wader.isInWater() + " canHold=" + crab.canHold(wader));
                    if (wader.getHealth() >= full) h.fail("the held zombie has not been pinched");
                })
                .thenExecute(() -> {
                    crab.hurt(h.getLevel().damageSources().mobAttack(wader), 1.0F);
                    if (crab.held() != null) h.fail("a blow should prise the claw open");
                })
                .thenSucceed();
    }

    @GameTest(template = "specimen_cell", timeoutTicks = 100)
    public static void onDryLandAGemCrabHoldsNothing(GameTestHelper h) {
        pool(h, 0, false);
        GemCrabEntity crab = h.spawn(ScpRegistry.GEM_CRAB.get(), new Vec3(1.5, 1, 1.5));
        Zombie z = h.spawn(EntityType.ZOMBIE, new Vec3(1.5, 1, 2.5));
        if (crab.canHold(z) || crab.clamp(z)) {
            h.fail("out of water the crab should not be able to clamp anything");
            return;
        }
        h.runAfterDelay(40, () -> {
            if (crab.held() != null) h.fail("ashore, the crab clamped " + crab.held());
            else h.succeed();
        });
    }
}
