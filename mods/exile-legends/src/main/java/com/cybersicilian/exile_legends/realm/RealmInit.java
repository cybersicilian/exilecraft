package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_core.world.prep.WorldPrep;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** The realms' history at a new world's creation (docs/realms.md R3, #1421). */
public final class RealmInit {
    private RealmInit() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(RealmPeoples.INSTANCE));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> RealmCommand.register(e.getDispatcher()));
        WorldPrep.beforeSpawn(RealmHistory::beforeSpawn);
    }
}
