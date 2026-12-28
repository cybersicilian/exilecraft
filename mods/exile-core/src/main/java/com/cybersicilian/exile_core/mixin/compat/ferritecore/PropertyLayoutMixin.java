package com.cybersicilian.exile_core.mixin.compat.ferritecore;

import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import java.lang.ref.WeakReference;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReferenceArray;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** FerriteCore 7.0.3. Share the private read-only part of a completed layout. Leave
 * the state matrix and publicly exposed, mutable property set on their own block. */
@Mixin(targets = "malte0811.ferritecore.fastmap.FastMap", remap = false)
abstract class PropertyLayoutMixin {
    @Shadow @Final @Mutable private List<?> keys;
    @Shadow @Final @Mutable private Reference2IntMap<?> toKeyIndex;
    @Unique private static final AtomicReferenceArray<WeakReference<PropertyLayoutMixin>> exile$layouts =
            new AtomicReferenceArray<>(512);

    @Inject(method = "<init>(Ljava/util/Collection;Ljava/util/Map;Z)V", at = @At("RETURN"), require = 0, allow = 1)
    private void exile$shareLayout(Collection<?> properties, Map<?, ?> states, boolean compact, CallbackInfo ci) {
        int n = keys.size();
        if (n == 0 || n != toKeyIndex.size() || toKeyIndex.defaultReturnValue() != -1) return;
        int hash = compact ? 1 : -1;
        int i = 0;
        for (Object property : properties) {
            if (toKeyIndex.getInt(property) != i++) return;
            hash = 31 * hash + System.identityHashCode(property);
        }
        if (i != n) return;
        int slot = (hash ^ (hash >>> 16)) & (exile$layouts.length() - 1);
        var ref = exile$layouts.get(slot);
        var other = ref == null ? null : ref.get();
        if (other != null && n == other.keys.size() && keys.get(0).getClass() == other.keys.get(0).getClass()) {
            // The private lookup is keyed by reference. A hit requires the same property
            // objects at the same indices, hence the same factors for every key.
            i = 0;
            for (Object property : properties) {
                if (other.toKeyIndex.getInt(property) != i++) break;
                if (i == n) {
                    keys = other.keys;
                    toKeyIndex = other.toKeyIndex;
                    return;
                }
            }
        }
        exile$layouts.compareAndSet(slot, ref, new WeakReference<>(this));
    }
}
