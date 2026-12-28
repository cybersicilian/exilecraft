package com.cybersicilian.exile_core.sim;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.sim.SimContract;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.sim.SpacetimeLink;
import com.cybersicilian.exile.rules.sim.SpacetimeLogin;
import com.cybersicilian.exile.rules.sim.SpacetimeWebLogin;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.mojang.brigadier.CommandDispatcher;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.loading.FMLPaths;

/**
 * {@code /exile sim}: this server's link to its world database (docs/spacetime.md). {@code /exile sim setup} does what
 * {@code libs/exile-sim/new-server.sh} does, from inside the game: publishes the module Exile Core's jar carries to the
 * server's {@code exile-<uuid>} on Maincloud (made on the first run, updated in place after) as the SpacetimeDB account
 * this machine is logged in as ({@link SpacetimeLogin}); sets the database's gate with the server's key, made once into
 * {@code exile-sim.key}; names the database in {@code config/exile_core-sim.toml}; and links the running server at once.
 * A machine with no login (a rented server) signs in from here (#2234): the operator gets the sign-in link
 * {@code spacetime login} would open ({@link SpacetimeWebLogin}), and the account token comes back to the server alone,
 * kept owner-only in {@code exile-sim.account} beside the key, never in chat or the log. For operators, the server
 * console and the singleplayer host.
 */
