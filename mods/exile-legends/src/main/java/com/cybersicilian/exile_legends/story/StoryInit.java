package com.cybersicilian.exile_legends.story;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Exile AI in play (docs/exile-ai.md): undertakings (#1660) with the season's pass and players' deeds (#3135), ties
 * and epithets (#1716) and variety (#1732); the figures who stand for the ledger's people; events and the letters
 * that bring them (#1698); and the roads' scenes (#1699).
 */
public final class StoryInit {
    private StoryInit() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(EpithetTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(SkaldPlay.INSTANCE));
        SkaldPlay.init();   // Skald's packages, triggers and cues (#1722 P7)
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> StoryCommand.register(e.getDispatcher()));
        Undertakings.init();
        StoryFigures.init();
        StoryEvents.init();
        RoadScenes.init();
    }
}
