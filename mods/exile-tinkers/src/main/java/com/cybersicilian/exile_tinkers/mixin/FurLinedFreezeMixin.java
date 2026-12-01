package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.modifier.FurLining;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fur-lined armour keeps the cold off as vanilla's freeze-immune wearables do ({@link FurLining}): the wearer can't
 * freeze, which also tells Exile Core's whiteouts that they're kept warm. Vanilla asks only while the entity is in
 * powder snow or already frosted, and Core once a second in a whiteout, so the armour check is rare.
 */
@Mixin(LivingEntity.class)
abstract class FurLinedFreezeMixin {
    @Inject(method = "canFreeze", at = @At("HEAD"), cancellable = true)
    private void exile_tinkers$furLined(CallbackInfoReturnable<Boolean> cir) {
        if (FurLining.wornBy((LivingEntity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
