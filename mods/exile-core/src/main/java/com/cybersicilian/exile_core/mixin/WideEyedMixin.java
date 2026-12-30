package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FeatKit;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
abstract class WideEyedMixin {
    // The border warning uses a separate colour branch. Preserve it and the underlying light adaptation.
    @ModifyExpressionValue(method = "renderVignette", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/Gui;vignetteBrightness:F"))
    private float exile$clearEdges(float shade) {
        var player = Minecraft.getInstance().player;
        return player != null && FeatKit.feat(player, "wide_eyed") ? 0 : shade;
    }
}
