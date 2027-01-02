package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.chemistry.dissolving.DissolvingPlant;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A paid plant panel returns once when removed. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRefund26GameTest {
    private FitRefund26GameTest() {}

    @GameTest(template = "empty", batch = "fit_refund_26")
    public static void plantPanelPaidAndRecoveredOnce(GameTestHelper h) {
        var hammer = FormGameTest.hammer();
        h.assertTrue(!hammer.isEmpty(), "forming tool required for recovery");
        var f = FormGameTest.build(h, DissolvingPlant.ID, hammer);
        var cell = f.controller().offset(-1, 0, 1);
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:bronze_machine_frame")).orElseThrow();
        h.setBlock(cell, frame);
        var player = MockPlayers.join(h, "PlantPanelFitter");
        try {
            h.assertTrue(!player.getAbilities().instabuild && player.mayBuild(), "survival fitter required");
            h.assertTrue(FormGameTest.strikeAt(h, f.controller(), hammer) == FormService.Outcome.FORMED, "plant formation");
            var world = h.getLevel();
            var pos = h.absolutePos(cell);
            var side = Direction.SOUTH;
            player.setPos(pos.relative(side, 2).getBottomCenter());
            var hit = new BlockHitResult(pos.getCenter().relative(side, .5), side, pos, false);
            var paid = FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.BRONZE);
            h.assertTrue(!paid.isEmpty() && paid.getCount() == 1, "panel material missing");
            var item = paid.getItem();
            int before = player.getInventory().countItem(item);
            player.setItemInHand(InteractionHand.MAIN_HAND, paid);
            world.getBlockState(pos).useItemOn(paid, world, player, InteractionHand.MAIN_HAND, hit);
            var part = (FormedPartBlockEntity) world.getBlockEntity(pos);
            h.assertTrue(paid.isEmpty() && part.rack().role(side) == FrameSocket.Role.PANEL
                    && part.rack().item(side).is(item) && part.rack().item(side).getCount() == 1, "panel payment or installation failed");
            player.setItemInHand(InteractionHand.MAIN_HAND, hammer);
            world.getBlockState(pos).useItemOn(hammer, world, player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(player.getInventory().countItem(item) == before + 1
                    && part.rack().role(side) == FrameSocket.Role.FRAME && part.rack().item(side).isEmpty(), "panel refund or neutralization failed");
            world.getBlockState(pos).useItemOn(hammer, world, player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(player.getInventory().countItem(item) == before + 1
                    && part.rack().role(side) == FrameSocket.Role.FRAME && part.rack().item(side).isEmpty(), "repeated recovery duplicated panel");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
            FormGameTest.clear(h, f);
        }
    }
}
