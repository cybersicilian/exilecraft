package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FeatMeals;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class SpitTakeMixin {
    // After vanilla validates the held item and plays the last bite, before irreversible digestion.
    @Inject(method = "completeUsingItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;finishUsingItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"),
            cancellable = true)
    private void exile$spitTake(CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer p && FeatMeals.swallow(p)) ci.cancel();
    }
}
