package com.cybersicilian.exile_core.mixin.creative;

import com.cybersicilian.exile_core.progress.CreativeContents;
import net.minecraft.world.item.CreativeModeTabs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeTabs.class)
abstract class CreativeContentsMixin {
    // All mods have contributed, including to Search, but the screen has yet to build pages and indexes.
    @Inject(method = "buildAllTabContents", at = @At("RETURN"))
    private static void exile$curate(CallbackInfo ci) {
        CreativeContents.rebuild();
    }
}
