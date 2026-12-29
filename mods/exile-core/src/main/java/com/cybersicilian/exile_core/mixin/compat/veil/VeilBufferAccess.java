package com.cybersicilian.exile_core.mixin.compat.veil;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Keep Veil's texture parameters, format selection and GL calls on its private record. */
@Mixin(targets = "foundry.veil.impl.client.render.dynamicbuffer.DynamicBufferManager$DynamicBuffer", remap = false)
public interface VeilBufferAccess {
    @Invoker("init") void exile$init(int width, int height);
    @Invoker("resize") void exile$resize(int width, int height);
}
