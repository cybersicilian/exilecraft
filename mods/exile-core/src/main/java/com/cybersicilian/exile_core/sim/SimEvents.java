package com.cybersicilian.exile_core.sim;

import com.cybersicilian.exile.rules.sim.SimService;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.server.MinecraftServer;

/** The simulation's news, for other mods to hear on the server's thread: the world opened, and each season after it. */
public final class SimEvents {
    public interface Listener {
        /** The history is made, or a save is opened: the records as they stand. */
        default void opened(MinecraftServer server, SimService.Opened o) {
        }

        /** A season turned. Each comes once, in order, and counts as taken in when the world is next saved. */
        default void season(MinecraftServer server, SimService.Season s) {
        }
    }

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private SimEvents() {
    }

    public static void register(Listener listener) {
        LISTENERS.add(listener);
    }

    static SimService.Listener on(MinecraftServer server) {
        return new SimService.Listener() {
            @Override
            public void opened(SimService.Opened o) {
                for (Listener l : LISTENERS) l.opened(server, o);
            }

            @Override
            public void season(SimService.Season s) {
                for (Listener l : LISTENERS) l.season(server, s);
            }
        };
    }
}
