package com.cybersicilian.exile_tinkers;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(ExileTinkers.MODID)
public final class ExileTinkers {
    public static final String MODID = "exile_tinkers";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ExileTinkers(IEventBus modBus, ModContainer container) {
        LOGGER.info("Exile Tinkers loading");
    }
}
