package com.cybersicilian.exile.compat.minetorio;

import com.cybersicilian.exile.compat.ExileCompat;
import com.cybersicilian.exile_core.api.RepairCrews;
import com.projectreddog.minetorio.blueprint.GhostBlock;
import com.projectreddog.minetorio.blueprint.GhostBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Robots and menders share one repair list (#1911), run with {@code -PwithMinetorio}: the ghost a felled wall leaves is
 * free to either crew; once a robot is promised it, the menders see it taken; a mender that takes it first holds the
 * robots off; and once a block stands there again neither has anything to do. No roboport stands near, so no robot
 * promises the ghost on its own. Registered by {@code ExileCompat} only when Exile Core and MineTorio load.
 */
@PrefixGameTestTemplate(false)
public final class RobotRepairsGameTest {
    private static final BlockPos AT = new BlockPos(2, 2, 2);

    private RobotRepairsGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, timeoutTicks = 100)
    public static void aBrokenWallIsTakenByOneCrew(GameTestHelper h) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(AT);
        GhostBlock.place(level, pos, Blocks.STONE_BRICKS.defaultBlockState(), new CompoundTag());
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(level.getBlockEntity(pos) instanceof GhostBlockEntity, "a ghost marks the felled wall"))
                .thenExecute(() -> {
                    GhostBlockEntity g = (GhostBlockEntity) level.getBlockEntity(pos);
                    long now = level.getGameTime();
                    h.assertFalse(RepairCrews.claimed(level, pos), "an unpromised ghost is free to a mender");
                    g.promise(now + 200);
                    h.assertTrue(RepairCrews.claimed(level, pos), "a ghost promised to a robot is the robots'");
                    g.promise(now - 1);
                    RepairCrews.hold(level, pos, now + 200);
                    h.assertFalse(g.wantsRobot(now), "a mender that took the spot holds the robots off it");
                    level.setBlock(pos, Blocks.STONE_BRICKS.defaultBlockState(), 3);
                    h.assertFalse(RepairCrews.claimed(level, pos), "a wall standing again is nobody's job");
                })
                .thenSucceed();
    }
}
