package com.cybersicilian.exile_scp.gametest;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.ScpRegistry;
import com.cybersicilian.exile_scp.stalker.StalkerEntity;
import com.cybersicilian.exile_scp.stalker.StalkerRules;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** EX-006 Stalker (#1058): light drives it off; it never stays on lit ground. */
@GameTestHolder(ExileScp.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StalkerGameTest {
    private StalkerGameTest() {}

    @GameTest(template = "specimen_cell", timeoutTicks = 100)
    public static void lightDrivesTheStalkerOff(GameTestHelper h) {
        CarbuncleGameTest.clear(h, 12);
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        StalkerEntity stalker = h.spawn(ScpRegistry.STALKER.get(), new Vec3(2.5, 1, 2.5));
        h.setBlock(new BlockPos(2, 1, 3), Blocks.GLOWSTONE);
        h.succeedWhen(() -> {
            if (stalker.isAlive()) {
                int light = h.getLevel().getBrightness(LightLayer.BLOCK, stalker.blockPosition());
                if (StalkerRules.lit(light)) h.fail("the stalker still stands on lit ground (block light " + light + ")");
            }
        });
    }
}
