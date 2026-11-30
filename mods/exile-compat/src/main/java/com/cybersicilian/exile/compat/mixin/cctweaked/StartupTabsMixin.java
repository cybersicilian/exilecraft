package com.cybersicilian.exile.compat.mixin.cctweaked;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.flag.FeatureFlagSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * CC: Tweaked no longer builds every creative tab when the server starts: the build waits for the first computer that
 * asks for an item's groups ({@link com.cybersicilian.exile.compat.cctweaked.TabsOnDemand}, via
 * {@link ItemGroupsMixin}; #968, #1095). Target named by string: no CC: Tweaked jar at compile time. Pinned against
 * CC: Tweaked 1.21.1-1.122.0; when it updates, re-read {@code CommonHooks.onServerStarted}.
 */
@Mixin(targets = "dan200.computercraft.shared.CommonHooks", remap = false)
abstract class StartupTabsMixin {
    @Redirect(method = "onServerStarted", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/CreativeModeTabs;tryRebuildTabContents"
                    + "(Lnet/minecraft/world/flag/FeatureFlagSet;ZLnet/minecraft/core/HolderLookup$Provider;)Z"))
    private static boolean exile_compat$notYet(FeatureFlagSet features, boolean operator, HolderLookup.Provider registries) {
        return false;
    }
}
