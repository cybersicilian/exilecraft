package com.cybersicilian.exile_core.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Send hand recipes through the server event bus with a real inventory slot and block position. */
public final class Handwork {
    private Handwork() {}

    public static void use(GameTestHelper h, ServerPlayer player, BlockPos relative, ItemStack held) {
        use(h, player, relative, held, Direction.UP);
    }

    public static void use(GameTestHelper h, ServerPlayer player, BlockPos relative, ItemStack held, Direction face) {
        BlockPos at = h.absolutePos(relative);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.setShiftKeyDown(true);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, at,
                new BlockHitResult(at.getCenter().relative(face, 0.5), face, at, false)));
    }

    public static ItemStack stack(ServerPlayer player, ItemStack target, ItemStack carried) {
        var slot = player.inventoryMenu.getSlot(9);
        slot.set(target);
        NeoForge.EVENT_BUS.post(new ItemStackedOnOtherEvent(carried, target, slot, ClickAction.SECONDARY, player,
                SlotAccess.NULL));
        return slot.getItem();
    }
}