final class SimCommand {
    static final String MAINCLOUD = "https://maincloud.spacetimedb.com";
    /** Put in the jar by Exile Core's build (simModuleResource). */
    static final String MODULE = "/exile_core/sim/exile_sim_module.wasm";
    /** The account token an in-game sign-in got, in the game directory beside the key file: never in config/. */
    static final String ACCOUNT_FILE = "exile-sim.account";
    /** How long a sign-in link stays good for before setup gives up on it. */
    private static final Duration SIGN_IN_WAIT = Duration.ofMinutes(10);
    private static final String REOPEN = "A world still without its history is given it when it is next opened.";
    private static final Set<UUID> WARNED = ConcurrentHashMap.newKeySet();
    private static final AtomicBoolean SIGNING_IN = new AtomicBoolean();
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Exile sim setup");
        t.setDaemon(true);
        return t;
    });

    private SimCommand() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("exile").then(Commands.literal("sim").requires(SimCommand::admin)
                .executes(ctx -> status(ctx.getSource()))
                .then(Commands.literal("setup").executes(ctx -> setup(ctx.getSource())))
                .then(Commands.literal("copy")
                        .then(Commands.literal("own").executes(ctx -> ruleOnCopy(ctx.getSource(), true)))
                        .then(Commands.literal("original").executes(ctx -> ruleOnCopy(ctx.getSource(), false))))));
    }

    private static final String COPY_HOW = " /exile sim copy own starts this copy on a ledger of its own (its history and"
            + " economy begin again; the original keeps its own). /exile sim copy original says this folder is the"
            + " original now and keeps the ledger: only when the other folder will not be played again.";

    /** A copied save (#1774) is not linked until an operator says which of the two it is. */
    private static int ruleOnCopy(CommandSourceStack src, boolean ownLedger) {
        if (SimSetup.copiedFrom().isEmpty()) {
            fail(src, "This world is not an unlinked copy: nothing to rule on.");
            return 0;
        }
        SimSetup.rule(src.getServer(), ownLedger);
        say(src, ownLedger ? "This copy has a ledger of its own from now on. The original's is untouched."
                : "This folder is the original now and keeps the ledger. Don't play the other folder again while linked.");
        return 1;
    }

    /** Tells an operator who logs in to a copied save why its simulation is not linked, and what to run. */
    static void warnOfCopy(Player player) {
        if (!(player instanceof ServerPlayer p) || SimSetup.copiedFrom().isEmpty()) return;
        MinecraftServer server = p.getServer();
        if (server == null || !(p.hasPermissions(4) || server.isSingleplayerOwner(p.getGameProfile()))) return;
        Cue.read(p, List.of(Component.literal("This world is a copy of the save in " + SimSetup.copiedFrom().get()
                + ", so its simulation is not linked (two copies would rewind each other)." + COPY_HOW)));
    }

    /**
     * Tells each operator once a link why the simulation will not serve this world: with no word, a world is made and
     * played without its history and nobody knows but the log (2026-12-17). An old database is updated with a click.
     */
    static void warnOfRefusal(MinecraftServer server) {
        SimService.Status s = ExileServices.sim().status();
        if (s.state() != SimService.State.REFUSED) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!(p.hasPermissions(4) || server.isSingleplayerOwner(p.getGameProfile())) || !WARNED.add(p.getUUID())) continue;
            Component warning = Component.literal("The world's history and its realms are not running: " + s.why() + ".");
            if (!s.why().endsWith(SimContract.OLD_DATABASE) || SimSetup.annalEnabled()) {
                Cue.read(p, List.of(warning));
                continue;
            }
            Cue.read(p, List.of(warning, Component.literal("[Update the database]").withStyle(t -> t.withColor(ChatFormatting.AQUA)
                            .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/exile sim setup")))
                    .append(Component.literal(" publishes this game's version to your SpacetimeDB account. "
                            + REOPEN).withStyle(ChatFormatting.RESET))));
        }
    }

    /** A new link: whoever was told of the last one's refusal is told of the next one's. */
    static void forgetWarned() {
        WARNED.clear();
    }

    private static boolean admin(CommandSourceStack src) {
        if (src.hasPermission(4)) return true;
        ServerPlayer p = src.getPlayer();
        return p != null && src.getServer().isSingleplayerOwner(p.getGameProfile());
    }

    private static int status(CommandSourceStack src) {
        if (SimSetup.annalEnabled()) {
            var s = com.cybersicilian.exile_core.api.ExileServices.sim().status();
            say(src, "Local simulation " + s.state() + ", season " + s.turn() + " " + s.why());
            return SimSetup.annal().isPresent() ? 1 : 0;
        }
        Optional<SimSetup.Target> at = SimSetup.target();
        if (at.isEmpty()) {
            say(src, "Simulation: off. /exile sim setup gives this server its own database.");
            return 0;
        }
        if (SimSetup.copiedFrom().isPresent()) {
            say(src, "Simulation: not linked. This world is a copy of the save in " + SimSetup.copiedFrom().get() + "."
                    + COPY_HOW);
            return 0;
        }
        SimSetup.Target t = at.get();
        say(src, "Simulation: " + t.database() + (SimSetup.linked() ? ", linked" : ", not linked")
                + (SimSetup.key().isEmpty() ? ", no key" : ", key set"));
        MinecraftServer server = src.getServer();
        WORK.execute(() -> {
            String line;
            try {
                SpacetimeLink l = new SpacetimeLink(t.url(), t.database(), "");
                try {
                    List<Map<String, Object>> worlds = l.rows("econ_world");
                    line = worlds.isEmpty() ? "No world's economy has reached it yet."
                            : "Economy in it: " + worlds.stream().map(w -> w.get("name") + " (day " + whole(w.get("day")) + ")")
                                    .collect(Collectors.joining(", "));
                } finally {
                    l.close();
                }
            } catch (IOException e) {
                line = "Can't read it: " + e.getMessage();
            }
            String out = line;
            server.execute(() -> say(src, out));
        });
        return 1;
    }

    private static int setup(CommandSourceStack src) {
        if (SimSetup.annalEnabled()) {
            fail(src, "This server uses the local simulation. Hosted setup is disabled.");
            return 0;
        }
        byte[] wasm = module();
        if (wasm == null) {
            fail(src, "This Exile Core was built without the simulation module (no rustup cargo when it was built).");
            return 0;
        }
        Optional<String> account = SpacetimeLogin.token(accountFile());
        if (account.isEmpty()) return signIn(src, wasm);
        publish(src, wasm, account.get());
        return 1;
    }

    /**
     * Signs this machine in to a SpacetimeDB account from the game: the operator gets the link, and once they approve
     * it the server keeps the account token and setup goes on. Its own thread waits, so {@code /exile sim} still answers.
     */
    private static int signIn(CommandSourceStack src, byte[] wasm) {
        if (!SIGNING_IN.compareAndSet(false, true)) {
            fail(src, "A SpacetimeDB sign-in is already waiting: follow the link it gave.");
            return 0;
        }
        say(src, "This machine has no SpacetimeDB login. Asking for a sign-in link...");
        MinecraftServer server = src.getServer();
        Thread t = new Thread(() -> {
            try (SpacetimeWebLogin login = SpacetimeWebLogin.begin(SpacetimeWebLogin.AUTH_HOST)) {
                String link = login.link();
                server.execute(() -> src.sendSuccess(() -> Component.literal("Sign in to SpacetimeDB to give this server its database"
                        + " (good for " + SIGN_IN_WAIT.toMinutes() + " minutes): ").append(Component.literal(link)
                        .withStyle(s -> s.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, link))
                                .withColor(ChatFormatting.AQUA).withUnderlined(true))), false));
                String token = login.await(SIGN_IN_WAIT, Duration.ofSeconds(1));
                SpacetimeLogin.store(accountFile(), token);
                server.execute(() -> {
                    say(src, "Signed in; this server keeps the login. Setting up...");
                    publish(src, wasm, token);
                });
            } catch (IOException | RuntimeException e) {
                ExileCore.LOGGER.warn("/exile sim setup sign-in: {}", e.toString());
                server.execute(() -> fail(src, "Sign-in failed: " + e.getMessage() + ". /exile sim setup tries again."));
            } finally {
                SIGNING_IN.set(false);
            }
        }, "Exile sim sign-in");
        t.setDaemon(true);
        t.start();
        return 1;
    }

    private static void publish(CommandSourceStack src, byte[] wasm, String account) {
        SimSetup.Target t = SimSetup.target().filter(x -> x.database().startsWith("exile-"))
                .orElseGet(() -> new SimSetup.Target(MAINCLOUD, "exile-" + UUID.randomUUID()));
        say(src, "Publishing " + t.database() + "...");
        MinecraftServer server = src.getServer();
        WORK.execute(() -> {
            try {
                SpacetimeLink.publish(t.url(), t.database(), wasm, account);
                String key = key();
                SpacetimeLink l = new SpacetimeLink(t.url(), t.database(), account);
                String refused;
                try {
                    refused = l.call("set_gate", List.of(key)).refusal();
                } finally {
                    l.close();
                }
                if (!refused.isEmpty()) throw new IOException("the gate refused the key: " + refused);
                server.execute(() -> {
                    SimSetup.configure(server, t);
                    say(src, "Linked to " + t.database() + ". Its towns go up within half a minute; /exile sim lists them. "
                            + REOPEN);
                });
            } catch (IOException | RuntimeException e) {
                ExileCore.LOGGER.warn("/exile sim setup: {}", e.toString());
                boolean forgot = String.valueOf(e.getMessage()).contains("HTTP 401") && SpacetimeLogin.forget(accountFile(), account);
                server.execute(() -> fail(src, "Setup failed: " + e.getMessage()
                        + (forgot ? ". The saved SpacetimeDB login was refused and is forgotten: /exile sim setup signs in again." : "")));
            }
        });
    }

    private static Path accountFile() {
        return FMLPaths.GAMEDIR.get().resolve(ACCOUNT_FILE);
    }

    /** The server's key, made once into its key file (owner-only where the file system allows). */
    private static String key() throws IOException {
        String k = SimSetup.key();
        if (!k.isEmpty()) return k;
        byte[] b = new byte[24];
        new SecureRandom().nextBytes(b);
        k = HexFormat.of().formatHex(b);
        SpacetimeLogin.writeOwnerOnly(FMLPaths.GAMEDIR.get().resolve(SimSetup.KEY_FILE), k + "\n");
        return k;
    }

    private static byte[] module() {
        try (InputStream in = SimCommand.class.getResourceAsStream(MODULE)) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }

    private static String whole(Object n) {
        return n instanceof Number num ? Long.toString(num.longValue()) : String.valueOf(n);
    }

    private static void say(CommandSourceStack src, String text) {
        src.sendSuccess(() -> Component.literal(text), false);
    }

    private static void fail(CommandSourceStack src, String text) {
        src.sendFailure(Component.literal(text));
    }
}
