package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.TagBindings;
import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = MappedRegistry.class, remap = false)
abstract class TagBindingsMixin<T> {
    @Shadow @Final private Map<ResourceKey<T>, Holder.Reference<T>> byKey;

    @Redirect(method = "bindTags", require = 0, allow = 1,
            at = @At(value = "NEW", target = "()Ljava/util/IdentityHashMap;"))
    private IdentityHashMap<Holder.Reference<T>, List<TagKey<T>>> exile$tagBatch() {
        return new TagBindings<>(byKey.size());
    }

    @Redirect(method = "lambda$bindTags$9", require = 0, allow = 1,
            at = @At(value = "NEW", target = "()Ljava/util/ArrayList;"))
    private static <T> ArrayList<TagKey<T>> exile$tagRow(Map<?, ?> batch, Holder.Reference<T> holder) {
        return TagBindings.row(batch);
    }
}
