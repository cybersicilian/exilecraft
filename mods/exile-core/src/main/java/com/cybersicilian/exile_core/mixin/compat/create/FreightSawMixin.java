package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.Freight;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SawBlockEntity.class, remap = false)
abstract class FreightSawMixin {
    /** At this point the saw has already cleared its input. Return the intact parcel as the sole output. */
    @WrapOperation(method = "applyRecipe", at = @At(value = "INVOKE", target =
            "Lcom/simibubi/create/content/logistics/box/PackageItem;getContents(Lnet/minecraft/world/item/ItemStack;)Lnet/neoforged/neoforge/items/ItemStackHandler;"), require = 1)
    private ItemStackHandler exile$passThrough(ItemStack parcel, Operation<ItemStackHandler> contents) {
        if (!Freight.sealed(parcel)) return contents.call(parcel);
        var output = new ItemStackHandler(1);
        output.setStackInSlot(0, parcel.copy());
        return output;
    }
}
