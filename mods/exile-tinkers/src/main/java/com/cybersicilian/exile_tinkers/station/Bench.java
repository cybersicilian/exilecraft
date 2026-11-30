package com.cybersicilian.exile_tinkers.station;

import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.joml.Vector3f;

/**
 * What the vanilla-block stations share: taking the click, popping results out of the block's top, and what a worker
 * makes (docs/station-work.md, #692). A player's work pops out of the block; a townsperson's lies on the block in
 * {@link #OUT} slots until it takes it into its out crate ({@code Step.Take}), so a full crate leaves it there.
 */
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

    /** The slots a worker's finished work lies in: {@code out0}, {@code out1}, ... */
    static final String OUT = "out";

    /** Hands what a station made to whoever worked it: popped out for a player, set down on the block for a worker. */
    static void deliver(ServerLevel level, BlockPos pos, Worker who, List<ItemStack> made) {
        if (who.asPlayer().isPresent()) {
            made.forEach(stack -> pop(level, pos, stack));
            return;
        }
        for (int i = 0; i < made.size(); i++) {
            Worktop.place(level, pos, OUT + i, made.get(i), new Vector3f((i % 3 - 1) * 0.25F, 0F, (i / 3 - 0.5F) * 0.25F));
        }
    }

    /** The first finished piece a worker left on the block. */
    static Optional<Worktop.Placed> output(ServerLevel level, BlockPos pos) {
        return Worktop.items(level, pos).stream().filter(p -> p.slot().startsWith(OUT)).findFirst();
    }

    /** Takes the first finished piece off the block, or {@link ItemStack#EMPTY}. */
    static ItemStack takeOutput(ServerLevel level, BlockPos pos) {
        return output(level, pos).map(p -> Worktop.take(level, pos, p.slot())).orElse(ItemStack.EMPTY);
    }

    /** A player's empty hand gathers what a worker left on the block; false when there was none. */
    static boolean gatherOutput(ServerLevel level, BlockPos pos, Player player) {
        boolean any = false;
        for (ItemStack s = takeOutput(level, pos); !s.isEmpty(); s = takeOutput(level, pos)) {
            handBack(player, s);
            any = true;
        }
        return any;
    }

    /** Back to whoever worked it: a player's hand, else the worker's own place for things. */
    static void handBack(Worker who, ItemStack stack) {
        who.asPlayer().ifPresentOrElse(p -> handBack(p, stack), () -> who.receive(stack));
    }
}
