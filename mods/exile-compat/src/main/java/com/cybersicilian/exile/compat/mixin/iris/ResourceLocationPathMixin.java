package com.cybersicilian.exile.compat.mixin.iris;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Iris's resource-location rule (shader packs name files in capitals; the path {@code DUMMY} is refused) without its
 * cancellable {@code @Inject}s, which built a callback object for every character of every resource path checked: 22 GB
 * of garbage in a 20-minute singleplayer run (#1047). Return-value modifiers allocate nothing. Iris's own mixin is
 * cancelled while this one applies ({@code CompatPatch.IRIS_RESOURCE_PATHS}).
 */
@Mixin(ResourceLocation.class)
public abstract class ResourceLocationPathMixin {
    @ModifyReturnValue(method = "validPathChar", at = @At("RETURN"))
    private static boolean exile_compat$capitalsForIris(boolean valid, char c) {
        return valid || (c >= 'A' && c <= 'Z');
    }

    @ModifyReturnValue(method = "isValidPath", at = @At("RETURN"))
    private static boolean exile_compat$noDummyForIris(boolean valid, String path) {
        return valid && !"DUMMY".equals(path);
    }
}
