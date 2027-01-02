package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile.rules.belt.BeltBody;
import com.cybersicilian.exile_core.compat.belt.BeltBodies;
import com.cybersicilian.exile_core.compat.belt.BeltBodyHolder;
import com.cybersicilian.exile_core.compat.belt.FixedMachineOutputs;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Belt bodies (#2392, {@code compat/belt/BeltBodies}) on Create's belt segments: each keeps its body, saved and sent
 * with the belt's own data; the belt's item speed is held to the body's cap on both sides; and a side insertion
 * (funnels, depots, a hand) onto a kelp or brass-laced belt puts one item in a slot, handing back the rest, and hands
 * back metal hot from the forge whole (#2617: only steel mesh and sealed carry it). Applied
 * only with Create loaded.
 */
@Mixin(value = BeltBlockEntity.class, remap = false)
abstract class BeltBodyMixin implements BeltBodyHolder {
    @Unique private static final String EXILE$BODY = "ExileBeltBody";
    @Unique private BeltBody exile$body = BeltBody.KELP;

    @Shadow
    private ItemStack tryInsertingFromSide(TransportedItemStack transportedStack, Direction side, boolean simulate) { throw new AssertionError(); }

    // All segments initialize their handler, including those that return before the controller ticks.
    @Inject(method = "tick", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lcom/simibubi/create/content/kinetics/belt/BeltBlockEntity;initializeItemHandler()V"))
    private void exile$collectFixedOutput(CallbackInfo ci) {
        FixedMachineOutputs.tick((BeltBlockEntity) (Object) this);
    }

    @Override
    public BeltBody exile$body() { return exile$body; }

    @Override
    public void exile$setBody(BeltBody body) { exile$body = body == null ? BeltBody.KELP : body; }

    @Inject(method = "write", at = @At("TAIL"))
    private void exile$writeBody(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (exile$body != BeltBody.KELP) tag.putString(EXILE$BODY, exile$body.id());
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void exile$readBody(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        exile$body = BeltBody.byId(tag.getString(EXILE$BODY)).orElse(BeltBody.KELP);
    }

    @Inject(method = "getBeltMovementSpeed", at = @At("RETURN"), cancellable = true)
    private void exile$capSpeed(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(exile$body.clamp(cir.getReturnValueF()));
    }

    @Inject(method = "getDirectionAwareBeltMovementSpeed", at = @At("RETURN"), cancellable = true)
    private void exile$capAwareSpeed(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(exile$body.clamp(cir.getReturnValueF()));
    }

    /** One item a slot: the single item goes through Create's own insertion, the rest comes back. Hot metal comes back whole. */
    @Inject(method = "tryInsertingFromSide", at = @At("HEAD"), cancellable = true)
    private void exile$oneItem(TransportedItemStack transported, Direction side, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (BeltBodies.refuses((BeltBlockEntity) (Object) this, transported.stack)) {
            cir.setReturnValue(transported.stack);
            return;
        }
        int offered = transported.stack.getCount();
        int takes = exile$body.takes(offered);
        if (takes >= offered) return;
        TransportedItemStack one = transported.copy();
        one.stack = transported.stack.copyWithCount(takes);
        ItemStack left = tryInsertingFromSide(one, side, simulate);
        cir.setReturnValue(transported.stack.copyWithCount(offered - takes + left.getCount()));
    }
}
