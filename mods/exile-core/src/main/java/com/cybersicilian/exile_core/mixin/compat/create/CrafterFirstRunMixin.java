package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.MachineRuns;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create's mechanical crafter pays its owner's first run of each recipe (#1378). The crafter that finishes a grid calls
 * {@code RecipeGridHandler.tryToApplyRecipe} from its own tick ({@link SmartTickerMixin} marks it), and that method
 * assembles the matched crafting or mechanical crafting recipe in one of two lambdas, each handed the
 * {@link RecipeHolder} with its id. A crafting recipe (one a hand can make) runs only if the crafter's owner knows its
 * pattern ({@link MachineRuns#mayRun}, #2570): otherwise the lambda answers null, the match comes to nothing and the
 * crafter ejects its grid, unpaid. {@code require = 0}: a Create update that renames the lambdas leaves the first run
 * unpaid and the patterns unchecked, nothing else.
 */
@Mixin(value = RecipeGridHandler.class, remap = false)
abstract class CrafterFirstRunMixin {
    @Inject(method = "tryToApplyRecipe", at = @At("RETURN"), cancellable = true)
    private static void exile$machinePart(CallbackInfoReturnable<ItemStack> cir,
            @com.llamalad7.mixinextras.sugar.Local CraftingInput input) {
        if (cir.getReturnValue() != null) return;
        ItemStack part = MachineRuns.precisionPart(input);
        if (part != null && !part.isEmpty()) cir.setReturnValue(part);
    }

    @Inject(method = {"lambda$tryToApplyRecipe$1", "lambda$tryToApplyRecipe$2"}, at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile$firstRun(CraftingInput input, RegistryAccess access, RecipeHolder<?> holder,
                                       CallbackInfoReturnable<ItemStack> cir) {
        if (!MachineRuns.mayRun(holder)) {
            cir.setReturnValue(null);
            return;
        }
        MachineRuns.rolled(holder);
    }
}
