package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.belt.BeltHolds;
import com.cybersicilian.exile_core.compat.create.LineMeter;
import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.neoforged.neoforge.items.ItemHandlerHelper;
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

    // Create checks for a direct input twice: when choosing the end stop and when handing off cargo.
    // Original machines have ordinary block entities, even where a funnel can already feed them.
    @WrapOperation(method = {"resolveEnding", "tick"}, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/BlockEntityBehaviour;get(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lcom/simibubi/create/foundation/blockEntity/behaviour/BehaviourType;)Lcom/simibubi/create/foundation/blockEntity/behaviour/BlockEntityBehaviour;"))
    private BlockEntityBehaviour exile$machineEnd(BlockGetter view, BlockPos at, BehaviourType<?> type,
                                                  Operation<BlockEntityBehaviour> original) {
        var input = original.call(view, at, type);
        if (input != null || type != DirectBeltInputBehaviour.TYPE || !(view instanceof ServerLevel level))
            return input;
        var handler = FormedItemFaces.fixedInput(level, at, belt.getMovementFacing().getOpposite());
        if (handler == null) return null;

        // This adapter lives only for the lookup. Create still owns the remainder, spacing and tunnel flaps.
        return new DirectBeltInputBehaviour(belt).setInsertionHandler((cargo, direction, simulate) ->
                ItemHandlerHelper.insertItemStacked(handler, cargo.stack.copy(), simulate));
    }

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
