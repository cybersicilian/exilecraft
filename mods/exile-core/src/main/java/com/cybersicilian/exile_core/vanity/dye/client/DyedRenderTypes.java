package com.cybersicilian.exile_core.vanity.dye.client;

import com.cybersicilian.exile_core.mixin.vanity.CompositeRenderTypeAccessor;
import com.cybersicilian.exile_core.mixin.vanity.CompositeStateAccessor;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

/**
 * Dyed copies of entity render types: the same texture, blending, depth test, culling, layering and output, drawn by
 * the dye shader with one look's uniforms. Cached per (original type, look) on the render thread, so the same texture
 * and look always batch together. Only textured entity types with vanilla's default texturing are dyed, which leaves
 * the enchantment glint (and anything else that scrolls its texture) alone.
 */
public final class DyedRenderTypes {
    private DyedRenderTypes() {}

    private static final Map<RenderType, Map<DyeLook, RenderType>> CACHE = new HashMap<>();

    /** Whether {@code type} is a textured entity type a dye may redraw. */
    public static boolean dyeable(RenderType type) {
        if (!(type instanceof CompositeRenderTypeAccessor c) || type.isOutline()) return false;
        if (type.format() != DefaultVertexFormat.NEW_ENTITY || type.mode() != VertexFormat.Mode.QUADS) return false;
        CompositeStateAccessor s = state(c);
        RenderStateShard.EmptyTextureStateShard texture = s.exile$texture();
        boolean textured = texture instanceof RenderStateShard.TextureStateShard || texture instanceof RenderStateShard.MultiTextureStateShard;
        return textured && s.exile$texturing() == RenderStateShard.DEFAULT_TEXTURING;
    }

    /** {@code type} drawn with {@code look}; {@code type} must be {@link #dyeable}. */
    public static RenderType of(RenderType type, DyeLook look) {
        return CACHE.computeIfAbsent(type, t -> new HashMap<>()).computeIfAbsent(look, l -> build(type, l));
    }

    private static CompositeStateAccessor state(CompositeRenderTypeAccessor type) {
        return (CompositeStateAccessor) (Object) type.exile$state();
    }

    private static RenderType build(RenderType type, DyeLook look) {
        CompositeStateAccessor s = state((CompositeRenderTypeAccessor) type);
        boolean seeThrough = look.program().translucent;
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(DyeShader.STATE)
                .setTextureState(s.exile$texture())
                .setTransparencyState(seeThrough ? RenderStateShard.TRANSLUCENT_TRANSPARENCY : s.exile$transparency())
                .setDepthTestState(s.exile$depthTest())
                .setCullState(s.exile$cull())
                .setLightmapState(RenderStateShard.LIGHTMAP)
                .setOverlayState(RenderStateShard.OVERLAY)
                .setLayeringState(s.exile$layering())
                .setOutputState(s.exile$output())
                .setTexturingState(DyeShader.uniforms(look))
                .setWriteMaskState(s.exile$writeMask())
                .createCompositeState(type.outline().isPresent());
        return RenderType.create("exile_core_dyed_armor", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                type.bufferSize(), type.affectsCrumbling(), type.sortOnUpload() || seeThrough, state);
    }
}
