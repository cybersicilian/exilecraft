package com.cybersicilian.exile_core.mixin.vanity;

import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The shards of a composite render type's state that a dyed copy keeps ({@code vanity/dye/client/DyedRenderTypes}). */
@Mixin(RenderType.CompositeState.class)
public interface CompositeStateAccessor {
    @Accessor("textureState")
    RenderStateShard.EmptyTextureStateShard exile$texture();

    @Accessor("transparencyState")
    RenderStateShard.TransparencyStateShard exile$transparency();

    @Accessor("depthTestState")
    RenderStateShard.DepthTestStateShard exile$depthTest();

    @Accessor("cullState")
    RenderStateShard.CullStateShard exile$cull();

    @Accessor("layeringState")
    RenderStateShard.LayeringStateShard exile$layering();

    @Accessor("outputState")
    RenderStateShard.OutputStateShard exile$output();

    @Accessor("texturingState")
    RenderStateShard.TexturingStateShard exile$texturing();

    @Accessor("writeMaskState")
    RenderStateShard.WriteMaskStateShard exile$writeMask();
}
