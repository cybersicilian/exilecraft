package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.boost.MachineBoosts;
import com.cybersicilian.exile_core.compat.MachineRuns;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An echo core doubles a Create machine's output (#1116): every Create processing recipe (pressing, milling, mixing,
 * compacting, cutting, fan processing, deploying) rolls its results here, so a roll made while an echo-cored machine
 * ticks ({@link SmartTickerMixin}) gives twice the stacks, each up to its stack size. The roll is also the machine's
 * finished recipe, so its owner's first run of it pays Engineering ({@link MachineRuns}, #81).
 */
@Mixin(value = ProcessingRecipe.class, remap = false)
abstract class ProcessingOutputMixin {
    @Inject(method = "rollResults(Ljava/util/List;Lnet/minecraft/util/RandomSource;)Ljava/util/List;", at = @At("RETURN"), cancellable = true)
    private void exile$echo(CallbackInfoReturnable<List<ItemStack>> cir) {
        if (MachineBoosts.echoTicking()) cir.setReturnValue(MachineBoosts.doubled(cir.getReturnValue()));
        MachineRuns.rolled((Recipe<?>) (Object) this);
    }
}
