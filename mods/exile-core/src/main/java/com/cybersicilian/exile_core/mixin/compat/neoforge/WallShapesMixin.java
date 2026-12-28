package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.WallShapes;
import java.util.Map;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WallBlock.class)
abstract class WallShapesMixin {
    // ModernFix keeps first refusal at HEAD. Only handle a miss, before any boxes are constructed.
    @Inject(method = "makeShapes", cancellable = true, require = 0, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;box(DDDDDD)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            ordinal = 0, shift = At.Shift.BEFORE))
    private void exile$wallLookup(float post, float side, float top, float bottom, float low, float tall,
            CallbackInfoReturnable<Map<BlockState, VoxelShape>> ci) {
        var cached = WallShapes.lookup((WallBlock)(Object)this, WallShapes.kind(post, side, top, bottom, low, tall));
        if (cached != null) ci.setReturnValue(cached);
    }

    @Inject(method = "makeShapes", require = 0, allow = 1, at = @At("TAIL"))
    private void exile$wallCapture(float post, float side, float top, float bottom, float low, float tall,
            CallbackInfoReturnable<Map<BlockState, VoxelShape>> ci) {
        WallShapes.capture((WallBlock)(Object)this, WallShapes.kind(post, side, top, bottom, low, tall), ci.getReturnValue());
    }
}
