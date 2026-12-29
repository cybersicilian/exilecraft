package com.cybersicilian.exile_core.mixin.compat.ferritecore;

import com.cybersicilian.exile_core.client.perf.MultipartIndex;
import java.util.Map;
import java.util.function.Function;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "malte0811.ferritecore.impl.Deduplicator", remap = false)
abstract class MultipartIndexMixin {
    @Redirect(method = "makeMultipartModel", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;"
                    + "Ljava/util/function/Function;)Ljava/lang/Object;"))
    private static Object exile$multipartModel(Map<?, ?> original, Object selectors, Function<Object, Object> create) {
        return MultipartIndex.model(selectors, create);
    }
}
