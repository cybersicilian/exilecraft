package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ItemRules;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** A rule can describe food or fuel without itself being edible or burnable. Keep the duplicate check. */
@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedcore.upgrades.FilterLogic$ObservableFilterItemStackHandler", remap = false)
public abstract class BackpackSamplesMixin {
    @WrapOperation(method = "isItemValid", at = @At(value = "INVOKE", target = "Ljava/util/function/Predicate;test(Ljava/lang/Object;)Z"))
    private boolean exile$sample(Predicate<?> predicate, Object sample, Operation<Boolean> original) {
        return sample instanceof ItemStack stack && ItemRules.configured(stack) || original.call(predicate, sample);
    }
}
