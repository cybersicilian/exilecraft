package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.compat.WiredRecipe;
import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import com.cybersicilian.exile_core.multiblock.panel.PanelHost;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Oritech 1.2.14 saves progress but loses the identity used by the first reset in
 * serverTick. Retain paid progress only for a matching, physically wired job.
 * The work permit, pattern, recipe, space, machine and energy checks remain native.
 */
@Pseudo
@Mixin(targets="rearth.oritech.block.base.entity.MachineBlockEntity",remap=false)
abstract class OritechWireWorkMixin {
    @Unique private static final String exile$WIRE_JOB="exile_core:wired_recipe";
    @Shadow public int progress;
    @Unique private RecipeHolder<?> exile$choice;
    @Unique private CompoundTag exile$paid;
    @Unique private CompoundTag exile$loaded;

    @Inject(method="loadAdditional",at=@At("TAIL"),require=1,allow=1)
    private void exile$readWork(CompoundTag tag,HolderLookup.Provider lookup,CallbackInfo ci) {
        exile$choice=null;
        exile$paid=null;
        exile$loaded=progress>0 && tag.contains(exile$WIRE_JOB,Tag.TAG_COMPOUND)
                ? tag.getCompound(exile$WIRE_JOB).copy() : null;
        if (exile$loaded!=null && exile$loaded.getInt("paid")!=progress) exile$loaded=null;
    }

    @Inject(method="saveAdditional",at=@At("TAIL"),require=1,allow=1)
    private void exile$writeWork(CompoundTag tag,HolderLookup.Provider lookup,CallbackInfo ci) {
        if (progress<=0) return;
        if (exile$paid!=null) tag.put(exile$WIRE_JOB,WiredRecipe.checkpoint(exile$paid,progress));
        else if (exile$loaded!=null && exile$loaded.getInt("paid")==progress)
            tag.put(exile$WIRE_JOB,exile$loaded.copy());
    }

    // This is the result after the owner's pattern check. The cached fast path
    // substitutes a type ID, so retain the first registered holder for the same object.
    @ModifyExpressionValue(method="serverTick",at=@At(value="INVOKE",target=
            "Lrearth/oritech/block/base/entity/MachineBlockEntity;getRecipe()Ljava/util/Optional;"),require=1,allow=1)
    private Optional<RecipeHolder<?>> exile$inspectChoice(Optional<RecipeHolder<?>> result) {
        var choice=result.orElse(null);
        if (choice==null || exile$choice==null || choice.value()!=exile$choice.value()) {
            exile$choice=choice;
            exile$paid=null;
        }
        if (choice==null || progress==0) exile$loaded=null;
        return result;
    }

    @Unique
    private CompoundTag exile$wiredJob() {
        var host=(BlockEntity)(Object)this;
        if (!(host.getLevel() instanceof ServerLevel level)
                || FrameTelemetry.nativeInput(level,host.getBlockPos())!=PanelHost.Input.HIGH) return null;
        return WiredRecipe.describe(level,exile$choice);
    }

    // Only the identity reset. Never suppress completion or a missing/blocked recipe.
    @WrapWithCondition(method="serverTick",at=@At(value="INVOKE",ordinal=0,target=
            "Lrearth/oritech/block/base/entity/MachineBlockEntity;resetProgress()V"),require=1,allow=1)
    private boolean exile$changedJob(@Coerce Object receiver) {
        if (receiver!=this || exile$loaded==null) return true;
        if (WiredRecipe.matches(exile$loaded,exile$wiredJob(),progress)) return false;
        exile$loaded=null;
        return true;
    }

    @Inject(method="serverTick",at=@At(value="INVOKE",target=
            "Lrearth/oritech/block/base/entity/MachineBlockEntity;useEnergy()V"),require=1,allow=1)
    private void exile$rememberPayment(CallbackInfo ci) {
        if (progress==0 || exile$loaded!=null) exile$paid=exile$wiredJob();
        exile$loaded=null;
    }
}
