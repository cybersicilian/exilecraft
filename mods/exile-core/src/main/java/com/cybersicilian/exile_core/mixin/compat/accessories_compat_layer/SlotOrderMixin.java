package com.cybersicilian.exile_core.mixin.compat.accessories_compat_layer;

import com.cybersicilian.exile_core.client.perf.SortedIterator;
import java.util.Iterator;
import java.util.stream.Stream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The bridge sorts before it maps entries to handlers. Keep its comparator and lazy mapping. */
@Mixin(targets = "io.wispforest.accessories_compat.utils.ImmutableDelegatingMap", remap = false)
abstract class SlotOrderMixin {
    @Redirect(method = {"lambda$values$0", "lambda$keySet$0", "lambda$entrySet$0"}, require = 0, allow = 3,
            at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;iterator()Ljava/util/Iterator;"))
    private Iterator<?> exile$sortedSlots(Stream<?> sorted) {
        return new SortedIterator<>(sorted);
    }
}
