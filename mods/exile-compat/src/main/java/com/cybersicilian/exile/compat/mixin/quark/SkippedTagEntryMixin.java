package com.cybersicilian.exile.compat.mixin.quark;

import com.cybersicilian.exile.compat.quark.SkippedPosts;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagEntry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A tag entry naming one of Quark's skipped wooden posts counts as present, so the tags Quark's data adds them to still
 * load ({@link SkippedPosts}, #1360). Allocation-free: tag building calls this for every entry of every tag.
 */
@Mixin(TagEntry.class)
public abstract class SkippedTagEntryMixin {
    @Shadow
    @Final
    private ResourceLocation id;

    @Shadow
    @Final
    private boolean tag;

    @ModifyReturnValue(method = "build", at = @At("RETURN"))
    private boolean exile_compat$skippedPostPresent(boolean built) {
        return built || !tag && SkippedPosts.isSkipped(id);
    }
}
