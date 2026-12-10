package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.alchemy.Tensile;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A player whose gravity a tensile draught has flipped ({@link Tensile}, #2927) is drawn upside down, feet to the
 * ceiling, by vanilla's own Dinnerbone turn: every client sees it, since the flip rides the synced gravity attribute.
 */
@Mixin(LivingEntityRenderer.class)
abstract class TensileFlipMixin {
    @Inject(method = "isEntityUpsideDown", at = @At("HEAD"), cancellable = true)
    private static void exile$tensileFlip(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof Player p && Tensile.flipped(p)) cir.setReturnValue(true);
    }
}
