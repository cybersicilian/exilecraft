package com.cybersicilian.exile_core.mixin.compat.fancymenu;

import com.cybersicilian.exile_core.client.perf.PackedLocations;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Snapshot the filtered result where FancyMenu 3.11.0 normally copies it for the resource picker. */
@Mixin(targets = "de.keksuccino.fancymenu.util.resource.ClientResourceIndexBuilder", remap = false)
abstract class CompactPickerMixin {
    @Inject(method = "build", cancellable = true, require = 0, allow = 1,
            at = @At(value = "NEW", target = "(Ljava/util/Collection;)Ljava/util/LinkedHashSet;"))
    private static void exile$packLocations(ResourceManager manager, CallbackInfoReturnable<Set<ResourceLocation>> out,
            @Local(ordinal = 0) LinkedHashSet<ResourceLocation> locations) {
        var snapshot = PackedLocations.snapshot(locations);
        if (snapshot != null) out.setReturnValue(snapshot);
    }
}
