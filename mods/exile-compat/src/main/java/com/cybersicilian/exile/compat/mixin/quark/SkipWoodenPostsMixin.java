package com.cybersicilian.exile.compat.mixin.quark;

import com.cybersicilian.exile.compat.quark.SkippedPosts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Quark's wooden posts module registers nothing ({@link SkippedPosts}, #1360). */
@Pseudo
@Mixin(targets = "org.violetmoon.quark.content.building.module.WoodenPostsModule", remap = false)
public abstract class SkipWoodenPostsMixin {
    @Inject(method = "register", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_compat$skipPosts(CallbackInfo ci) {
        ci.cancel();
    }
}
