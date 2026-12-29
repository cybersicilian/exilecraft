package com.cybersicilian.exile_core.client.motion;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Small client animations that make the world feel less snapped together. First: doors, trapdoors and fence gates
 * swing ({@link Swings}). Nothing here touches game state: the server and other players see the same blocks, and a
 * player who turns it off in {@code exile_core-motion.toml} sees vanilla.
 */
public final class MotionClient {
    private MotionClient() {}

    public static void init(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, MotionConfig.SPEC, "exile_core-motion.toml");
        modBus.addListener(HiddenWhileSwinging::wrap);
        com.cybersicilian.exile_core.multiblock.service.client.ServiceHousing.init(modBus);
        com.cybersicilian.exile_core.client.terrain.TerrainBlending.init(modBus);
        com.cybersicilian.exile_core.client.bloom.SeasonalFlowers.init(modBus);   // wildflowers by local season (#1781)
        NeoForge.EVENT_BUS.addListener(SwingRenderer::onRender);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> Swings.tick());
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (e.getLevel().isClientSide()) Swings.clear();
        });
    }
}
