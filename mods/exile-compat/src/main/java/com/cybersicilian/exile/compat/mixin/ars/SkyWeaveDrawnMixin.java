package com.cybersicilian.exile.compat.mixin.ars;

import com.cybersicilian.exile.compat.ars.SkyWeaveSky;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Each Sky Weave block Ars Nouveau draws asks for its sky pass ({@link SkyWeaveSky}, #1393). */
@Pseudo
@Mixin(targets = "com.hollingsworth.arsnouveau.client.renderer.tile.SkyBlockRenderer", remap = false)
public abstract class SkyWeaveDrawnMixin {
    @Inject(method = "render", remap = false, at = @At("HEAD"))
    private void exile_compat$skyWanted(CallbackInfo ci) {
        SkyWeaveSky.drawn();
    }
}
