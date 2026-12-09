package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.compat.MachineRuns;
import java.util.Optional;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Learned patterns in the Oritech fork's assembler (#2575): {@code MachineBlockEntity.getRecipe()} is the match every
 * processing machine's tick works from, so a recipe it may not run comes back as no match. The machine then idles with
 * its inputs in, as with nothing to make, and spends no power. Only recipe types that mirror the grid ask
 * ({@link MachineRuns#mayMake}: the assembler); every other Oritech machine passes untouched. Only vanilla types are
 * named (no compile dependency on Oritech; checked against oritech-neoforge-1.21.1-1.2.14, where {@code getRecipe} is
 * {@code ()Ljava/util/Optional;} and only generators declare their own); applied with Oritech. {@code require = 0}: a
 * fork change leaves the assembler ungated, nothing else.
 */
@Pseudo
@Mixin(targets = "rearth.oritech.block.base.entity.MachineBlockEntity", remap = false)
abstract class OritechPatternMixin {
    @Inject(method = "getRecipe()Ljava/util/Optional;", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$pattern(CallbackInfoReturnable<Optional<RecipeHolder<?>>> cir) {
        Optional<RecipeHolder<?>> found = cir.getReturnValue();
        if (found == null || found.isEmpty()) return;
        if (!MachineRuns.mayMake((BlockEntity) (Object) this, found.get().value())) cir.setReturnValue(Optional.empty());
    }
}
