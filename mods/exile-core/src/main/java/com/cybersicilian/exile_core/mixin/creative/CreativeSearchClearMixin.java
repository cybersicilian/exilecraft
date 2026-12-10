package com.cybersicilian.exile_core.mixin.creative;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeSearchClearMixin {
    @WrapOperation(method = "refreshSearchResults", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;clear()V"))
    private void exile$clearSearchResults(NonNullList<ItemStack> results, Operation<Void> original) {
        // Vanilla's resizable result list has no default. AbstractList.clear() shifts it once per stack (#3077).
        if (results.getClass() == NonNullList.class && results instanceof CreativeResultsAccess access
                && access.exile$defaultValue() == null) {
            List<?> backing = access.exile$backingList();
            if (backing.getClass() == ArrayList.class) {
                backing.clear();
                return;
            }
        }
        original.call(results);
    }
}
