package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import com.cybersicilian.exile_core.api.MockPlayers;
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

    /** The catch-up (#2377): nothing for no time away, the expected count for a short absence, never past the cap. */
    @GameTest(template = "empty", batch = "rift")
    public static void riftCatchUpIsCapped(GameTestHelper helper) {
        RandomSource random = RandomSource.create(2377L);
        helper.assertTrue(RiftCatchUp.owed(0, random) == 0, "a player never away is owed rifts");
        helper.assertTrue(RiftCatchUp.owed(RiftEruptions.CHANCE_IN * 2L, random) == 2, "two chances' time isn't two rifts");
        helper.assertTrue(RiftCatchUp.owed(60L * 24 * 30, random) == RiftCatchUp.MOST, "a month away passes the cap");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "rift_answers")
    public static void readTheRimThenChooseHowToSeal(GameTestHelper h) {
        var player = MockPlayers.join(h, "rift_walker");
        var level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(5, 3, 5));
        try {
            player.getInventory().clearContent();
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.moveTo(at.getX() + 1.5, at.getY(), at.getZ() + 0.5, 0, 0);
            var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.EAST, at, false);
            RiftBlock block = (RiftBlock) ReachRegistry.rift(Reach.GLASSMELT);
            var state = block.defaultBlockState();
            level.setBlockAndUpdate(at, state);
            level.setBlockAndUpdate(at.west(), Blocks.ICE.defaultBlockState());
            h.assertTrue(RiftAnswer.inspect(level, at, state, player).ready(), "ice did not cool the edge");
            player.setShiftKeyDown(false);
            block.useWithoutItem(state, level, at, player, hit);
            h.assertTrue(level.getBlockState(at).is(block), "inspection sealed without a gesture");
            player.setShiftKeyDown(true);
            level.setBlockAndUpdate(at.north(), Blocks.CRYING_OBSIDIAN.defaultBlockState());
            ItemStack shard = new ItemStack(Items.ECHO_SHARD);
            block.useItemOn(shard, state, level, at, player, InteractionHand.MAIN_HAND, hit);
            block.useWithoutItem(state, level, at, player, hit);
            h.assertTrue(level.getBlockState(at).is(block) && shard.getCount() == 1, "sealed an anchored door");
            level.setBlockAndUpdate(at.north(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(at.west(), Blocks.AIR.defaultBlockState());
            block.useWithoutItem(state, level, at, player, hit);
            h.assertTrue(level.getBlockState(at).is(block), "used a stale cold reading");
            level.setBlockAndUpdate(at.west(), Blocks.PACKED_ICE.defaultBlockState());
            block.useWithoutItem(state, level, at, player, hit);
            h.assertTrue(level.getBlockState(at).isAir(), "deliberate cold seal did not close");
            level.setBlockAndUpdate(at.west(), Blocks.WHITE_WOOL.defaultBlockState());
            var one = RiftAnswer.wool(level, at);
            h.assertTrue(!one.ready() && one.gap() == RiftAnswer.Gap.OPPOSITE && at.east().equals(one.focus()),
                    "one side should point to the missing face");
            level.setBlockAndUpdate(at.south(), Blocks.BLACK_WOOL.defaultBlockState());
            h.assertFalse(RiftAnswer.wool(level, at).ready(), "perpendicular wool counted as a pair");
            level.setBlockAndUpdate(at.east(), Blocks.WHITE_WOOL.defaultBlockState());
            h.assertTrue(RiftAnswer.wool(level, at).ready(), "opposite wool did not muffle the split");
            var brief = state.setValue(RiftBlock.BRIEF, true);
            level.setBlockAndUpdate(at, brief);
            level.setBlockAndUpdate(at.below(), Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
            var dark = RiftAnswer.inspect(level, at, brief, player);
            h.assertTrue(!dark.ready() && dark.gap() == RiftAnswer.Gap.UNLIT && at.below().equals(dark.focus()),
                    "a fire in place should need only lighting");
            var fire = Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true);
            level.setBlockAndUpdate(at.north(), fire);
            h.assertTrue(RiftAnswer.inspect(level, at, brief, player).ready(), "unlit neighbour hid a lit one");
            level.setBlockAndUpdate(at.north(), Blocks.AIR.defaultBlockState());
            h.assertFalse(RiftBlock.tryClose(level, at, state), "old full state closed a new brief split");
            level.setBlockAndUpdate(at.below(), Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
            h.assertTrue(RiftAnswer.inspect(level, at, brief, player).ready(), "a lit campfire did not settle the rim");
            player.setItemInHand(InteractionHand.OFF_HAND, shard);
            block.useWithoutItem(brief, level, at, player, hit);
            block.useItemOn(shard, brief, level, at, player, InteractionHand.OFF_HAND, hit);
            h.assertTrue(level.getBlockState(at).equals(brief) && shard.getCount() == 1,
                    "a look spent an offhand seal or closed a ready split");
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, shard);
            block.useItemOn(shard, brief, level, at, player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(level.getBlockState(at).isAir() && shard.isEmpty(), "the portable alternative failed");
            var left = new ItemStack(Items.ECHO_SHARD);
            block.useItemOn(left, brief, level, at, player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(left.getCount() == 1 && !RiftBlock.tryClose(level, at, brief),
                    "a second hand could spend another shard");
            var rod = ReachRegistry.rift(Reach.STRIKEFIELDS).defaultBlockState();
            level.setBlockAndUpdate(at, rod);
            level.setBlockAndUpdate(at.west(), Blocks.LIGHTNING_ROD.defaultBlockState());
            h.assertTrue(RiftAnswer.inspect(level, at, rod, player).gap() == RiftAnswer.Gap.INSULATE,
                    "missing personal grounding should not ask for another rod");
            var solar = ReachRegistry.rift(Reach.LONG_NOON).defaultBlockState();
            level.setBlockAndUpdate(at, solar);
            level.setBlockAndUpdate(at.west(), Blocks.END_ROD.defaultBlockState());
            level.setBlockAndUpdate(at.west().above(), Blocks.STONE.defaultBlockState());
            h.assertTrue(RiftAnswer.inspect(level, at, solar, player).gap() == RiftAnswer.Gap.SHADED,
                    "a shaded collector should point to the roof");
            h.assertFalse(RiftBlock.rimLoaded(level, new BlockPos(-24_000_000, 80, 0)), "distant ground was loaded");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    private static int count(ServerLevel level, BlockPos rift, net.minecraft.world.level.block.Block block) {
        int r = RiftBlock.SPILL, n = 0;
        for (BlockPos p : BlockPos.betweenClosed(rift.offset(-r, -1, -r), rift.offset(r, -1, r))) {
            if (level.getBlockState(p).is(block)) n++;
        }
        return n;
    }
}
