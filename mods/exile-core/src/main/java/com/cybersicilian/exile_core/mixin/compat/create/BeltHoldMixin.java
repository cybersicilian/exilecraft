package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.belt.BeltHolds;
import com.cybersicilian.exile_core.compat.create.LineMeter;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import net.minecraft.world.item.ItemStack;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A held belt holds still (#2626, {@link BeltHolds}): its inventory neither ticks (nothing moves, is processed or leaves
 * its end) nor takes an item in, from the side or a segment, while its cargo is with the engine. Applied only with
 * Create loaded.
 */
@Mixin(value = BeltInventory.class, remap = false)
abstract class BeltHoldMixin {
    @Shadow @Final BeltBlockEntity belt;

    @WrapOperation(method = "tick", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.PUTFIELD,
            target = "Lcom/simibubi/create/content/kinetics/belt/transport/TransportedItemStack;beltPosition:F"))
    private void exile$meter(TransportedItemStack cargo, float position, Operation<Void> original) {
        float from = cargo.beltPosition;
        original.call(cargo, position);
        LineMeter.crossed(belt, from, position, cargo.stack.getCount());
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/belt/behaviour/DirectBeltInputBehaviour;handleInsertion(Lcom/simibubi/create/content/kinetics/belt/transport/TransportedItemStack;Lnet/minecraft/core/Direction;Z)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$channel(DirectBeltInputBehaviour input, TransportedItemStack cargo, Direction side,
                                   boolean simulate, Operation<ItemStack> original) {
        if (!belt.getLevel().isClientSide && input.blockEntity instanceof BeltBlockEntity next) {
            var target = next.getControllerBE();
            if (target == null || !LineMeter.connected(belt, target)) return cargo.stack;
        }
        return original.call(input, cargo, side, simulate);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void exile$holdStill(CallbackInfo ci) {
        if (BeltHolds.held(belt)) ci.cancel();
    }

    @Inject(method = "canInsertAt", at = @At("HEAD"), cancellable = true)
    private void exile$takeNothing(int segment, CallbackInfoReturnable<Boolean> cir) {
        if (BeltHolds.held(belt)) cir.setReturnValue(false);
    }

    @Inject(method = "canInsertAtFromSide", at = @At("HEAD"), cancellable = true)
    private void exile$takeNothingFromSide(int segment, Direction side, CallbackInfoReturnable<Boolean> cir) {
        if (BeltHolds.held(belt)) cir.setReturnValue(false);
    }
}
