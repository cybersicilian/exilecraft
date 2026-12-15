package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.sim.AnnalWire;
import com.cybersicilian.exile_core.sim.SimSetup;
import java.util.Optional;
import net.neoforged.fml.ModList;

/**
 * Exile Core's save-local Annal link (#3353): whether this server runs on it (the launcher's {@code -Dexile.annal}),
 * and the wire to its child while it is up. Off without Core.
 */
public final class CoreAnnal {
    private CoreAnnal() {
    }

    /** Whether Annal decides the simulation here; the Java books stand down when it does. */
    public static boolean on() {
        return ModList.get().isLoaded("exile_core") && SimSetup.annalEnabled();
    }

    /** The wire to this server's Annal child, while it runs. */
    public static Optional<AnnalWire> wire() {
        return on() ? SimSetup.annal() : Optional.empty();
    }
}
