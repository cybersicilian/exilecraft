package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.paint.PaintCarry;
import com.cybersicilian.exile_core.paint.client.PaintedLevel;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.render.ClientContraption;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A moving contraption is drawn with its blocks' paint (#1555): its render copy of the blocks (a
 * {@link VirtualRenderWorld}, which {@code VirtualRenderWorldPaintMixin} makes a {@link PaintedLevel}) reads the paint the
 * contraption carries, so the vanilla mesher's paint hook tints its blocks as it builds the contraption's mesh.
 */
@Mixin(value = ClientContraption.class, remap = false)
abstract class ContraptionRenderPaintMixin {
    @Shadow @Final private VirtualRenderWorld renderLevel;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void exile$paint(Contraption contraption, CallbackInfo ci) {
        if (renderLevel instanceof PaintedLevel painted && contraption instanceof PaintCarry.Carrier carrier) {
            painted.exile$usePaint(carrier.exile$paint());
        }
    }
}
