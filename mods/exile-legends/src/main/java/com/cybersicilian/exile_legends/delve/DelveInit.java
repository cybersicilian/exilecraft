package com.cybersicilian.exile_legends.delve;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The world's delves in play (docs/emergent-dungeons.md, #2344): planned at world creation ({@link DelvePlans}, from the
 * realm's fleshing), kept with the world ({@link DelveData}), their interiors in {@code exile_legends:delves}
 * ({@link DelvePlots}), their mouths on the surface ({@link DelveMouths}), their doorway windows ({@link DelveWindows})
 * and {@code /legends delve} for ops.
 */
public final class DelveInit {
    private DelveInit() {}

    public static void init() {
        RadiantPlaces.init();   // camps and delves for radiant errands (#2726)
        DelveRising.init();     // the dead rise when the living come in (#2346), the trial chambers folded in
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
