package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.smelting.SinteringFurnace;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** One survival-paid furnace fitting can be recovered only once. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRefund38GameTest {
    private FitRefund38GameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="fit_refund_38")
    public static void paidFurnaceSocketReturnsExactlyOnce(GameTestHelper h) {
        h.assertTrue(FormGameTest.placeable(SinteringFurnace.ID), "furnace fixture unavailable");
        var hammer = FormGameTest.hammer();
        h.assertTrue(!hammer.isEmpty() && FormService.isTool(hammer), "forming tool unavailable");
        var frame = FormGameTest.build(h, SinteringFurnace.ID, hammer);
        var level = h.getLevel();
        try {
            h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "formation failed");
            var master = (FormedMasterBlockEntity) level.getBlockEntity(h.absolutePos(frame.controller()));
            h.assertTrue(master != null, "missing furnace master");
            BlockPos at = null;
            Direction face = null;
            FrameSocket.Role role = null;
            for (var relative : frame.placed().keySet()) {
                var pos = h.absolutePos(relative);
                if (!(level.getBlockState(pos).getBlock() instanceof FrameSocket)
                        || !(level.getBlockEntity(pos) instanceof FormedPartBlockEntity part)) continue;
                for (var side : Direction.Plane.HORIZONTAL) {
                    for (var candidate : new FrameSocket.Role[]{FrameSocket.Role.INPUT, FrameSocket.Role.OUTPUT,
                            FrameSocket.Role.FLUID, FrameSocket.Role.DRAIN, FrameSocket.Role.RECEIVER,
                            FrameSocket.Role.PANEL, FrameSocket.Role.SIGNAL}) {
                        if (part.rack().role(side) == FrameSocket.Role.FRAME
                                && FrameSocket.allows(master, pos, candidate, side) && FrameSocket.clear(level, pos, side)) {
                            at = pos; face = side; role = candidate; break;
                        }
                    }
                    if (at != null) break;
                }
                if (at != null) break;
            }
            h.assertTrue(at != null, "no clear furnace fitting site");
            var part = (FormedPartBlockEntity) level.getBlockEntity(at);
            var socket = (FrameSocket) level.getBlockState(at).getBlock();
            var actor = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "FurnaceFitter"));
            actor.getAbilities().mayBuild = true;
            actor.getAbilities().instabuild = false;
            actor.setPos(at.relative(face, 2).getCenter());
            var offered = FacadeItem.stack(role, PanelGrade.PRIMITIVE);
            var expected = offered.copy();
            var hit = new BlockHitResult(Vec3.atCenterOf(at), face, at, false);
            actor.setItemInHand(InteractionHand.MAIN_HAND, offered);
            socket.useItemOn(offered, level.getBlockState(at), level, at, actor, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(offered.isEmpty(), "installation did not debit one component");
            h.assertTrue(part.rack().role(face) == role
                    && ItemStack.isSameItemSameComponents(part.rack().item(face), expected)
                    && part.rack().item(face).getCount() == 1, "paid component not installed");
            h.assertTrue(actor.getInventory().countItem(expected.getItem()) == 0, "component remains in inventory");
            actor.setItemInHand(InteractionHand.MAIN_HAND, hammer);
            socket.useItemOn(hammer, level.getBlockState(at), level, at, actor, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(part.rack().role(face) == FrameSocket.Role.FRAME && part.rack().item(face).isEmpty(),
                    "recovery did not neutralize the socket");
            h.assertTrue(actor.getInventory().countItem(expected.getItem()) == 1, "recovery did not return exactly one");
            boolean exact = false;
            for (int i = 0; i < actor.getInventory().getContainerSize(); i++) {
                var returned = actor.getInventory().getItem(i);
                if (ItemStack.isSameItemSameComponents(returned, expected) && returned.getCount() == 1) exact = true;
            }
            h.assertTrue(exact, "returned stack differs from paid component");
            socket.useItemOn(hammer, level.getBlockState(at), level, at, actor, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(actor.getInventory().countItem(expected.getItem()) == 1
                    && part.rack().role(face) == FrameSocket.Role.FRAME && part.rack().item(face).isEmpty(),
                    "repeated recovery duplicated stock or restored the socket");
            h.succeed();
        } finally {
            FormGameTest.clear(h, frame);
        }
    }
}
