package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.FaceOrder;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = FaceBakery.class, remap = false)
abstract class FaceOrderMixin {
    @Unique private static final Direction[] exile$directions = Direction.values();
    @Unique private static final String VALUES = "Lnet/minecraft/core/Direction;values()[Lnet/minecraft/core/Direction;";

    // The two length checks and one read-only loop never expose the array.
    @Redirect(method = {"setupShape", "recalculateWinding"}, at = @At(value = "INVOKE", target = VALUES),
            require = 0, allow = 2)
    private Direction[] exile$shapeSides() { return exile$directions; }

    @Redirect(method = "calculateFacing", at = @At(value = "INVOKE", target = VALUES), require = 0, allow = 1)
    private static Direction[] exile$normalSides() { return exile$directions; }

    @WrapWithCondition(method = "bakeQuad", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/model/FaceBakery;recalculateWinding([ILnet/minecraft/core/Direction;)V"),
            require = 0, allow = 1)
    private boolean exile$needsWinding(FaceBakery bakery, int[] vertices, Direction side) {
        return !FaceOrder.canonical(vertices, side);
    }
}
