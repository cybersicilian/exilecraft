package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.passive.PassiveWork;
import com.llamalad7.mixinextras.sugar.Local;
import javax.annotation.Nullable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The {@code wear} passives (docs/progression/passives.md): every use that costs an item durability passes through this
 * {@code hurtAndBreak}, so a skill that spares a kind of item (Hats, Gliding's elytra, Firemaking's igniters) skips
 * some of the cost before Unbreaking reads it.
 */
@Mixin(ItemStack.class)
abstract class ItemStackWearMixin {
    @ModifyVariable(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int exile$spare(int amount, @Local(argsOnly = true) @Nullable LivingEntity user) {
        if (com.cybersicilian.exile_core.skills.OddmentPerks.spend((ItemStack)(Object)this,amount)) return 0;
        if(com.cybersicilian.exile_core.skills.FeatTools.protect(user,(ItemStack)(Object)this))return 0;
        if (user == null) return amount;
        var stack = (ItemStack) (Object) this;
        return com.cybersicilian.exile_core.skills.FeatTools.heldWear(user, stack, PassiveWork.wear(user, stack, amount));
    }
}
