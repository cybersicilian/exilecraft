package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.core.AppEng;
import appeng.spatial.SpatialStoragePlotManager;
import com.cybersicilian.exile_core.cyber.CyberData;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A deleted spatial plot frees its Cyberspace bay (#2375), so the owner's next cell may stand there. The blocks
 * that stood in the bay stay in Cyberspace: they are the owner's, in their own workshop.
 */
@Mixin(value = SpatialStoragePlotManager.class, remap = false)
abstract class SpatialPlotFreeMixin {
    @Inject(method = "freePlot", at = @At("HEAD"), require = 1)
    private void exile$freeBay(int plot, boolean resetBlocks, CallbackInfo ci) {
        MinecraftServer server = AppEng.instance().getCurrentServer();
        if (server != null) CyberData.get(server).freeBay(plot);
    }
}
