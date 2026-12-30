package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FightSync;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "io.github.mortuusars.exposure.client.camera.viewfinder.ViewfinderOverlay", remap = false)
abstract class PhotoGridMixin {
    /** Same inscribed square and pose as Exposure's opening, including camera bob and zoom. */
    @Inject(method = "drawViewfinderTexture", at = @At("TAIL"))
    private void exile$thirds(GuiGraphics g, CallbackInfo ci) {
        if (!FightSync.clientHas("photography.frame_up")) return;
        int size = Math.min(g.guiWidth(),g.guiHeight());
        int x = (g.guiWidth()-size)/2, y = (g.guiHeight()-size)/2;
        for (int i=1; i<=2; i++) {
            g.hLine(x,x+size-1,y+size*i/3,0x80ffffff);
            g.vLine(x+size*i/3,y,y+size-1,0x80ffffff);
        }
    }
}
