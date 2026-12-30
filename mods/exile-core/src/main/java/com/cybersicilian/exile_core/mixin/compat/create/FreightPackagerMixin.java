package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.Freight;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.repackager.RepackagerBlockEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = {PackagerBlockEntity.class, RepackagerBlockEntity.class}, remap = false)
abstract class FreightPackagerMixin {
    @Inject(method = "unwrapBox", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$sealed(ItemStack parcel, boolean simulate, CallbackInfoReturnable<Boolean> cir) {
        if (Freight.sealed(parcel)) cir.setReturnValue(false);
    }
}
