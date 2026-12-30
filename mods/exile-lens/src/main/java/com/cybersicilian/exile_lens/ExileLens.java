package com.cybersicilian.exile_lens;

import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Exile Lens: a dev-only client mod that flies a camera tour of a fresh world and saves screenshots, so world
 * generation can be judged by eye (docs/worldgen.md, "How we look at it"). It also carries the pack's data packs
 * in its jar so a dev world has them. Never shipped in the pack.
 */
@Mod(ExileLens.MODID)
public final class ExileLens {
    public static final String MODID = "exile_lens";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ExileLens(IEventBus modBus, ModContainer container) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.register(new LensClient());
            LensEffects.install();
        }
    }
}
