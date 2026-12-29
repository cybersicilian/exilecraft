package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.body.BodyInit;
import com.cybersicilian.exile_core.pickpocket.LiftedMark;
import com.mojang.authlib.GameProfile;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownGesturesGameTest {
    private static ServerPlayer visitor(GameTestHelper helper, TownspersonEntity person, ItemStack stack) {
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "town_gesture"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.moveTo(person.getX() + 2, person.getY(), person.getZ());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setShiftKeyDown(true);
        player.lookAt(Anchor.EYES, person.getEyePosition());
        return player;
    }

    @GameTest(template = "empty", batch = "town_gestures")
    public static void bandageOnlyPaysForHealthRestored(GameTestHelper helper) {
        var person = TownShopGameTest.shop(helper, "smith").entity();
        ItemStack wraps = new ItemStack(BodyInit.BANDAGE.get(), 2);
        var player = visitor(helper, person, wraps);
        person.setHealth(person.getMaxHealth());
        person.mobInteract(player, InteractionHand.MAIN_HAND);
        if (wraps.getCount() != 2) helper.fail("Full health consumed a bandage");
        person.setHealth(person.getMaxHealth() - 5);
        wraps.set(LiftedMark.TYPE.get(), new LiftedMark(UUID.randomUUID(), "Owner"));
        person.mobInteract(player, InteractionHand.MAIN_HAND);
        if (wraps.getCount() != 2 || person.getHealth() != person.getMaxHealth() - 5) helper.fail("Used stolen supplies");
        wraps.remove(LiftedMark.TYPE.get());
        person.listenTo(player);
        person.mobInteract(player, InteractionHand.MAIN_HAND);
        if (wraps.getCount() != 2) helper.fail("Interrupted a conversation");
        person.listenTo(null);
        person.mobInteract(player, InteractionHand.MAIN_HAND);
        if (person.getHealth() != person.getMaxHealth() - 1 || wraps.getCount() != 1) helper.fail("Expected two hearts for one wrap");
        person.mobInteract(player, InteractionHand.MAIN_HAND);
        if (wraps.getCount() != 1) helper.fail("Double use bypassed recovery");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "town_gestures")
    public static void demonstrationDoesNotTransact(GameTestHelper helper) {
        var shop = TownShopGameTest.shop(helper, "cook");
        var person = shop.entity();
        var stock = Map.copyOf(shop.market().stockView());
        var player = visitor(helper, person, new ItemStack(Items.STICK));
        player.setShiftKeyDown(false);
        if (TownGestures.tryUse(player, person)) helper.fail("Standing use must still open talk");
        player.setShiftKeyDown(true);
        person.mobInteract(player, InteractionHand.MAIN_HAND);
        if (!person.swinging || !player.getMainHandItem().is(Items.STICK)
                || !shop.market().stockView().equals(stock)) helper.fail("Expected a demonstration without exchanging goods");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "town_gestures")
    public static void makesWayOnlyOnClearGround(GameTestHelper helper) {
        var person = TownShopGameTest.shop(helper, "smith").entity();
        var player = visitor(helper, person, ItemStack.EMPTY);
        if (TownGestures.tryUse(player, person)) helper.fail("Empty hand belongs to other interactions");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        player.lookAt(Anchor.EYES, person.position().add(0, 0.1, 0));
        person.setNoAi(false);
        person.setOnGround(true);
        BlockPos at = helper.relativePos(person.blockPosition());
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at.north(), Blocks.STONE);
        helper.setBlock(at.west(), Blocks.STONE);
        helper.setBlock(at.south().below(), Blocks.STONE);
        helper.setBlock(at.south(), Blocks.STONE);
        person.mobInteract(player, InteractionHand.MAIN_HAND);
        if (!person.getNavigation().isDone()) helper.fail("No path should pass through a wall");
        person.pauseGestures(0);
        helper.setBlock(at.south(), Blocks.AIR);
        person.mobInteract(player, InteractionHand.MAIN_HAND);
        var path = person.getNavigation().getPath();
        if (path == null || !path.getTarget().equals(person.blockPosition().south())) helper.fail("Missed the open side");
        helper.succeed();
    }
}
