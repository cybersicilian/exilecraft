package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import com.cybersicilian.exile_core.compat.MachineRuns;
import net.minecraft.core.Direction;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Learned patterns in AE2's molecular assembler (#2575, as Create's crafter, #2570): it runs a crafting pattern only if
 * its owner knows the recipe's pattern ({@link MachineRuns#mayRun}). Two doors, checked against AE2 19.2.20:
 * <ul>
 *   <li>{@code pushPattern}, where a pattern provider (AE2's or ExtendedAE's) hands it a job: refused, the provider keeps
 *   the ingredients and the job waits, as with a busy assembler.</li>
 *   <li>{@code tickingRequest}'s call to {@code assemble}, where it crafts, which also covers a pattern placed in its own
 *   slot and fed by hoppers: refused, the ingredients stay in its grid and it tries again later.</li>
 * </ul>
 * Only {@code AECraftingPattern} is asked (its recipe is a crafting recipe); smithing and stonecutting patterns pass, as
 * {@code Patterns} gates crafting recipes only. {@code require = 0}: an AE2 update leaves the assembler ungated.
 */
@Mixin(value = MolecularAssemblerBlockEntity.class, remap = false)
abstract class AssemblerPatternMixin {
    @Shadow
    private IMolecularAssemblerSupportedPattern myPlan;

    @Inject(method = "pushPattern", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$patternOnPush(IPatternDetails details, KeyCounter[] inputs, Direction ejectionDirection,
                                     CallbackInfoReturnable<Boolean> cir) {
        if (!exile$may(details)) cir.setReturnValue(false);
    }

    @Inject(method = "tickingRequest", require = 0, cancellable = true, at = @At(value = "INVOKE",
            target = "Lappeng/blockentity/crafting/IMolecularAssemblerSupportedPattern;assemble(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/item/ItemStack;"))
    private void exile$patternOnCraft(IGridNode node, int ticksSinceLastCall, CallbackInfoReturnable<TickRateModulation> cir) {
        if (!exile$may(myPlan)) cir.setReturnValue(TickRateModulation.SLOWER);
    }

    private boolean exile$may(IPatternDetails details) {
        if (!(details instanceof CraftingPatternAccess crafting)) return true;
        RecipeHolder<?> holder = crafting.exile$recipeHolder();
        return holder == null || MachineRuns.mayRun((BlockEntity) (Object) this, holder);
    }
}
