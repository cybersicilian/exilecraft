package com.cybersicilian.exile_legends.calling;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Calling (Living world tab, idea 8). {@link #init} is the one line ExileLegends calls. */
public final class CallingInit {
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileLegends.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Relic>> RELIC =
            COMPONENTS.registerComponentType("relic", b -> b.persistent(Relic.CODEC).networkSynchronized(Relic.STREAM_CODEC));

    private CallingInit() {
    }

    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((AddReloadListenerEvent e) -> e.addListener(CallingTables.INSTANCE));
        game.addListener(CallingManager::onServerTick);
        com.cybersicilian.exile_commons.town.Absences.register(CallingManager::away);
        com.cybersicilian.exile_commons.town.MoodModifiers.register(CallingManager::moodOffset);
        game.addListener(CallingManager::onRightClickBlock);
        CallingAsks.install();   // a player's own calling on the quest tracker (#2711)
        game.addListener(RelicVerbs::onRightClickItem);
        game.addListener(RelicVerbs::onPlayerTick);
        game.addListener(RelicVerbs::onLogout);
        game.addListener(RelicVerbs::onServerStopping);
    }
}
