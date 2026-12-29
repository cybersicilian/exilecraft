package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Work the mortar with two occupied hands, then follow that same stack into a water cauldron (#3755). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MortarGameTest {
    private static final InteractionHand MAIN = InteractionHand.MAIN_HAND;
    private static final InteractionHand OFF = InteractionHand.OFF_HAND;

    private MortarGameTest() {}

    @GameTest(template = "room7")
    public static void mortarRejectsTheWrongStockAndWorksInEitherHand(GameTestHelper h) {
        ServerPlayer player = MockPlayers.join(h, "Millhand");
        try {
            player.moveTo(h.absolutePos(new BlockPos(2, 2, 3)).getCenter());
            player.setItemInHand(OFF, new ItemStack(AlchemyRegistry.MORTAR.get()));
            player.setItemInHand(MAIN, ItemStack.EMPTY);
            h.assertTrue(use(player, OFF) == InteractionResult.PASS, "empty mortar with no ingredient took the action");
            ItemStack wrong = new ItemStack(Items.BEDROCK);
            player.setItemInHand(MAIN, wrong);
            h.assertTrue(use(player, OFF) == InteractionResult.FAIL && wrong.getCount() == 1
                    && !wrong.has(AlchemyRegistry.GRIND.get()), "a non-ingredient went through the mortar");
            ItemStack sugar = new ItemStack(Items.SUGAR);
            player.setItemInHand(MAIN, sugar);
            h.assertTrue(use(player, OFF).consumesAction() && MortarItem.grind(sugar) == 0.25f,
                    "the off-hand mortar did not grind sugar in the main hand");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    @GameTest(template = "room7")
    public static void fourPestleStrokesCarryTheFullPathIntoThePot(GameTestHelper h) {
        BlockPos pot = new BlockPos(3, 2, 3);
        h.setBlock(pot.below(), Blocks.CAMPFIRE);
        h.setBlock(pot, AlchemyRegistry.CAULDRON.get());
        BlockPos at = h.absolutePos(pot);
        ServerPlayer player = MockPlayers.join(h, "Apothecary");
        try {
            player.moveTo(at.south().getCenter());
            var mortar = AlchemyRegistry.MORTAR.get();
            player.setItemInHand(MAIN, new ItemStack(mortar));
            ItemStack sugar = new ItemStack(Items.SUGAR, 8);
            player.setItemInHand(OFF, sugar);
            for (int stroke = 1; stroke <= 5; stroke++) {
                float expected = Math.min(4, stroke) * 0.25f;
                h.assertTrue(use(player, MAIN).consumesAction(), "pestle refused stroke " + stroke);
                h.assertTrue(sugar.getCount() == 8 && MortarItem.grind(sugar.copy()) == expected,
                        "lost stock or wrong grind after stroke " + stroke);
                h.assertTrue(use(player, MAIN) == InteractionResult.PASS && MortarItem.grind(sugar) == expected,
                        "an extra stroke passed during cooldown");
                for (int tick = 0; tick < 8; tick++) {
                    h.assertTrue(player.getCooldowns().isOnCooldown(mortar), "pestle recovered before tick 8");
                    player.getCooldowns().tick();
                }
                h.assertFalse(player.getCooldowns().isOnCooldown(mortar), "pestle still locked after tick 8");
            }
            var lines = new ArrayList<Component>();
            MortarItem.groundTooltip(sugar, lines);
            h.assertTrue(lines.size() == 1 && lines.getFirst().getString().equals(
                    Component.translatable("exile_core.alchemy.ground", 100).getString()), "missing full-grind tooltip");
            player.setItemInHand(OFF, ItemStack.EMPTY);
            pour(player, at, new ItemStack(Items.WATER_BUCKET));
            pour(player, at, sugar);
            var potEntity = (AlchemistCauldronBlockEntity) h.getLevel().getBlockEntity(at);
            h.assertTrue(potEntity != null && "water".equals(potEntity.mapId()), "failed to start the water map");
            var brew = potEntity.cauldron();
            h.assertTrue(sugar.getCount() == 7 && MortarItem.grind(sugar) == 1, "expected seven ground sugar left");
            h.assertTrue(brew != null && brew.pendingPath().size() == 1
                    && brew.pendingPath().getFirst().x() - brew.marker().x() == 2.0,
                    "a full grind must queue two map units before the first stir");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    private static InteractionResult use(ServerPlayer player, InteractionHand hand) {
        return player.gameMode.useItem(player, player.serverLevel(), player.getItemInHand(hand), hand);
    }

    private static void pour(ServerPlayer player, BlockPos at, ItemStack stack) {
        player.setItemInHand(MAIN, stack);
        var level = player.serverLevel();
        level.getBlockState(at).useItemOn(stack, level, player, MAIN, new BlockHitResult(at.getCenter(), Direction.UP, at, false));
    }
}
