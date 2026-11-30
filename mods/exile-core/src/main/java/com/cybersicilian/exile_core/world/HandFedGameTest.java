package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The keg used by hand (#498): wheat laid in goes to its inputs, an empty hand takes it back. Names the keg by id
 * only, so the test passes (skips) without Brewin' and Chewin'.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HandFedGameTest {
    private static final ResourceLocation KEG = ResourceLocation.fromNamespaceAndPath("brewinandchewin", "keg");
    private static final GameProfile BREWER =
            new GameProfile(java.util.UUID.fromString("4a7e0000-0000-4000-8000-000000000498"), "hand_fed_test");

    private HandFedGameTest() {}

    @GameTest(template = "empty")
    public static void kegTakesAndGivesByHand(GameTestHelper helper) {
        Block keg = BuiltInRegistries.BLOCK.get(KEG);
        if (keg == Blocks.AIR) {
            helper.succeed();
            return;
        }
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(3, 3, 3), () -> {
            BlockPos rel = new BlockPos(1, 2, 1), pos = helper.absolutePos(rel);
            helper.setBlock(rel, keg);
            ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), BREWER);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 3));
            if (!HandFed.use(helper.getLevel(), pos, player, InteractionHand.MAIN_HAND)) {
                helper.fail("The keg took no wheat by hand");
                return;
            }
            IItemHandler top = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
            if (top == null || !top.getStackInSlot(0).is(Items.WHEAT) || player.getMainHandItem().getCount() != 2) {
                helper.fail("One wheat should sit in the keg's first input, two in the hand");
                return;
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            HandFed.use(helper.getLevel(), pos, player, InteractionHand.MAIN_HAND);
            if (!player.getMainHandItem().is(Items.WHEAT) || !top.getStackInSlot(0).isEmpty()) {
                helper.fail("An empty hand should take the wheat back");
                return;
            }
            helper.succeed();
        });
    }
}
