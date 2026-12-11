package com.cybersicilian.terramity.client;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.block.StygianBlood;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Vector3f;

/** How stygian blood looks: upstream's animated still and flow sheets, translucent, with a close dark-red fog inside. */
@EventBusSubscriber(modid = Terramity.MOD_ID, value = Dist.CLIENT)
final class BloodClient {
    private static final ResourceLocation STILL = Terramity.id("block/stygian_blood_still");
    private static final ResourceLocation FLOW = Terramity.id("block/stygian_blood_flow");
    private static final ResourceLocation OVERLAY = Terramity.id("textures/stygian_blood_overlay.png");

    private BloodClient() {}

    @SubscribeEvent
    static void extensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return STILL;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return FLOW;
            }

            @Override
            public ResourceLocation getRenderOverlayTexture(net.minecraft.client.Minecraft mc) {
                return OVERLAY;
            }

            @Override
            public Vector3f modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
                                           float darken, Vector3f colour) {
                return new Vector3f(0.4F, 0F, 0F);
            }

            @Override
            public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float renderDistance, float partialTick,
                                        float near, float far, FogShape shape) {
                RenderSystem.setShaderFogStart(0F);
                RenderSystem.setShaderFogEnd(8F);
                RenderSystem.setShaderFogShape(FogShape.SPHERE);
            }
        }, StygianBlood.TYPE.get());
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(StygianBlood.SOURCE.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(StygianBlood.FLOWING.get(), RenderType.translucent());
        });
    }
}
