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
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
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
 * The keg used by hand (#498): wheat laid in goes to its inputs, an empty hand takes it back. Let's Do's tea kettle
 * and fermentation barrel through the handlers {@link WorldlyVessels} gives them (#993): one item laid in through the
 * top, the finished goods taken from the bottom; Farm & Charm's stove fed fuel through its side (#2561). Names every
 * vessel by id only, so each test passes (skips) without its mod; {@code -PwithLetsDo} puts HerbalBrews and Vinery on
 * the GameTest server (not yet Farm & Charm, so the stove case skips there).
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

    /** Wheat goes to the kettle's first ingredient slot (1); a cup of tea in its output (0) comes out to the hand. */
    @GameTest(template = "empty")
    public static void teaKettleTakesAndGivesByHand(GameTestHelper helper) {
        layInAndServe(helper, "herbalbrews:tea_kettle", new ItemStack(Items.WHEAT, 3), 1, 0);
    }

    /** An empty wine bottle goes to the barrel's bottle slot (4); a finished wine in its output (5) comes out. */
    @GameTest(template = "empty")
    public static void fermentationBarrelTakesAndGivesByHand(GameTestHelper helper) {
        Item bottle = BuiltInRegistries.ITEM.get(ResourceLocation.parse("vinery:wine_bottle"));
        layInAndServe(helper, "vinery:fermentation_barrel", new ItemStack(bottle, 3), 4, 5);
    }

    /**
     * Farm & Charm's stove by hand (#2561): coal goes through the side to its firebox (slot 4), wheat through the top to
     * its first ingredient slot (1); a dish in its output (0) comes out to an empty hand, then the wheat comes back.
     */
    @GameTest(template = "empty")
    public static void stoveTakesFuelBySideAndServes(GameTestHelper helper) {
        Block stove = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("farm_and_charm:stove"));
        if (stove == Blocks.AIR) {
            helper.succeed();
            return;
        }
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(3, 3, 3), () -> {
            BlockPos rel = new BlockPos(1, 2, 1), pos = helper.absolutePos(rel);
            helper.setBlock(rel, stove);
            if (!(helper.getLevel().getBlockEntity(pos) instanceof Container inv)) {
                helper.fail("The stove has no container block entity");
                return;
            }
            ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), BREWER);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL, 3));
            feed(helper, pos, player);
            if (!inv.getItem(4).is(Items.COAL)) {
                helper.fail("Coal should go to the stove's firebox (slot 4) through its side");
                return;
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 3));
            feed(helper, pos, player);
            if (!inv.getItem(1).is(Items.WHEAT)) {
                helper.fail("Wheat should go to the stove's first ingredient slot (1) through its top");
                return;
            }
            inv.setItem(0, new ItemStack(Items.BREAD));
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            feed(helper, pos, player);
            if (!player.getMainHandItem().is(Items.BREAD) || !inv.getItem(0).isEmpty()) {
                helper.fail("An empty hand should take the stove's dish from its output");
                return;
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            feed(helper, pos, player);
            if (!player.getMainHandItem().is(Items.WHEAT)) {
                helper.fail("With no dish, an empty hand should take the last ingredient back");
                return;
            }
            helper.succeed();
        });
    }

    /** Uses the stove as its hook does: fuel through the side first, anything else through the top first. */
    private static void feed(GameTestHelper helper, BlockPos pos, ServerPlayer player) {
        HandFed.use(helper.getLevel(), pos, player, InteractionHand.MAIN_HAND, false,
                HandFed.fuelFirst(player.getMainHandItem(), Direction.NORTH));
    }

    private static void layInAndServe(GameTestHelper helper, String vessel, ItemStack held, int inputSlot, int outputSlot) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(vessel));
        if (block == Blocks.AIR || held.isEmpty()) {
            helper.succeed();
            return;
        }
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(3, 3, 3), () -> {
            BlockPos rel = new BlockPos(1, 2, 1), pos = helper.absolutePos(rel);
            helper.setBlock(rel, block);
            if (!(helper.getLevel().getBlockEntity(pos) instanceof Container inv)) {
                helper.fail(vessel + " has no container block entity");
                return;
            }
            Item laid = held.getItem();
            ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), BREWER);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            if (!HandFed.use(helper.getLevel(), pos, player, InteractionHand.MAIN_HAND)) {
                helper.fail(vessel + " took nothing by hand: no item handler on its top");
                return;
            }
            if (!inv.getItem(inputSlot).is(laid) || player.getMainHandItem().getCount() != 2) {
                helper.fail("One " + laid + " should sit in " + vessel + "'s slot " + inputSlot + ", two in the hand");
                return;
            }
            ItemStack finished = new ItemStack(Items.POTION);
            inv.setItem(outputSlot, finished.copy());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            HandFed.use(helper.getLevel(), pos, player, InteractionHand.MAIN_HAND);
            if (!player.getMainHandItem().is(Items.POTION) || !inv.getItem(outputSlot).isEmpty()) {
                helper.fail("An empty hand should take " + vessel + "'s finished goods from its bottom");
                return;
            }
            helper.succeed();
        });
    }
}
