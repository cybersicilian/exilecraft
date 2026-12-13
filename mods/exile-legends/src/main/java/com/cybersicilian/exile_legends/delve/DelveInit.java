package com.cybersicilian.exile_legends.delve;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The world's delves in play (docs/emergent-dungeons.md, #2344): planned at world creation ({@link DelvePlans}, from the
 * realm's fleshing), kept with the world ({@link DelveData}), their interiors in {@code exile_legends:delves}
 * ({@link DelvePlots}), their mouths on the surface ({@link DelveMouths}), their doorway windows ({@link DelveWindows}),
 * their Skald quests ({@link DelveQuests}, #2391) and {@code /legends delve} for ops.
 */
public final class DelveInit {
    private DelveInit() {}

    public static void init(IEventBus modBus) {
        RadiantPlaces.init();   // camps and delves for radiant errands (#2726)
        DelveRising.init();     // the dead rise when the living come in (#2346), the trial chambers folded in
        DelveGate.init();       // the puzzle gate before the hoard opens when its dials show the answer (#3158)
        DelveQuests.init();     // each delve's Skald quest cast from its plan (#2391)
        DelveBeasts.init();     // live historical beasts at lairs and slaying records (#1694)
        modBus.addListener((RegisterGameTestsEvent e) -> {
            e.register(DelveQuestGameTest.class);
            e.register(LairBeastsGameTest.class);
        });
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(SetPieceTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level && level == level.getServer().overworld()) {
                DelveMouths.look(level);
                DelveWindows.look(level);   // the Exile Portals doorway once a player is near
            }
        });
        NeoForge.EVENT_BUS.addListener(DelveMouths::use);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> DelveWindows.forget());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> DelveCommand.register(e.getDispatcher()));
    }
}
