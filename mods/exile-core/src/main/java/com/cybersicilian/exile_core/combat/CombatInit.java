package com.cybersicilian.exile_core.combat;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Wires gear-asks-for-skill (the wield config, table, held-weapon checks and the GameTest), the max-health ceiling,
 * party scaling (bosses, and ordinary mobs by players near at spawn), the per-player boss shares, the class
 * accessories (#2985) and the parry window (#731).
 */
public final class CombatInit {
    private CombatInit() {}

    public static void init(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, CombatConfig.SPEC, "exile_core-combat.toml");
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(WieldGameTest.class));
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(PartyMobsGameTest.class));
        NeoForge.EVENT_BUS.register(new Wielding());
        HealthCeiling.lift();
        NeoForge.EVENT_BUS.addListener(PartyScaling::onJoin);
        NeoForge.EVENT_BUS.addListener(PartyScaling::onIncomingDamage);
        PartyMobs.init();
        BossShares.init(modBus);
        ClassAccessories.init(modBus);
        ParryWindow.init(modBus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(WieldTable.INSTANCE);
            e.addListener(PartyScaling.INSTANCE);
        });
    }
}
