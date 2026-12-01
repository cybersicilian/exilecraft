package com.cybersicilian.exile_core.mixin.vanity;

import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads a composite render type's state (the class is package-private), so a dyed copy can keep its texture, blending,
 * depth and layering and swap only the shader ({@code vanity/dye/client/DyedRenderTypes}).
 */
@Mixin(targets = "net.minecraft.client.renderer.RenderType$CompositeRenderType")
public interface CompositeRenderTypeAccessor {
    @Accessor("state")
    RenderType.CompositeState exile$state();
}
