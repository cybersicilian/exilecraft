package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FieldShots;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractArrow.class)
abstract class LineArrowMixin {
    @Inject(method = "canHitEntity", at = @At("HEAD"), cancellable = true)
    private void exile$line(Entity target, CallbackInfoReturnable<Boolean> ci) {
        if (target instanceof ItemEntity drop && drop.isAlive()
                && ((Entity) (Object) this).getTags().contains(FieldShots.LINE)) ci.setReturnValue(true);
    }
}
