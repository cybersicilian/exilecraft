package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import net.minecraft.client.renderer.Sheets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Redwood needles keep one deep evergreen tint everywhere, like spruce, rather than the biome's foliage colour. */
@EventBusSubscriber(modid = ExileWilderness.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WildClient {
    static final int NEEDLES = 0x4F7A45;

    private WildClient() {
    }

    /** The sign atlas needs to know the redwood wood type before it builds its materials. */
    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> Sheets.addWoodType(WildBlocks.REDWOOD_TYPE));
    }

    @SubscribeEvent
    public static void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> NEEDLES, WildBlocks.REDWOOD_LEAVES.get());
    }

    @SubscribeEvent
    public static void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> NEEDLES, WildBlocks.REDWOOD_LEAVES.get());
    }
}
