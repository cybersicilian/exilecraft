package com.cybersicilian.exile_core.mixin.stack;

import com.cybersicilian.exile.rules.stack.StackSizes;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Prevents dropped stacks above 64 from shrinking their destination during a merge. */
@Mixin(ItemEntity.class)
abstract class ItemEntityStackMixin {
    @ModifyConstant(method = "merge(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)V",
            constant = @Constant(intValue = 64), require = 1, allow = 1)
    private static int exile$mergeLimit(int original) {
        return StackSizes.MAX;
    }
}
