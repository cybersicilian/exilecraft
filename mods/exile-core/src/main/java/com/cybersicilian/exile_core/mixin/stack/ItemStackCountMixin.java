package com.cybersicilian.exile_core.mixin.stack;

import com.cybersicilian.exile.rules.stack.StackSizes;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Expands the shared save codec; OPTIONAL_CODEC and nested stack saves reuse it. */
@Mixin(ItemStack.class)
abstract class ItemStackCountMixin {
    @ModifyConstant(method = "lambda$static$3(Lcom/mojang/serialization/codecs/RecordCodecBuilder$Instance;)Lcom/mojang/datafixers/kinds/App;",
            constant = @Constant(intValue = 99), require = 1, allow = 1)
    private static int exile$countLimit(int original) {
        return StackSizes.MAX;
    }
}
