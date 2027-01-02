package com.cybersicilian.exile_core.storage;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Nightly .11. A measure is a sample of the desired hand stack, never a source of items. */
final class BarrelMeasure {
    private BarrelMeasure() {}

    static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getFace() != Direction.UP) return;
        var level = event.getLevel();
        var player = event.getEntity();
        if (player.isSpectator() || !level.mayInteract(player, event.getPos())
                || !(level.getBlockEntity(event.getPos()) instanceof StorageBoxBlockEntity box)
                || !(box.getBlockState().getBlock() instanceof PackBarrelBlock)) return;

        ItemStack held = event.getItemStack();
        boolean teaching = player.isSecondaryUseActive();
        if (teaching && !held.isEmpty() && !held.isStackable()) return;
        // A regular tap predicts the usual box interaction on the client. Only the server reads stock.
        if (!teaching && (level.isClientSide() || !box.matchesMeasure(held))) return;
        if (player instanceof ServerPlayer server) {
            if (teaching) {
                if (!held.isEmpty() && !BoxTray.takes(box, held)) return;
                box.setMeasure(held);
                server.displayClientMessage(held.isEmpty()
                        ? Component.translatable("exile_core.barrel.measure.clear")
                        : Component.translatable("exile_core.barrel.measure.set", held.getHoverName(), held.getCount()), true);
            } else {
                int target = box.measureCount();
                int moved = fill(box, held, target);
                if (moved > 0) {
                    server.getInventory().setChanged();
                    box.jog();
                }
                server.displayClientMessage(Component.translatable("exile_core.barrel.measure.fill",
                        held.getHoverName(), held.getCount(), target), true);
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
    }

    /** Draw only from accessible slots. A short supply is useful and leaves the target intact. */
    static int fill(StorageBoxBlockEntity box, ItemStack held, int target) {
        int missing = Math.min(target, held.getMaxStackSize()) - held.getCount();
        int moved = 0;
        for (int slot = 0; slot < box.openSlots() && moved < missing; slot++) {
            if (!ItemStack.isSameItemSameComponents(held, box.getItem(slot))) continue;
            ItemStack drawn = box.removeItem(slot, missing - moved);
            held.grow(drawn.getCount());
            moved += drawn.getCount();
        }
        return moved;
    }
}
