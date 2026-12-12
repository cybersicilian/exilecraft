package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The rift's life (#2377), headless: a rift over a floor of stone spills its matter onto the floor, and closing it
 * removes the rift and turns every spilled block to scar. Its seal (the echo shard, a stand-in) is in the seal tag.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RiftGameTest {
    private RiftGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 40, batch = "rift")
    public static void riftSpillsThenScarsWhenClosed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int r = RiftBlock.SPILL;
        BlockPos rift = helper.absolutePos(new BlockPos(r, 3, r));
        for (BlockPos p : BlockPos.betweenClosed(rift.offset(-r, -1, -r), rift.offset(r, -1, r))) {
            level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(rift, ReachRegistry.rift(Reach.STILLWORK).defaultBlockState());
        RandomSource random = RandomSource.create(2377L);
        for (int i = 0; i < 40; i++) RiftBlock.spill(level, rift, random);
        int matter = count(level, rift, RiftRegistry.RIFT_MATTER.get());
        helper.assertTrue(matter > 0, "the rift spilled nothing");
        RiftBlock.close(level, rift);
        helper.assertTrue(level.getBlockState(rift).isAir(), "the rift is still open");
        helper.assertTrue(count(level, rift, RiftRegistry.RIFT_MATTER.get()) == 0, "matter is left after the close");
        helper.assertTrue(count(level, rift, RiftRegistry.RIFT_SCAR.get()) == matter, "not every spilled block scarred");
        helper.assertTrue(new ItemStack(Items.ECHO_SHARD).is(RiftBlock.SEALS), "the echo shard doesn't seal");
        helper.succeed();
    }

    private static int count(ServerLevel level, BlockPos rift, net.minecraft.world.level.block.Block block) {
        int r = RiftBlock.SPILL, n = 0;
        for (BlockPos p : BlockPos.betweenClosed(rift.offset(-r, -1, -r), rift.offset(r, -1, r))) {
            if (level.getBlockState(p).is(block)) n++;
        }
        return n;
    }
}
