package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.modifier.Immovable;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A full Heavy set can't be shoved ({@link Immovable}): the wearer isn't pushable, so crowding mobs and players slide
 * off it instead of moving it ({@code Entity.push} asks both sides).
 */
@Mixin(LivingEntity.class)
abstract class ImmovablePushMixin {
    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private void exile_tinkers$immovable(CallbackInfoReturnable<Boolean> cir) {
        if (Immovable.rooted((LivingEntity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
