package com.cybersicilian.exile_legends.mixin.compat.alexscaves;

import com.cybersicilian.exile_legends.factions.FactionHooks;
import com.github.alexmodguy.alexscaves.server.block.blockentity.AbyssalAltarBlockEntity;
import com.github.alexmodguy.alexscaves.server.entity.ai.DeepOneBarterGoal;
import com.github.alexmodguy.alexscaves.server.entity.living.DeepOneBaseEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A Deep One's barter at an Abyssal Altar is a trade with its faction (#1285, Ian's call in #1239): the nearest town
 * stands better with {@code exile_legends:deep_ones}, as a gift does ({@link FactionHooks#onBarter}). Alex's Caves
 * 1.1.3: {@code tick()} pays out with {@code queueItemDrop}, which returns true when the barter went through.
 */
@Mixin(value = DeepOneBarterGoal.class, remap = false)
abstract class DeepOneBarterMixin {
    @Shadow private DeepOneBaseEntity mob;

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/github/alexmodguy/alexscaves/server/block/blockentity/AbyssalAltarBlockEntity;queueItemDrop(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean exile$barterIsTrade(AbyssalAltarBlockEntity altar, ItemStack stack, Operation<Boolean> original) {
        boolean paid = original.call(altar, stack);
        if (paid && mob.level() instanceof ServerLevel level) {
            FactionHooks.onBarter(level, mob, ((AbyssalAltarAccess) altar).exile$placingPlayer());
        }
        return paid;
    }
}
