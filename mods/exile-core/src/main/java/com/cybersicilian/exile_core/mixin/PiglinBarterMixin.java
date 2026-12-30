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
    @org.spongepowered.asm.mixin.Unique private static final String ACCEPT = "Lnet/minecraft/world/entity/monster/piglin/PiglinAi;"
            + "holdInOffhand(Lnet/minecraft/world/entity/monster/piglin/Piglin;Lnet/minecraft/world/item/ItemStack;)V";

    @Inject(method = "pickUpItem", at = @At(value = "INVOKE", target = ACCEPT, shift = At.Shift.AFTER))
    private static void exile$barter(Piglin piglin, ItemEntity item, CallbackInfo ci) {
        if (!piglin.isBaby() && piglin.getOffhandItem().is(PiglinAi.BARTERING_ITEM))
            NicheMakes.bartered(item.getOwner(), piglin);
    }

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = ACCEPT, shift = At.Shift.AFTER))
    private static void exile$hand(Piglin piglin, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.InteractionHand hand,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.world.InteractionResult> result) {
        if (!piglin.isBaby() && piglin.getOffhandItem().is(PiglinAi.BARTERING_ITEM))
            NicheMakes.bartered(player, piglin);
    }
}
