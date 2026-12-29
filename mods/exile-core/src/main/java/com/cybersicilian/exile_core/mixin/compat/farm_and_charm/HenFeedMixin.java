package com.cybersicilian.exile_core.mixin.compat.farm_and_charm;

import com.cybersicilian.exile_core.food.husbandry.Livestock;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.satisfy.farm_and_charm.core.item.ChickenFeedItem", remap = false)
abstract class HenFeedMixin {
    @Inject(method = "interactLivingEntity", at = @At("RETURN"), cancellable = false, require = 1)
    private void exile$ate(ItemStack stack, Player player, LivingEntity target, InteractionHand hand,
            CallbackInfoReturnable<InteractionResult> cir) {
        if (target instanceof Chicken hen && cir.getReturnValue() == InteractionResult.SUCCESS) Livestock.ate(hen);
    }
}
