package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(net.minecraft.client.renderer.entity.EntityRenderDispatcher.class)
public abstract class ShadowFeatMixin {
    @ModifyVariable(method = "renderShadow", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private static float exile$dusk(float size,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) net.minecraft.world.entity.Entity entity) {
        if (!(entity instanceof Player p) || !Characters.has(p, "long_shadow"))
            return size;
        long t = com.cybersicilian.exile_core.sky.LocalSky.solarTickOfDayAt(p.level(), p.blockPosition());
        return t < 1000 || t > 23000 || t > 11000 && t < 13000 ? size * 2 : size;
    }
    @Inject(method = "renderShadow", at = @At("HEAD"), cancellable = true)
    private static void exile$shadow(com.mojang.blaze3d.vertex.PoseStack pose,
            net.minecraft.client.renderer.MultiBufferSource source, net.minecraft.world.entity.Entity entity,
            float strength, float partial, net.minecraft.world.level.LevelReader level, float size, CallbackInfo ci) {
        if (entity instanceof Player p && Characters.has(p, "no_shadow"))
            ci.cancel();
    }
}
