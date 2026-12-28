package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.TagBindings;
import java.util.Collection;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = Holder.Reference.class, remap = false)
abstract class TagSnapshotMixin<T> {
    @Redirect(method = "bindTags", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Ljava/util/Set;copyOf(Ljava/util/Collection;)Ljava/util/Set;"))
    private Set<TagKey<T>> exile$tagSnapshot(Collection<TagKey<T>> tags) {
        return TagBindings.snapshot(tags);
    }
}
