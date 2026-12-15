package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.drill.CarbideHeadHolder;
import com.cybersicilian.exile_core.compat.drill.CarbideHeads;
import com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity;
import com.simibubi.create.content.kinetics.drill.DrillBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The carbide drill head (#3295, {@code compat/drill/CarbideHeads}) on Create's block breakers: the mechanical drill
 * keeps whether a head is fitted, saved and sent with its own data, and a drill without one does not bite the blocks
 * of {@code #exile_core:drill/carbide}. The class these methods live on is the drill's parent (the saw shares it), so
 * every hook acts only on a {@link DrillBlockEntity}. Applied only with Create loaded.
 */
@Mixin(value = BlockBreakingKineticBlockEntity.class, remap = false)
abstract class DrillCarbideHeadMixin implements CarbideHeadHolder {
    @Unique private boolean exile$carbideHead;

    @Unique
    private boolean exile$drill() { return (Object) this instanceof DrillBlockEntity; }

    @Override
    public boolean exile$carbideHead() { return exile$carbideHead && exile$drill(); }

    @Override
    public void exile$setCarbideHead(boolean fitted) { exile$carbideHead = fitted && exile$drill(); }

    @Inject(method = "write", at = @At("TAIL"))
    private void exile$writeHead(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (exile$carbideHead()) tag.putBoolean(CarbideHeads.KEY, true);
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void exile$readHead(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        exile$carbideHead = exile$drill() && tag.getBoolean(CarbideHeads.KEY);
    }

    @Inject(method = "canBreak", at = @At("RETURN"), cancellable = true)
    private void exile$carbideBite(BlockState stateToBreak, float blockHardness, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && exile$drill() && !CarbideHeads.bites(exile$carbideHead, stateToBreak)) cir.setReturnValue(false);
    }
}
