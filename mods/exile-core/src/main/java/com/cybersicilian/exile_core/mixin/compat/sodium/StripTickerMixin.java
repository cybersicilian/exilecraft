package com.cybersicilian.exile_core.mixin.compat.sodium;

import com.cybersicilian.exile_core.client.perf.CompactSprites;
import com.cybersicilian.exile_core.client.perf.StripTicker;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteTicker;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TextureAtlasSprite.class, remap = false)
abstract class StripTickerMixin {
    @WrapOperation(method = "createTicker", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/SpriteContents;createTicker()Lnet/minecraft/client/renderer/texture/SpriteTicker;"))
    private SpriteTicker exile$stream(SpriteContents sprite, Operation<SpriteTicker> original) {
        if (sprite instanceof CompactSprites.AuditedStrip strip) {
            var ticker=StripTicker.tryCreate(strip);
            if (ticker!=null) return ticker;
        }
        return original.call(sprite);
    }
}
