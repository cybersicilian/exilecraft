package com.cybersicilian.exile_core.mixin.compat.extendedae;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import com.cybersicilian.exile_core.compat.ae2.Ae2Patterns;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Learned patterns in ExtendedAE's Assembler Matrix (#2595, as AE2's molecular assembler, #2575): its crafters run a
 * crafting pattern only if the crafter's owner knows the recipe's pattern ({@code Ae2Patterns.mayRun}). The matrix
 * crafts with no molecular assembler: {@code ClusterAssemblerMatrix.pushCraftingJob} hands each job to a crafter's
 * {@code pushJob}, checked against ExtendedAE 2.2.43. Refused there, the cluster tries its next crafter and, when none
 * takes it, the pattern provider keeps the ingredients and the job waits, as with a busy assembler. The owner is the
 * crafter block's ({@code MachineBuilding} marks it on placing, machine_xp/extendedae.json). Named by string so Core
 * compiles without ExtendedAE; {@code require = 0}: an update leaves the matrix ungated, reported by MixinAudit.
 */
@Mixin(targets = "com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixCrafter", remap = false)
abstract class MatrixPatternMixin {
    @Inject(method = "pushJob", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$patternOnPush(IPatternDetails details, KeyCounter[] inputs, CallbackInfoReturnable<Boolean> cir) {
        if (!Ae2Patterns.mayPush((BlockEntity) (Object) this, details, inputs)) cir.setReturnValue(false);
    }
}
