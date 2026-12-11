package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A wild maple's sap tap (#1311): a glass bottle at a full {@code exile_core:maple_sap_tap} pod takes Autumnity's sap
 * bottle and empties the pod; a bowl there does nothing. The pod is set without neighbour updates, so it needs no trunk.
 * The pod is Exile Core's and the bottle Autumnity's, so a Wilderness GameTest server without either passes it (#1587).
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class SapTappingGameTest {
    private SapTappingGameTest() {}

    @GameTest(template = "empty")
    public static void glassBottleTapsFullMapleSapTap(GameTestHelper helper) {
        if (!ModList.get().isLoaded("exile_core") || !ModList.get().isLoaded("autumnity")) {
            helper.succeed();
            return;
        }
        Block pod = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("exile_core", "maple_sap_tap"));
        helper.assertTrue(pod.defaultBlockState().is(RubberTapping.SAP_TAPS), "maple_sap_tap is in #exile_wilderness:sap_taps");
        IntegerProperty age = (IntegerProperty) pod.getStateDefinition().getProperty("age");
        int full = age.getPossibleValues().stream().max(Integer::compare).orElseThrow();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlock(at, pod.defaultBlockState().setValue(age, full), Block.UPDATE_CLIENTS);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL));
        click(player, at);
        helper.assertTrue(player.getMainHandItem().is(Items.BOWL), "a bowl takes nothing from a sap tap");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        click(player, at);
        ResourceLocation got = BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem());
        helper.assertTrue(got.equals(ResourceLocation.fromNamespaceAndPath("autumnity", "sap_bottle")), "glass bottle became " + got);
        BlockState after = helper.getLevel().getBlockState(at);
        helper.assertTrue(after.is(pod) && after.getValue(age) == 0, "the tap is emptied");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pineResinTapYieldsResinByHandOrBottle(GameTestHelper helper) {
        if (!ModList.get().isLoaded("exile_core") || !ModList.get().isLoaded("meadow")) {
            helper.succeed();
            return;
        }
        Block pod = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("exile_core", "pine_resin_tap"));
        helper.assertTrue(pod.defaultBlockState().is(RubberTapping.RESIN_TAPS), "pine_resin_tap is in #exile_wilderness:resin_taps");
        IntegerProperty age = (IntegerProperty) pod.getStateDefinition().getProperty("age");
        int full = age.getPossibleValues().stream().max(Integer::compare).orElseThrow();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlock(at, pod.defaultBlockState().setValue(age, full), Block.UPDATE_CLIENTS);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(player, at);
        helper.assertTrue(player.getMainHandItem().is(RingBlocks.PINE_RESIN.get()), "empty hand collects pine resin");
        helper.assertTrue(helper.getLevel().getBlockState(at).getValue(age) == 0, "the tap is emptied");

        helper.getLevel().setBlock(at, pod.defaultBlockState().setValue(age, full), Block.UPDATE_CLIENTS);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        click(player, at);
        helper.assertTrue(player.getInventory().countItem(RingBlocks.PINE_RESIN.get()) >= 1, "glass bottle also collects pine resin");
        helper.assertTrue(helper.getLevel().getBlockState(at).getValue(age) == 0, "the tap is emptied again");
        helper.succeed();
    }

    private static void click(Player player, BlockPos at) {
        RubberTapping.onRightClickBlock(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, at,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false)));
    }
}
