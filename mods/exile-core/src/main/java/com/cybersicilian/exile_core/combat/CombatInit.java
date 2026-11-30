package com.cybersicilian.exile_core.combat;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/** Wires gear-asks-for-skill (the wield config, table, held-weapon checks and the GameTest) and party scaling. */
public final class CombatInit {
    private CombatInit() {}

    public static void init(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, CombatConfig.SPEC, "exile_core-combat.toml");
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(WieldGameTest.class));
        NeoForge.EVENT_BUS.register(new Wielding());
        NeoForge.EVENT_BUS.addListener(PartyScaling::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(WieldTable.INSTANCE));
    }
}
