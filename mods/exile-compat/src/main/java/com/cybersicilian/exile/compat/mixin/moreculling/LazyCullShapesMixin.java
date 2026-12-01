package com.cybersicilian.exile.compat.mixin.moreculling;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * More Culling fills each block state's per-face cull shapes the first time a face is culled against it, not for every
 * state at each resource reload (#1047). Its reload pass asked every one of the pack's 2.27 million block states for its
 * baked model; under ModernFix's on-demand models that baked all of them (13.8 million quads, about 1.5 GB) and pinned
 * each to its state through a soft reference, which G1 keeps on a tight heap, so joining a world ran a long string of
 * full collections. The pass now only marks a state stale; its getter refills it, a plain field check on the hot path.
 * Applied after More Culling's own block-state mixin, whose members it shadows.
 */
@Mixin(value = BlockBehaviour.BlockStateBase.class, priority = 1500)
public abstract class LazyCullShapesMixin {
    /** Set on the thread doing a deferred fill, so the fill itself is not deferred again. */
    @Unique
    private static final ThreadLocal<Boolean> exile_compat$filling = ThreadLocal.withInitial(() -> Boolean.FALSE);

    /** The state's cull shapes predate the last reload. A race only fills a state twice, to the same shapes. */
    @Unique
    private boolean exile_compat$stale;

    @Shadow(remap = false)
    private VoxelShape[] moreculling$cullingShapesByFace;

    @Shadow(remap = false)
    public abstract void moreculling$initShapeCache();

    @Inject(method = "moreculling$initShapeCache", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_compat$deferFill(CallbackInfo ci) {
        if (exile_compat$filling.get()) return;
        exile_compat$stale = true;
        ci.cancel();
    }

    @ModifyExpressionValue(method = "moreculling$getFaceCullingShape", remap = false, at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/level/block/state/BlockBehaviour$BlockStateBase;moreculling$cullingShapesByFace:[Lnet/minecraft/world/phys/shapes/VoxelShape;",
            opcode = Opcodes.GETFIELD))
    private VoxelShape[] exile_compat$fillOnFirstUse(VoxelShape[] shapes) {
        if (!exile_compat$stale) return shapes;
        exile_compat$filling.set(Boolean.TRUE);
        try {
            moreculling$initShapeCache();
        } finally {
            exile_compat$filling.set(Boolean.FALSE);
        }
        exile_compat$stale = false;
        return moreculling$cullingShapesByFace;
    }
}
