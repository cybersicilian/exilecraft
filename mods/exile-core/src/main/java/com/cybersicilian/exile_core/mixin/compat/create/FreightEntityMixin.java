package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.Freight;
import com.simibubi.create.content.logistics.box.PackageEntity;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PackageEntity.class, remap = false)
abstract class FreightEntityMixin {
    @Shadow public ItemStack box;

    /** Create asks the upper package whether the lower box is a supporting surface. */
    @Inject(method = "canCollideWith", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$noLoad(Entity below, CallbackInfoReturnable<Boolean> cir) {
        if (below instanceof PackageEntity parcel && Freight.padded(parcel.box)) cir.setReturnValue(false);
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$keepClosed(DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && Freight.guarded(box))
            cir.setReturnValue(false);
    }

    /** In water Create spills contents directly without calling hurt. */
    @Inject(method = "onInsideBlock", at = @At(value = "INVOKE", target =
            "Lcom/simibubi/create/content/logistics/box/PackageEntity;destroy(Lnet/minecraft/world/damagesource/DamageSource;)V"),
            cancellable = true, require = 1)
    private void exile$waterproof(BlockState state, CallbackInfo ci) {
        if (Freight.guarded(box)) ci.cancel();
    }
}
