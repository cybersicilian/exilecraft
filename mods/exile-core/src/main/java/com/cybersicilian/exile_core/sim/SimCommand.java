package com.cybersicilian.exile_core.sim;

import com.cybersicilian.exile.rules.sim.SpacetimeLink;
import com.cybersicilian.exile.rules.sim.SpacetimeLogin;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.brigadier.CommandDispatcher;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLPaths;

/**
 * {@code /exile sim}: this server's link to its world database (docs/spacetime.md). {@code /exile sim setup} does what
 * {@code libs/exile-sim/new-server.sh} does, from inside the game: publishes the module Exile Core's jar carries to the
 * server's {@code exile-<uuid>} on Maincloud (made on the first run, updated in place after) as the SpacetimeDB account
 * this machine is logged in as ({@link SpacetimeLogin}); sets the database's gate with the server's key, made once into
 * {@code exile-sim.key}; names the database in {@code config/exile_core-sim.toml}; and links the running server at once.
 * For operators, the server console and the singleplayer host.
 */
final class SimCommand {
    static final String MAINCLOUD = "https://maincloud.spacetimedb.com";
    /** Put in the jar by Exile Core's build (simModuleResource). */
    static final String MODULE = "/exile_core/sim/exile_sim_module.wasm";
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
                .then(Commands.literal("setup").executes(ctx -> setup(ctx.getSource())))));
    }

    private static boolean admin(CommandSourceStack src) {
        if (src.hasPermission(4)) return true;
        ServerPlayer p = src.getPlayer();
        return p != null && src.getServer().isSingleplayerOwner(p.getGameProfile());
    }

    private static int status(CommandSourceStack src) {
        Optional<SimSetup.Target> at = SimSetup.target();
        if (at.isEmpty()) {
            say(src, "Simulation: off. /exile sim setup gives this server its own database.");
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
        Optional<String> account = SpacetimeLogin.token();
        if (account.isEmpty()) {
            fail(src, "This machine has no SpacetimeDB login: run spacetime login here once, or set "
                    + SpacetimeLogin.ENV + " for the server.");
            return 0;
        }
        byte[] wasm = module();
        if (wasm == null) {
            fail(src, "This Exile Core was built without the simulation module (no rustup cargo when it was built).");
            return 0;
        }
        SimSetup.Target t = SimSetup.target().filter(x -> x.database().startsWith("exile-"))
                .orElseGet(() -> new SimSetup.Target(MAINCLOUD, "exile-" + UUID.randomUUID()));
        say(src, "Publishing " + t.database() + "...");
        MinecraftServer server = src.getServer();
        WORK.execute(() -> {
            try {
                SpacetimeLink.publish(t.url(), t.database(), wasm, account.get());
                String key = key();
                SpacetimeLink l = new SpacetimeLink(t.url(), t.database(), account.get());
                String refused;
                try {
                    refused = l.call("set_gate", List.of(key)).refusal();
                } finally {
                    l.close();
                }
                if (!refused.isEmpty()) throw new IOException("the gate refused the key: " + refused);
                server.execute(() -> {
                    SimSetup.configure(server, t);
                    say(src, "Linked to " + t.database() + ". Its towns go up within half a minute; /exile sim lists them.");
                });
            } catch (IOException | RuntimeException e) {
                ExileCore.LOGGER.warn("/exile sim setup: {}", e.toString());
                server.execute(() -> fail(src, "Setup failed: " + e.getMessage()));
            }
        });
        return 1;
    }

    /** The server's key, made once into its key file (owner-only where the file system allows). */
    private static String key() throws IOException {
        String k = SimSetup.key();
        if (!k.isEmpty()) return k;
        byte[] b = new byte[24];
        new SecureRandom().nextBytes(b);
        k = HexFormat.of().formatHex(b);
        Path f = FMLPaths.GAMEDIR.get().resolve(SimSetup.KEY_FILE);
        try {
            Files.createFile(f, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        } catch (UnsupportedOperationException e) {
            Files.createFile(f);
        }
        Files.writeString(f, k + "\n");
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
