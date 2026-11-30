package com.cybersicilian.exile.compat.extinguish;

import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Each twin draws in its source's render layer. Mods that set cutout or translucent in code (not in the model file)
 * would otherwise leave the twin's torch or lantern drawn solid, with black where the source is see-through.
 */
@EventBusSubscriber(modid = ExileCompat.MOD_ID, value = Dist.CLIENT)
public final class SnuffedClient {
    private SnuffedClient() {}

    @SubscribeEvent
    @SuppressWarnings("deprecation") // the per-block layer map is still how NeoForge 1.21.1 falls back for JSON models
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> Snuffed.twins().forEach((source, twin) -> {
            RenderType layer = ItemBlockRenderTypes.getChunkRenderType(source.defaultBlockState());
            if (layer != RenderType.solid()) ItemBlockRenderTypes.setRenderLayer(twin, layer);
        }));
    }
}
