package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.vanity.dye.client.ShaderPacks;
import com.mojang.blaze3d.vertex.*;
import java.io.IOException;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/** The chunk draws ordinary polished blackstone. Only the inscription emits light. */
final class RuneGlow {
    private static ShaderInstance shader;
    private static Boolean usingGlow;
    private static final RuneGlow[] styles = new RuneGlow[Mark.values().length * 4];
    private final ResourceLocation texture;
    private RenderType layer;

    private RuneGlow(int mark, int lit, int active) {
        texture = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,
                "textures/block/sigil_" + mark + "_" + lit + "_" + active + ".png");
    }

    static void register(RegisterShadersEvent event) {
        try {
            var id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "rune_glow");
            event.registerShader(new ShaderInstance(event.getResourceProvider(), id,
                    DefaultVertexFormat.NEW_ENTITY), loaded -> {
                shader = loaded;
                usingGlow = null;
                ExileCore.LOGGER.info("Rune Glow shader loaded");
            });
        } catch (IOException e) {
            shader = null;
            ExileCore.LOGGER.warn("Using simple emissive runes", e);
        }
    }

    private RenderType layer() {
        boolean current = shader != null && !ShaderPacks.inUse();
        if (usingGlow == null || usingGlow != current) {
            usingGlow = current;
            ExileCore.LOGGER.info("Rune surface renderer selected {}", current ? "rune_glow" : "simple emissive");
        }
        if (!current) return RenderType.eyes(texture);
        if (layer == null) {
            var state = RenderType.CompositeState.builder()
                    .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> shader))
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false);
            layer = RenderType.create("exile_rune_glow", DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS, 1536, false, false, state);
        }
        return layer;
    }

    static void draw(BlockState state, PoseStack.Pose pose, MultiBufferSource buffers) {
        int mark = Mark.values()[state.getValue(RuneBlock.MARK)].sigil();
        int lit = state.getValue(BlockStateProperties.LIT) ? 1 : 0;
        int active = state.getValue(RuneBlock.ACTIVE) ? 1 : 0;
        int key = mark * 4 + lit * 2 + active;
        if (styles[key] == null) styles[key] = new RuneGlow(mark, lit, active);
        var v = buffers.getBuffer(styles[key].layer());
        int energy = active == 1 ? 255 : lit == 1 ? 180 : 85;
        point(v, pose, 0, 0, energy);
        point(v, pose, 0, 1, energy);
        point(v, pose, 1, 1, energy);
        point(v, pose, 1, 0, energy);
    }

    private static void point(VertexConsumer v, PoseStack.Pose pose, int x, int z, int energy) {
        v.addVertex(pose, x, 1.003f, z).setColor(255, 255, 255, energy).setUv(x, z)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
