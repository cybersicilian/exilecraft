package com.cybersicilian.exile.compat.cctweaked;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The creative tabs, built on the server the first time CC: Tweaked asks which tabs an item is in, not at every server
 * start (#968, #1095). CC: Tweaked 1.122.0 rebuilt every mod's tab contents in {@code CommonHooks.onServerStarted}
 * only so a computer's item details can list an item's "itemGroups"; in this pack that build (Tinkers' tool tabs,
 * Railways' palettes and the rest) held the server thread for 10 to 75 seconds between "Done" and the started
 * handlers, on every dedicated-server start and singleplayer world load, and on a client it raced the render thread's
 * own tab build.
 *
 * <p>Built once per server, on the server thread: a computer asking from another thread gets the build queued for the
 * next tick (its first answer may list no groups). The same call CC made, so the result is unchanged.
 */
public final class TabsOnDemand {
    private static volatile MinecraftServer builtFor;

    static {
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            if (builtFor == e.getServer()) builtFor = null;
        });
    }

    private TabsOnDemand() {
    }

    public static void ensureBuilt() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server == builtFor) {
            return;
        }
        if (server.isSameThread()) {
            build(server);
        } else {
            server.execute(() -> build(server));
        }
    }

    private static void build(MinecraftServer server) {
        if (server == builtFor) {
            return;
        }
        builtFor = server;
        CreativeModeTabs.tryRebuildTabContents(server.getWorldData().enabledFeatures(), false, server.registryAccess());
    }
}
