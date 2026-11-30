package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.event.NicheMakes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A piglin picking up gold a player threw: a barter (Bartering), credited to the thrower. Vanilla fires no event. */
@Mixin(PiglinAi.class)
public abstract class PiglinBarterMixin {
    @Inject(method = "pickUpItem(Lnet/minecraft/world/entity/monster/piglin/Piglin;Lnet/minecraft/world/entity/item/ItemEntity;)V",
            at = @At("HEAD"))
    private static void exile$barter(Piglin piglin, ItemEntity item, CallbackInfo ci) {
        if (item.getItem().is(PiglinAi.BARTERING_ITEM) && !piglin.isBaby() && piglin.getOffhandItem().isEmpty()) {
            NicheMakes.bartered(item.getOwner());
        }
    }
}
