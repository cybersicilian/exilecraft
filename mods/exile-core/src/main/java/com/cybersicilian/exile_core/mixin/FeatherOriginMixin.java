package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FeatWild;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class FeatherOriginMixin {
    @Inject(method = "spawnAtLocation(Lnet/minecraft/world/item/ItemStack;F)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"))
    private void exile$feather(ItemStack stack, float offset, CallbackInfoReturnable<ItemEntity> result) {
        if ((Object) this instanceof Mob bird && !bird.level().isClientSide()) FeatWild.feather(bird, stack);
    }
}
