package com.cybersicilian.exile_core.mixin.compat.pack;

import com.cybersicilian.exile_core.storage.InventoryLock;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.p3pp3rf1y.sophisticatedcore.util.InventoryHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sophisticated's "transfer to inventory" writes your inventory directly, past {@code storage/InventoryLockMixin}
 * (#402). It reads each slot first, merging into matching stacks and noting the empty ones to fill, so a locked slot
 * read as full (and matching nothing) is left alone.
 */
@Mixin(value = InventoryHelper.class, remap = false)
abstract class TransferLockedRowsMixin {
    /** Full, and like nothing a backpack holds. */
    private static final ItemStack LOCKED = new ItemStack(Items.STRUCTURE_VOID);

    @WrapOperation(method = "mergeIntoPlayerInventory(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;I)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack exile$lockedReadsFull(Inventory inventory, int slot, Operation<ItemStack> original, Player player) {
        return InventoryLock.isLocked(player, slot) ? LOCKED : original.call(inventory, slot);
    }
}
