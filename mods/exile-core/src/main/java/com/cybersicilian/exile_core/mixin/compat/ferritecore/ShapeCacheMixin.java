package com.cybersicilian.exile_core.mixin.compat.ferritecore;

import com.cybersicilian.exile_core.client.perf.ShapeCaches;
import java.lang.invoke.MethodHandles;
import java.util.function.Consumer;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlockBehaviour.BlockStateBase.class, priority = 1500, remap = false)
abstract class ShapeCacheMixin {
    @Unique private static volatile Consumer<Object> exile$shapeCaches;

    // FerriteCore 7.0.3 writes the fresh record at TAIL with default order 1000.
    @Inject(method = "initCache", at = @At("TAIL"), order = 1200, require = 0, allow = 1)
    private void exile$shareShapeCache(CallbackInfo ci) {
        var share = exile$shapeCaches;
        if (share == null) exile$shapeCaches = share = ShapeCaches.bind(MethodHandles.lookup());
        share.accept(this);
    }
}
