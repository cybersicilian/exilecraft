package com.cybersicilian.exile_legends.talk;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Legends' things to say live in the townsperson's one talk box (#1810, #2490 M5: Commons' {@code TownTopics} is the
 * only way in; the old sneak-use talk screen is gone), and the reeve's asks are asks.
 */
public final class TalkInit {
    private TalkInit() {}

    public static void init(IEventBus modBus) {
        com.cybersicilian.exile_core.skills.FieldSociety.elders = Founders::ask;
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(TalkBook.INSTANCE);
            e.addListener(LocalSpeech.INSTANCE);
        });
        com.cybersicilian.exile_commons.world.TownTopics.register(FavourTalk.PROVIDER);
        FavourTrail.init();
        com.cybersicilian.exile_commons.world.TownTopics.register(TalkActions.IN_BOX);
        com.cybersicilian.exile_core.ask.Asks.register(TalkInit::reeve);
    }

    /**
     * The reeve's board asks are the reeve's asks (#1811, #2490 M4): Exile Core's {@code Asks} marks the reeve "!" while
     * one stands; goods still go to the board.
     */
    private static java.util.Collection<com.cybersicilian.exile.rules.ask.Ask> reeve(ServerPlayer player, net.minecraft.world.entity.Entity who) {
        net.minecraft.server.MinecraftServer server = player.server;
        com.cybersicilian.exile_legends.reeve.ReeveData data = com.cybersicilian.exile_legends.reeve.ReeveData.get(server);
        return com.cybersicilian.exile_legends.folk.Towns.find(server, who.getUUID()).map(f -> f.town().settlement.id)
                .filter(town -> who.getUUID().equals(data.reeve(town)))
                .map(town -> data.open(town).stream().map(a -> a.asAsk(who.getUUID())).toList())
                .orElse(java.util.List.of());
    }
}
