package com.cybersicilian.exile_tinkers.act0;

import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The first bench (docs/act0-first-hour.md step 4): a bare hand on a log peels it and sheds a bark strip; a crafting
 * mat used on top of the peeled log turns it into that wood's stump and is used up; sneaking with a bare hand peels
 * nothing (that is Carry On's lift).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class CraftingMatGameTest {
    private static final BlockPos LOG = new BlockPos(1, 1, 1);

    private CraftingMatGameTest() {
    }

    /** The shared fake player (a mock player can't take Mantle's held-item packets), bare-handed and standing. */
    private static ServerPlayer hand(GameTestHelper helper, boolean sneaking) {
        ServerPlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(sneaking);
        return player;
    }

    /** Bark strips lying around the log (the "empty" template is one block, so GameTest's own item search misses them). */
    private static int strips(GameTestHelper helper) {
        AABB around = new AABB(helper.absolutePos(LOG)).inflate(2);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(Act0.BARK_STRIP.get())).size();
    }

    private static BlockHitResult top(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(LOG);
        return new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false);
    }

    @GameTest(template = "empty")
    public static void peelThenLayTheMat(GameTestHelper helper) {
        helper.setBlock(LOG, Blocks.OAK_LOG);
        ServerPlayer player = hand(helper, false);
        CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, helper.absolutePos(LOG), top(helper));
        helper.assertBlockPresent(Blocks.STRIPPED_OAK_LOG, LOG);
        helper.assertTrue(strips(helper) == 1, "one bark strip shed, got " + strips(helper));

        ItemStack mat = new ItemStack(CraftingRegistry.CRAFTING_MAT.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, mat);
        mat.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, top(helper)));
        helper.assertBlockPresent(CraftingRegistry.STUMPS.get("oak").get(), LOG);
        helper.assertTrue(mat.getCount() == 1, "the mat is used up, got " + mat.getCount());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sneakingPeelsNothing(GameTestHelper helper) {
        helper.setBlock(LOG, Blocks.BIRCH_LOG);
        ServerPlayer player = hand(helper, true);
        CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, helper.absolutePos(LOG), top(helper));
        helper.assertBlockPresent(Blocks.BIRCH_LOG, LOG);
        helper.assertTrue(strips(helper) == 0, "no bark strip, got " + strips(helper));
        player.setShiftKeyDown(false);
        helper.succeed();
    }
}
