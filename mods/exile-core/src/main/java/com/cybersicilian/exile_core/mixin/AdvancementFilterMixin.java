package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.progress.AdvancementFilter;
import com.google.gson.JsonElement;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ServerAdvancementManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Strips the advancements the pack doesn't own before they are parsed ({@link AdvancementFilter}). */
@Mixin(ServerAdvancementManager.class)
abstract class AdvancementFilterMixin {
    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("HEAD"))
    private void exile$filter(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler,
                              CallbackInfo ci) {
        AdvancementFilter.apply(files, rm);
    }
}
