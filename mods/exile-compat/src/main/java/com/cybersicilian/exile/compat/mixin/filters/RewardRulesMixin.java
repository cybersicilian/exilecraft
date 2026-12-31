package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ItemRules;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.hollingsworth.arsnouveau.common.block.tile.WhirlisprigTile", remap = false)
public abstract class RewardRulesMixin {
    // The tile applies noneMatch and its own denied-drop tag outside this comparison.
    @Inject(method = "lambda$isValidReward$0", at = @At("HEAD"), cancellable = true)
    private static void exile$ignored(ItemStack candidate, ItemStack sample, CallbackInfoReturnable<Boolean> result) {
        if (ItemRules.configured(sample)) result.setReturnValue(ItemRules.matches(sample, candidate));
    }
}
