package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.storage.StorageRules;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/**
 * The chest rule for Create's bulk stores (#919): an item vault's and Create Connected's item silo's inventories refuse
 * placeable blocks ({@link StorageRules#refusedInItemStorage}), so funnels, chutes and hands can't fill them with
 * stone. Each store's handler is an anonymous {@link ItemStackHandler} that keeps the default {@code isItemValid};
 * this adds the override. Pseudo: skipped without the mod.
 */
@Pseudo
@Mixin(targets = {"com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity$1",
        "com.hlysine.create_connected.content.itemsilo.ItemSiloBlockEntity$1"}, remap = false)
abstract class CreateStoreBlocksMixin extends ItemStackHandler {
    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return !StorageRules.refusedInItemStorage(stack) && super.isItemValid(slot, stack);
    }
}
