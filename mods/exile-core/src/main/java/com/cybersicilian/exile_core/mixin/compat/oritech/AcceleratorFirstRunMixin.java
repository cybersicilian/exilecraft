package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.compat.MachineRuns;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Oritech fork's particle accelerator pays its owner's first run of each particle collision recipe (#1378):
 * {@code tryCraftResult} looks the recipe up (once, or twice with the inputs swapped) and returns true when it made the
 * result. Only vanilla types are named; applied with Oritech.
 */
@Pseudo
@Mixin(targets = "rearth.oritech.block.entity.accelerator.AcceleratorControllerBlockEntity", remap = false)
abstract class AcceleratorFirstRunMixin {
    @Unique private RecipeHolder<?> exile$matched;

    @ModifyExpressionValue(method = "tryCraftResult", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;"))
    private Optional<?> exile$remember(Optional<?> found) {
        exile$matched = found.orElse(null) instanceof RecipeHolder<?> h ? h : null;
        return found;
    }

    @Inject(method = "tryCraftResult", at = @At("RETURN"), require = 0)
    private void exile$firstRun(long speed, ItemStack a, ItemStack b, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            BlockEntity self = (BlockEntity) (Object) this;
            MachineRuns.ranHolder(self, exile$matched);
            com.cybersicilian.exile_core.progress.OperatorCredit.completed(self);
        }
        exile$matched = null;
    }
}
