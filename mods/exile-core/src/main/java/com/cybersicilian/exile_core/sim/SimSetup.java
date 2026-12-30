package com.cybersicilian.exile_core.sim;

import com.cybersicilian.exile.rules.sim.AnnalWire;
import com.cybersicilian.exile.rules.sim.SimClient;
import net.minecraft.world.level.storage.LevelResource;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.sim.SpacetimeLink;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.world.prep.WorldPrep;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Installs the link to the simulation as {@code ExileServices.sim()} while a server runs, dedicated or integrated
 * (docs/spacetime.md). Its thread does the asking; a tick only takes in what has come back ({@link SimEvents}).
 *
 * <p>Each server has its own database, {@code exile-<uuid>}, holding its worlds' history and their economy; the
 * server's {@code config/exile_core-sim.toml} names it, as {@code libs/exile-sim/new-server.sh} wrote it. With no
 * address or database there, the link is off. The server's key for that database's gate is {@code EXILE_SIM_KEY} in
 * its environment, else the first line of {@code exile-sim.key} in its game directory (also written by the script).
 * {@code /exile sim setup} does the script's work from inside the game ({@link SimCommand}).
 */
public final class SimSetup {
    private static final long RETRY_MS = 1_000;
    /** Ticks between looks for a refusal the operators have not been told of. */
    private static final int WARN_EVERY = 100;
    /** How long a link waits for the world's identity to be made before trying again on its next round. */
    private static final long IDENTITY_WAIT_MS = 20_000;
    /** The key file in the game directory: never in config/ or the pack. */
    public static final String KEY_FILE = "exile-sim.key";
    private static final ModConfigSpec.ConfigValue<String> URL;
    private static final ModConfigSpec.ConfigValue<String> DATABASE;
    private static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        URL = b.comment("The SpacetimeDB server this server's world database is on: https://maincloud.spacetimedb.com,",
                "or http://127.0.0.1:3198 for libs/exile-sim/module/local.sh. Blank: no simulation.").define("url", "");
        DATABASE = b.comment("This server's world database, exile-<uuid> (libs/exile-sim/new-server.sh writes both).",
                "Blank: no simulation.").define("database", "");
        SPEC = b.build();
    }

    private static volatile SimClient live;
    private static volatile AnnalWire local;

    /**
     * Who last simulated this save, independent of the current launcher's
     * settings or connectivity. Expose no identity, path or pending messages.
     * Even a failed first link or an older outbox can predate a usable token.
     */
    public enum SavedSource {
        UNLINKED, ANNAL, HOSTED;

        static SavedSource of(SimData data) {
            var last = data.last();
            if (AnnalWire.ID.equals(last.token())) return ANNAL;
            if (!last.token().isEmpty() || !data.home().isEmpty() || last.taken() >= 0 || !last.outbox().isEmpty())
                return HOSTED;
            return UNLINKED;
        }
    }

    /** Server thread only, after the overworld has loaded. Does not start a link. */
    public static SavedSource savedSource(MinecraftServer server) {
        return SavedSource.of(SimData.get(server));
    }

    /** A launcher opt-in. Saves cannot select an executable or switch the hosted link on. */
    public static boolean annalEnabled() {
        return !System.getProperty("exile.annal", "").isBlank();
    }

    public static Optional<AnnalWire> annal() {
        return Optional.ofNullable(local);
    }
    /** The folder this save was copied from, while the save is an unlinked copy (#1774); null otherwise. */
    private static volatile String copiedFrom;

    private SimSetup() {
    }

    public static void init(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "exile_core-sim.toml");
        WorldPrep.beforeSpawn(SimSetup::start);   // a new world's history is made before its spawn is prepared (#1421)
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            if (live == null) start(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            poll(e.getServer());
            if (live != null && e.getServer().getTickCount() % WARN_EVERY == 0) SimCommand.warnOfRefusal(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> stop());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> SimCommand.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> SimCommand.warnOfCopy(e.getEntity()));
    }

    /** Takes in what has come back; a tick does it, and whoever waits for the history before the first tick. */
    public static void poll(MinecraftServer server) {
        if (live != null) live.poll(SimEvents.on(server));
    }

    /** Where this server's world database is. */
    public record Target(String url, String database) {
    }

    /** This server's world database, or none when the config names none. */
    public static Optional<Target> target() {
        if (annalEnabled()) return Optional.empty();
        String url = URL.get().strip(), database = DATABASE.get().strip();
        return url.isEmpty() || database.isEmpty() ? Optional.empty() : Optional.of(new Target(url, database));
    }

    /** The server's key for its database's gate: its environment's, else its key file's; blank when it has none. */
    public static String key() {
        String env = System.getenv("EXILE_SIM_KEY");
        if (env != null && !env.isBlank()) return env.strip();
        Path file = FMLPaths.GAMEDIR.get().resolve(KEY_FILE);
        try {
            return Files.isReadable(file) ? Files.readString(file).lines().findFirst().orElse("").strip() : "";
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Can't read {}: {}", file, e.toString());
            return "";
        }
    }

    /** Names this server's world database in its config, saves it, and links the running server to it now. */
    static void configure(MinecraftServer server, Target t) {
        URL.set(t.url());
        DATABASE.set(t.database());
        SPEC.save();
        start(server);
    }

    /**
     * The world's one identity in its database (#2320): the realm's token, kept in the overworld's save, which the
     * economy (Commons {@code EconomyLink}) and the factory lines (Compat {@code ManifoldKeeper}) speak as too, so the
     * database joins the world's rows by owner. Made now when the world has none. Blocks: never on the server thread.
     * Blank with no database, or while it is out of reach.
     */
    public static String identity() {
        SimClient l = live;
        return l == null ? "" : l.identity(IDENTITY_WAIT_MS);
    }

    /** Whether the history link is running on this server. */
    static boolean linked() {
        return live != null;
    }

    /** The folder the save this server runs was copied from, when it is a copy no operator has ruled on yet. */
    static Optional<String> copiedFrom() {
        return Optional.ofNullable(copiedFrom);
    }

    /**
     * An operator's ruling on a copied save (#1774), then the link. {@code ownLedger}: the copy drops the identity it
     * shares with its original and is given one of its own, so its history and economy start over in the database and
     * the original's ledger is never touched. Otherwise this folder is the original from now on (the other folder was
     * the backup) and keeps the ledger.
     */
    static void rule(MinecraftServer server, boolean ownLedger) {
        stop();
        SimData data = SimData.get(server);
        if (ownLedger) data.forget();
        data.home(folder(server));
        copiedFrom = null;
        start(server);
    }

    private static String folder(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().toString();
    }

    /**
     * Whether this save is a copy: it was last linked from another folder, and that folder still holds its own
     * simulation save. A save moved, renamed or restored over the original has no such other folder and is the
     * original still. A copy taken to another machine cannot be told apart and links as before.
     */
    private static boolean copied(SimData data, String here) {
        String home = data.home();
        if (home.isEmpty() || home.equals(here) || data.last().token().isEmpty()) return false;
        try {
            return Files.isRegularFile(Path.of(home, "data", "exile_core_sim.dat"));
        } catch (RuntimeException e) {
            return false; // a path this machine cannot even name is not a folder on it
        }
    }

    private static void start(MinecraftServer server) {
        stop();
        SimCommand.forgetWarned();
        if (annalEnabled()) {
            SimData data = SimData.get(server);
            String identity = data.last().token();
            if (!identity.isEmpty() && !identity.equals(AnnalWire.ID)) {
                throw new IllegalStateException("This save belongs to a hosted simulation. Open a fresh Annal world.");
            }
            Path program = Path.of(System.getProperty("exile.annal"));
            if (!program.isAbsolute()) throw new IllegalArgumentException("exile.annal requires an absolute path");
            Path folder = server.getWorldPath(LevelResource.ROOT).resolve("annal/record");
            try {
                AnnalWire wire = new AnnalWire(program, folder);
                local = wire;
                live = new SimClient(token -> wire, data.last(), ExileCore.LOGGER::warn, RETRY_MS, () -> "");
                data.follow(live);
                ExileServices.installSim(live);
                ExileCore.LOGGER.info("Annal opened {} at saved turn {}", folder, data.last().taken());
            } catch (IOException ex) {
                throw new IllegalStateException("Cannot start local Annal", ex);
            }
            return;
        }
        Target t = target().orElse(null);
        if (t == null) return;
        SimData data = SimData.get(server);
        if (AnnalWire.ID.equals(data.last().token())) {
            throw new IllegalStateException("This world needs its local Annal adapter");
        }
        String here = folder(server);
        if (copied(data, here)) {
            copiedFrom = data.home();
            ExileCore.LOGGER.warn("This world is a copy of the save in {} and shares its place in the simulation, so it is"
                    + " not linked: linking both would rewind each other's history. An operator runs /exile sim copy own"
                    + " (this copy starts a ledger of its own) or /exile sim copy original (this folder is the original"
                    + " now).", copiedFrom);
            return;
        }
        copiedFrom = null;
        data.home(here);
        live = new SimClient(token -> new SpacetimeLink(t.url(), t.database(), token), data.last(), ExileCore.LOGGER::warn,
                RETRY_MS, SimSetup::key);
        data.follow(live);
        ExileServices.installSim(live);
    }

    /** The world is saved by now. */
    private static void stop() {
        SimClient old = live;
        live = null;
        copiedFrom = null;
        ExileServices.installSim(SimService.NONE);
        AnnalWire child = local;
        local = null;
        if (child != null) child.close();
        if (old != null) old.close();
    }
}
