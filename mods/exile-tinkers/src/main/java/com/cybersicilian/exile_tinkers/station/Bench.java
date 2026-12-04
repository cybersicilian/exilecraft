package com.cybersicilian.exile_tinkers.station;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** What the vanilla-block stations share: taking the click, popping results out of the block's top, a hint line. */
final class Bench {
    private Bench() {
    }

    /** The station takes this use: the hand swings, and neither the block's nor the item's own use runs. */
    static void consume(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    static void pop(ServerLevel level, BlockPos pos, ItemStack stack) {
        Block.popResourceFromFace(level, pos, Direction.UP, stack);
    }

    /** Back to the player: the hand if it is empty, else the inventory, else the ground. */
    static void handBack(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        } else {
            player.getInventory().placeItemBackInInventory(stack);
        }
    }

    static void say(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }
}
