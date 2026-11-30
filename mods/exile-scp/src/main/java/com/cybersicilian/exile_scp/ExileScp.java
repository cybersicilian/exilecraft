package com.cybersicilian.exile_scp;

import com.cybersicilian.exile_scp.mutation.Mutations;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

/**
 * Exile: SCP: the pack's anomalous specimens, creatures and plants from the echo worlds (the worlds the stars fell
 * from), caught and numbered by the old artificer order and loose since its containment cells failed. Each specimen
 * can carry a mutation from the world it came from ({@code exile/mutations} data). Design:
 * docs/exile-scp.md.
 */
@Mod(ExileScp.MOD_ID)
public final class ExileScp {
    public static final String MOD_ID = "exile_scp";
    public static final Logger LOG = LogUtils.getLogger();

    public ExileScp(IEventBus modBus, ModContainer container) {
        ScpRegistry.init(modBus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(Mutations.INSTANCE));
    }
}
