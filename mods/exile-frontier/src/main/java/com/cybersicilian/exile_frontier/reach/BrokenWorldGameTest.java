package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTest for Act 10's broken world (#2379): rift registration, surface block lift, and reversal on close. */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BrokenWorldGameTest {
    private BrokenWorldGameTest() {}

    @GameTest(template = "empty")
    public static void riftLiftsSurfaceBlockAndDropsOnClose(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos riftPos = h.absolutePos(new BlockPos(8, 3, 8));
        // Build a small patch of liftable stone around the rift
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                level.setBlock(riftPos.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 2);
            }
        }
        // Crying obsidian and bedrock must never be lifted
        BlockPos anchor = riftPos.offset(2, -1, 0);
        level.setBlock(anchor, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 2);
        h.assertFalse(BrokenWorldGravity.canLift(level, anchor, Blocks.CRYING_OBSIDIAN.defaultBlockState()),
                "crying obsidian anchor is never lifted");

        RiftFinds.opened(level, riftPos, Reach.STILLWORK);
        h.assertTrue(RiftFinds.openRifts(level.getServer()).contains(riftPos), "opened rift tracked in RiftFinds");

        boolean lifted = false;
        for (int i = 0; i < 8 && !lifted; i++) {
            lifted = BrokenWorldGravity.liftOneAround(level, riftPos);
        }
        h.assertTrue(lifted, "a surface stone block lifted around the open rift");
        h.assertTrue(BrokenWorldGravity.liftedCount(level.getServer(), riftPos) == 1,
                "lifted block recorded in BrokenWorldGravity");

        RiftFinds.closed(level, riftPos);
        h.assertFalse(RiftFinds.openRifts(level.getServer()).contains(riftPos), "closed rift removed from RiftFinds");
        h.assertTrue(BrokenWorldGravity.liftedCount(level.getServer(), riftPos) == 0,
                "lifted block released when the rift closes");
        h.succeed();
    }
}
