package com.cybersicilian.exile_core.mixin.compat.skinlayers;

import com.cybersicilian.exile_core.look.client.LookBaker;
import com.google.common.collect.MapMaker;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.lang.ref.WeakReference;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Skin Layers remembers the last texture name and arm width on each player. LookBaker can reuse that
 * name for a different image after reload or eviction. Let the normal mesh builder see the change.
 */
@Pseudo
@Mixin(targets = "dev.tr7zw.skinlayers.SkinUtil", remap = false)
abstract class PaintedSkinMixin {
    @Unique private static final Map<AbstractClientPlayer, WeakReference<AbstractTexture>> exile$painted =
            new MapMaker().weakKeys().makeMap();

    @WrapOperation(method = "setup3dLayers(Lnet/minecraft/client/player/AbstractClientPlayer;"
            + "Ldev/tr7zw/skinlayers/accessor/PlayerSettings;Z)Z", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/resources/ResourceLocation;equals(Ljava/lang/Object;)Z"))
    private static boolean exile$samePaint(ResourceLocation id, Object previous, Operation<Boolean> original,
                                           AbstractClientPlayer player) {
        boolean matches = original.call(id, previous);
        if (!LookBaker.isPainted(id)) return matches;
        AbstractTexture live = Minecraft.getInstance().getTextureManager().getTexture(id, null);
        WeakReference<AbstractTexture> seen = exile$painted.get(player);
        if (live != null && seen != null && seen.get() == live) return matches;
        if (live == null) exile$painted.remove(player);
        else exile$painted.put(player, new WeakReference<>(live));
        return false;
    }
}
