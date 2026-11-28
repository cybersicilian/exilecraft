package com.cybersicilian.exile_core;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(ExileCore.MODID)
public final class ExileCore {
    public static final String MODID = "exile_core";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ExileCore(IEventBus modBus, ModContainer container) {
        LOGGER.info("Exile Core loading");
    }
}
