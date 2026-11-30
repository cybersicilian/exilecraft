package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.storage.StorageRules;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create's toolbox keeps tools, not building blocks (#919): its slots refuse placeable blocks. Pseudo: skipped without Create. */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.equipment.toolbox.ToolboxInventory", remap = false)
abstract class ToolboxBlocksMixin {
    @Inject(method = "isItemValid(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$noBlocks(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (StorageRules.refusedInItemStorage(stack)) cir.setReturnValue(false);
    }
}
