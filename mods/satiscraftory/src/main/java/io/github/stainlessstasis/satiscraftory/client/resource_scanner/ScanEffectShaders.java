package io.github.stainlessstasis.satiscraftory.client.resource_scanner;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;

/** Registers the scan pulse's core shader ({@code shaders/core/scan_effect.*}). */
@EventBusSubscriber(modid = Satiscraftory.MODID, value = Dist.CLIENT)
public final class ScanEffectShaders {
    private static @Nullable ShaderInstance scanEffect;

    private ScanEffectShaders() {}

    public static @Nullable ShaderInstance scanEffect() {
        return scanEffect;
    }

    @SubscribeEvent
    static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(
                new ShaderInstance(event.getResourceProvider(),
                        ResourceLocation.fromNamespaceAndPath(Satiscraftory.MODID, "scan_effect"),
                        DefaultVertexFormat.POSITION),
                shader -> scanEffect = shader);
    }
}
