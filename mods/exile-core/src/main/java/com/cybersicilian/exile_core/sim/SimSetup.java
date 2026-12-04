package com.cybersicilian.exile_core.sim;

import com.cybersicilian.exile.rules.sim.SimClient;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.sim.SpacetimeLink;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.world.prep.WorldPrep;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Installs the link to the simulation as {@code ExileServices.sim()} while a server runs, dedicated or integrated
 * (docs/spacetime.md). Its thread does the asking; a tick only takes in what has come back ({@link SimEvents}). With no
 * address in {@code config/exile_core-sim.toml} the link is off.
 */
public final class SimSetup {
    private static final long RETRY_MS = 1_000;
    /** Where a server with the key goes when no address is set: Ian's servers (#1773, libs/exile-sim/module/README.md). */
    private static final String MAINCLOUD = "https://maincloud.spacetimedb.com";
    private static final String MAINCLOUD_DATABASE = "exilecraft-history";
    private static final ModConfigSpec.ConfigValue<String> URL;
    private static final ModConfigSpec.ConfigValue<String> DATABASE;
    private static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        URL = b.comment("The SpacetimeDB server the world's politics and history live on, such as http://127.0.0.1:3198",
                "(libs/exile-sim/module/local.sh). Blank: Maincloud's exilecraft-history on a server whose environment holds",
                "EXILE_SIM_KEY, else no simulation.").define("url", "");
        DATABASE = b.define("database", "exile-sim");
        SPEC = b.build();
    }

    private static SimClient live;

    private SimSetup() {
    }

    public static void init(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "exile_core-sim.toml");
        WorldPrep.beforeSpawn(SimSetup::start);   // a new world's history is made before its spawn is prepared (#1421)
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            if (live == null) start(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> poll(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> stop());
    }

    /** Takes in what has come back; a tick does it, and whoever waits for the history before the first tick. */
    public static void poll(MinecraftServer server) {
        if (live != null) live.poll(SimEvents.on(server));
    }

    private static void start(MinecraftServer server) {
        stop();
        String url = URL.get().strip();
        String database = DATABASE.get().strip();
        if (url.isEmpty()) {
            String key = System.getenv("EXILE_SIM_KEY");
            if (key == null || key.isBlank()) return;
            url = MAINCLOUD;
            database = MAINCLOUD_DATABASE;
        }
        String at = url, db = database;
        SimData data = SimData.get(server);
        live = new SimClient(token -> new SpacetimeLink(at, db, token), data.last(), ExileCore.LOGGER::warn, RETRY_MS);
        data.follow(live);
        ExileServices.installSim(live);
    }

    /** The world is saved by now. */
    private static void stop() {
        SimClient old = live;
        live = null;
        ExileServices.installSim(SimService.NONE);
        if (old != null) old.close();
    }
}
