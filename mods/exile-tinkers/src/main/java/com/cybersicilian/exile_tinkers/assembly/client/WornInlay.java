package com.cybersicilian.exile_tinkers.assembly.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.concurrent.Executor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.FastColor;
import org.lwjgl.opengl.GL11;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier.ArmorTexture;

/** Same non-decal armor pass as Sheets.armorTrimsSheet(false), with one full-UV image per worn overlay. */
final class WornInlay extends AbstractTexture implements ArmorTexture {
    private final ResourceLocation id;
    private final int mip;
    private InlayAtlas.Pixels pixels;
    private RenderType layer;

    WornInlay(ResourceLocation sprite, InlayAtlas.Pixels pixels, int mip) {
        id = sprite.withPrefix("dynamic/");
        this.pixels = pixels;
        this.mip = mip;
    }

    @Override public void renderTexture(Model model, PoseStack pose, MultiBufferSource buffers, int light,
                                        int overlay, float red, float green, float blue, float alpha, boolean foil) {
        if (pixels == null) return;
        if (layer == null) {
            Minecraft.getInstance().getTextureManager().register(id, this);
            layer = RenderType.armorCutoutNoCull(id);
        }
        model.renderToBuffer(pose, buffers.getBuffer(layer), light, overlay,
                FastColor.ARGB32.colorFromFloat(alpha, red, green, blue));
    }

    @Override public void load(ResourceManager resources) {
        RenderSystem.assertOnRenderThread();
        int bound = GlStateManager._getInteger(GL11.GL_TEXTURE_BINDING_2D);
        try (var sprite = pixels.expand(id)) {
            sprite.increaseMipLevel(mip);
            TextureUtil.prepareImage(getId(), mip, 64, 32);
            sprite.uploadFirstFrame(0, 0);
        } finally {
            GlStateManager._bindTexture(bound);
        }
    }

    // Atlas ownership controls lifetime. Do not recreate the outgoing generation on F3+T.
    @Override public void reset(TextureManager manager, ResourceManager resources, ResourceLocation key, Executor executor) {}

    void retire() {
        pixels = null;
        if (layer != null) {
            var textures = Minecraft.getInstance().getTextureManager();
            if (textures.getTexture(id, null) == this) textures.release(id);
            layer = null;
        }
    }
}
