package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.compat.MachineRuns;
import com.cybersicilian.exile_core.compat.oritech.PackageAssembly;
import com.cybersicilian.exile_core.compat.oritech.SpecimenOrders;
import com.cybersicilian.exile_core.matter.SpecimenMachines;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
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
    @Shadow protected abstract List<ItemStack> getInputView();
    @Shadow protected abstract List<ItemStack> getOutputView();
    @Unique private PackageAssembly exile$assembly;

    @Unique
    private boolean exile$packageInput() {
        return getClass().getName().equals("rearth.oritech.block.entity.processing.AssemblerBlockEntity")
                && ModList.get().isLoaded("create");
    }

    // The fork filters item-in ports before insertion. Upstream 1.2.14 has no such filter.
    @Inject(method = "acceptsInput", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$allowParcel(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (SpecimenMachines.sample(stack) && SpecimenOrders.match((BlockEntity)(Object)this,stack).isPresent()) {
            cir.setReturnValue(true);
            return;
        }
        if (exile$packageInput() && PackageAssembly.isBox(stack)
                && ((BlockEntity) (Object) this).getLevel() instanceof ServerLevel level)
            cir.setReturnValue(PackageAssembly.resolve(level, stack, exile$assembly) != null);
    }

    @Inject(method = "craftItem", at = @At("RETURN"))
    private void exile$containers(CallbackInfo ci) {
        if (exile$assembly != null) exile$assembly.completed((BlockEntity) (Object) this);
    }

    @Inject(method = "getRecipe()Ljava/util/Optional;", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$pattern(CallbackInfoReturnable<Optional<RecipeHolder<?>>> cir) {
        BlockEntity machine = (BlockEntity) (Object) this;
        if (exile$packageInput() && machine.getLevel() instanceof ServerLevel level) {
            for (var stack : getInputView()) {
                if (stack.isEmpty() || !PackageAssembly.isBox(stack)) continue;
                // Always recheck the package, including Oritech's cached matches and extra chamber passes.
                exile$assembly = PackageAssembly.resolve(level, stack, exile$assembly);
                cir.setReturnValue(Optional.ofNullable(exile$assembly == null ? null
                        : exile$assembly.ready(machine, getOutputView().getFirst())));
                return;
            }
            exile$assembly = null;
        }
        Optional<RecipeHolder<?>> found = cir.getReturnValue();
        // Oritech reuses a matching recipe on each tick. Only create a fallback on a
        // native miss. The strict ingredient lets the next tick keep the same instance.
        if (found!=null && found.isEmpty() && com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) {
            var inputs=getInputView();
            if (!inputs.isEmpty() && SpecimenMachines.sample(inputs.getFirst())) {
                found=SpecimenOrders.match(machine,inputs.getFirst());
                if (found.isPresent()) cir.setReturnValue(found);
            }
        }
        if (found == null || found.isEmpty()) return;
        if (!MachineRuns.mayMake((BlockEntity) (Object) this, found.get().value())) cir.setReturnValue(Optional.empty());
    }
}
