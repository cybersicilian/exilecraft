package com.cybersicilian.exile_wilderness.block.hold;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class HoldGrowthGameTest {
    private HoldGrowthGameTest() {}
    @GameTest(template = "empty")
    public static void framesBoundGrowth(GameTestHelper h) {
        BlockPos seed = new BlockPos(1, 2, 1), frame = seed.east();
        BlockState wetShell = HoldBlocks.SHELL.get().defaultBlockState().setValue(HoldShellBlock.WATERLOGGED, true);
        BlockState wetFrame = HoldBlocks.FRAME.get().defaultBlockState().setValue(HoldShellBlock.WATERLOGGED, true);
        h.setBlock(seed, wetShell); h.setBlock(frame, wetFrame);
        HoldBlocks.FRAME.get().randomTick(h.getBlockState(frame), h.getLevel(), h.absolutePos(frame), h.getLevel().random);
        h.assertBlockPresent(HoldBlocks.SHELL.get(), frame);
        h.setBlock(frame, wetFrame.setValue(HoldShellBlock.WATERLOGGED, false));
        HoldBlocks.FRAME.get().randomTick(h.getBlockState(frame), h.getLevel(), h.absolutePos(frame), h.getLevel().random);
        h.assertBlockPresent(HoldBlocks.FRAME.get(), frame);
        h.setBlock(seed, Blocks.AIR); h.setBlock(frame, wetFrame);
        HoldBlocks.FRAME.get().randomTick(h.getBlockState(frame), h.getLevel(), h.absolutePos(frame), h.getLevel().random);
        h.assertBlockPresent(HoldBlocks.FRAME.get(), frame);
        h.setBlock(frame, Blocks.WATER);
        h.assertBlockNotPresent(HoldBlocks.SHELL.get(), frame);
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void polypFeedsAndRenews(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 2, 1);
        h.setBlock(pos.below(), HoldBlocks.SHELL.get());
        h.setBlock(pos, HoldBlocks.POLYP.get().defaultBlockState().setValue(HoldShellBlock.WATERLOGGED, true));
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.KELP, 3));
        BlockPos abs = h.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        for (int n = 0; n < 3; n++) h.getBlockState(pos).useItemOn(player.getMainHandItem(), h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        h.assertBlockProperty(pos, HoldPolypBlock.AGE, 3);
        h.assertTrue(h.getBlockState(pos).getLightEmission() == 15, "mature polyp should emit light");
        h.getBlockState(pos).useWithoutItem(h.getLevel(), player, hit);
        h.assertBlockProperty(pos, HoldPolypBlock.AGE, 0);
        h.assertItemEntityPresent(HoldBlocks.POLYP.get().asItem(), pos, 2.0);
        h.succeed();
    }
}
