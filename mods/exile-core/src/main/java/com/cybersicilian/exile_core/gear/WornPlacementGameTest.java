package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@link WornPlacement}: a block item worn in use stays in hand; fresh ones, food and block entities still place. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WornPlacementGameTest {
    private WornPlacementGameTest() {}

    @GameTest(template = "empty")
    public static void wornBlockItemsDoNotPlace(GameTestHelper helper) {
        helper.assertTrue(!placed(helper, worn(Items.COBBLESTONE), 0, Blocks.COBBLESTONE), "worn cobblestone placed");
        helper.assertTrue(placed(helper, new ItemStack(Items.COBBLESTONE), 1, Blocks.COBBLESTONE), "fresh cobblestone did not place");
        helper.assertTrue(placed(helper, worn(Items.CHEST), 2, Blocks.CHEST), "a worn chest (block entity) did not place");
        ItemStack food = worn(Items.CAKE);
        food.set(DataComponents.FOOD, Foods.BREAD);
        helper.assertTrue(placed(helper, food, 3, Blocks.CAKE), "worn food did not place");
        helper.succeed();
    }

    private static ItemStack worn(net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        stack.set(DataComponents.MAX_DAMAGE, 10);
        stack.set(DataComponents.DAMAGE, 3);
        return stack;
    }

    /** Uses {@code stack} on top of a fresh stone floor block at column {@code x} and says whether {@code block} landed. */
    private static boolean placed(GameTestHelper helper, ItemStack stack, int x, Block block) {
        BlockPos floor = new BlockPos(x, 1, 1);
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(floor.above(), Blocks.AIR);
        ServerPlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(floor);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
        return helper.getBlockState(floor.above()).is(block);
    }
}
