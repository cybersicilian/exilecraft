package com.cybersicilian.exile.compat.mixin.ntgl;

import com.cybersicilian.exile.compat.listing.ListingCache;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * NTGL 3.2.0's {@code ConfigUtils.getConfigMap} lists its config directory once for every item that passes its filter,
 * and its equipment loader's filter passes every item: tens of thousands of full pack walks per reload, so the game
 * froze for many minutes on "Singleplayer" and on every world load (#1072). The walk is now done once per directory per
 * reload ({@link ListingCache}); each item still gets the same filtered map. Target named by string: no NTGL jar at
 * compile time. Pinned against NTGL 1.21.1-3.2.0; when it updates, re-read {@code ConfigUtils.getJsonResources}.
 */
@Mixin(targets = "com.nukateam.ntgl.modules.datapack.ConfigUtils", remap = false)
abstract class ConfigListingMixin {
    @Redirect(method = "getJsonResources", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/packs/resources/ResourceManager;listResources"
                    + "(Ljava/lang/String;Ljava/util/function/Predicate;)Ljava/util/Map;"))
    private static Map<ResourceLocation, Resource> exile_compat$listOnce(ResourceManager manager, String directory,
            Predicate<ResourceLocation> filter) {
        return ListingCache.list(manager, directory, filter);
    }
}
