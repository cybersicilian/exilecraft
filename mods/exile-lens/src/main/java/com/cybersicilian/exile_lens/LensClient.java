package com.cybersicilian.exile_lens;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.datafixers.util.Pair;
import net.minecraft.Util;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * Runs camera tours. A tour is JSON in the tours folder (system property exile.lens.tours):
 * setup commands, then stops; each stop runs its commands, waits for chunks to load and render, and takes a
 * screenshot with the HUD hidden. A "survey" block expands into stops on rings around (0, 0).
 *
 * Tours run in spectator mode (set it in setup) so the camera never falls or stands in grass. A command
 * "@biome <id>" flies to the nearest biome of that id. A stop may give "phases" instead of "commands".
 *
 * In game: /lens tour <name>. Unattended: -Dexile.lens.autotour=<name> makes a fresh world from the title screen,
 * runs the tour, writes screenshots/lens-<name>.txt (one line per shot: file, position, biome) and quits.
 */
final class LensClient {
    private final String autoTour = System.getProperty("exile.lens.autotour", "");
    private final Path toursDir = Path.of(System.getProperty("exile.lens.tours", "tours"));
    private boolean autoWorldRequested;
    private boolean autoTourStarted;

    private String tourName;
    private final Deque<Stop> stops = new ArrayDeque<>();
    private final List<String> report = new ArrayList<>();
    private Stop current;
    private int phase;
    private int waitTicks;
    private int defaultWait = 200;
    private int shotIndex;

    /** One step of a stop: commands, then a wait (0 = the tour's default). */
    record Phase(List<String> commands, int waitTicks) {}

    /** A stop: its phases run in order, then a screenshot named after it (no name = no shot). */
    record Stop(String name, List<Phase> phases) {
        static Stop of(String name, List<String> commands, int waitTicks) {
            return new Stop(name, List.of(new Phase(commands, waitTicks)));
        }
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("lens")
                .then(Commands.literal("tour").then(Commands.argument("name", StringArgumentType.word())
                        .executes(ctx -> {
                            start(StringArgumentType.getString(ctx, "name"));
                            return 1;
                        })))
                .then(Commands.literal("shot").executes(ctx -> {
                    shoot("manual");
                    return 1;
                })));
    }

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!autoTour.isEmpty()) {
            // A fresh run dir opens the accessibility onboarding screen before the title screen.
            if (!autoWorldRequested && (mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen)) {
                autoWorldRequested = true;
                mc.options.onboardAccessibility = false;
                mc.options.save();
                createWorld(mc);
                return;
            }
            if (autoWorldRequested && !autoTourStarted && mc.player != null && mc.level != null && mc.screen == null) {
                autoTourStarted = true;
                start(autoTour);
                waitTicks = 400; // the first chunks around spawn take longest
            }
        }
        if (tourName == null || mc.player == null) {
            return;
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        if (current != null && phase < current.phases().size()) {
            runPhase(mc);
            return;
        }
        if (current != null) {
            // Don't shoot a half-built horizon: wait until the rendered section count holds still for 2 seconds
            // (fresh terrain on the full stack can take far longer than a fixed wait), up to a minute.
            if (current.name() != null && !settled(mc)) {
                return;
            }
            shoot(current.name());
            current = null;
        }
        if (stops.isEmpty()) {
            finish(mc);
            return;
        }
        current = stops.poll();
        phase = 0;
        runPhase(mc);
    }

    private int lastSections = -1;
    private int stableTicks;
    private int settleTicks;

    private boolean settled(Minecraft mc) {
        int sections = mc.levelRenderer.countRenderedSections();
        stableTicks = sections == lastSections && sections > 0 ? stableTicks + 1 : 0;
        lastSections = sections;
        if (stableTicks >= 40 || ++settleTicks >= 1200) {
            if (settleTicks >= 1200) {
                ExileLens.LOGGER.warn("Exile Lens: {} never settled ({} sections), shooting anyway", current.name(), sections);
            }
            lastSections = -1;
            stableTicks = 0;
            settleTicks = 0;
            return true;
        }
        return false;
    }

    private void runPhase(Minecraft mc) {
        Phase p = current.phases().get(phase++);
        for (String c : p.commands()) {
            send(mc, c);
        }
        waitTicks = p.waitTicks() > 0 ? p.waitTicks() : defaultWait;
    }

    private void createWorld(Minecraft mc) {
        long seed = Long.parseLong(System.getProperty("exile.lens.seed", "2027"));
        String name = "lens-" + autoTour + "-" + seed + "-" + System.currentTimeMillis() / 1000;
        ExileLens.LOGGER.info("Exile Lens: creating world {} (seed {})", name, seed);
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        WorldOptions options = new WorldOptions(seed, true, false);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, options, WorldPresets::createNormalWorldDimensions, mc.screen);
    }

    private void start(String name) {
        Minecraft mc = Minecraft.getInstance();
        JsonObject tour;
        try {
            tour = JsonParser.parseString(Files.readString(toursDir.resolve(name + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            ExileLens.LOGGER.error("Exile Lens: can't read tour {} in {}", name, toursDir, e);
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.literal("Exile Lens: no tour " + name + " in " + toursDir), false);
            }
            return;
        }
        tourName = name;
        stops.clear();
        report.clear();
        shotIndex = 0;
        defaultWait = tour.has("wait_ticks") ? tour.get("wait_ticks").getAsInt() : 200;
        // Clouds hide the land from any height worth shooting from, so tours turn them off unless asked.
        mc.options.cloudStatus().set(tour.has("clouds") && tour.get("clouds").getAsBoolean() ? CloudStatus.FANCY : CloudStatus.OFF);
        if (tour.has("render_distance")) {
            int rd = tour.get("render_distance").getAsInt();
            mc.options.renderDistance().set(rd);
            mc.options.simulationDistance().set(Math.min(rd, 32));
            // The slider clamps to what the JVM's memory allows, and the integrated server only picks up a new
            // view distance when told, so set the server's directly (otherwise the far terrain is a cut-off square).
            IntegratedServer server = mc.getSingleplayerServer();
            if (server != null) {
                server.execute(() -> {
                    server.getPlayerList().setViewDistance(rd);
                    server.getPlayerList().setSimulationDistance(Math.min(rd, 32));
                });
            }
            ExileLens.LOGGER.info("Exile Lens: render distance {} (asked {})", mc.options.getEffectiveRenderDistance(), rd);
        }
        List<String> setup = strings(tour.getAsJsonArray("setup"));
        stops.add(Stop.of(null, setup, 40));
        if (tour.has("stops")) {
            for (JsonElement e : tour.getAsJsonArray("stops")) {
                JsonObject s = e.getAsJsonObject();
                String stopName = s.get("name").getAsString();
                if (s.has("phases")) {
                    List<Phase> phases = new ArrayList<>();
                    for (JsonElement pe : s.getAsJsonArray("phases")) {
                        JsonObject po = pe.getAsJsonObject();
                        phases.add(new Phase(strings(po.getAsJsonArray("commands")),
                                po.has("wait_ticks") ? po.get("wait_ticks").getAsInt() : 0));
                    }
                    stops.add(new Stop(stopName, phases));
                } else {
                    stops.add(Stop.of(stopName, strings(s.getAsJsonArray("commands")),
                            s.has("wait_ticks") ? s.get("wait_ticks").getAsInt() : 0));
                }
            }
        }
        if (tour.has("survey")) {
            addSurvey(tour.getAsJsonObject("survey"));
        }
        mc.options.hideGui = true;
        mc.player.getAbilities().flying = true;
        mc.player.onUpdateAbilities();
        ExileLens.LOGGER.info("Exile Lens: tour {} with {} stops", name, stops.size() - 1);
    }

    /** Rings of survey points around (0, 0): spread onto the surface there, then lift the camera and look out. */
    private void addSurvey(JsonObject s) {
        int perRing = s.has("per_ring") ? s.get("per_ring").getAsInt() : 6;
        int lift = s.has("height_above") ? s.get("height_above").getAsInt() : 30;
        int pitch = s.has("pitch") ? s.get("pitch").getAsInt() : 20;
        int ring = 0;
        for (JsonElement r : s.getAsJsonArray("radii")) {
            int radius = r.getAsInt();
            for (int i = 0; i < perRing; i++) {
                double a = 2 * Math.PI * (i + 0.5 * (ring % 2)) / perRing;
                int x = (int) Math.round(radius * Math.cos(a));
                int z = (int) Math.round(radius * Math.sin(a));
                int yaw = Math.floorMod((int) Math.toDegrees(a) + 90 * i, 360) - 180;
                // Fly there high first so the chunks generate, then drop onto the surface, then lift the camera.
                // (Spreading straight into ungenerated chunks silently failed and left the camera where it was.)
                stops.add(new Stop("survey-r" + radius + "-" + i, List.of(
                        new Phase(List.of("tp @s " + x + " 250 " + z), 160),
                        new Phase(List.of("@ground " + lift + " " + yaw + " " + pitch), 0))));
            }
            ring++;
        }
    }

    private void shoot(String stopName) {
        Minecraft mc = Minecraft.getInstance();
        if (stopName == null || mc.player == null || mc.level == null) {
            return;
        }
        String file = "lens-" + (tourName == null ? "manual" : tourName) + "-" + String.format("%02d", shotIndex++) + "-" + stopName + ".png";
        Screenshot.grab(mc.gameDirectory, file, mc.getMainRenderTarget(), msg -> ExileLens.LOGGER.info("Exile Lens: {}", msg.getString()));
        String biome = mc.level.getBiome(mc.player.blockPosition()).unwrapKey().map(k -> k.location().toString()).orElse("?");
        report.add(String.format("%s\t%d %d %d\t%s\trd %d", file, mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(), biome,
                mc.options.getEffectiveRenderDistance()));
    }

    private void finish(Minecraft mc) {
        Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve("lens-" + tourName + ".txt");
        try {
            Files.createDirectories(out.getParent());
            Files.write(out, report, StandardCharsets.UTF_8);
        } catch (IOException e) {
            ExileLens.LOGGER.error("Exile Lens: can't write {}", out, e);
        }
        ExileLens.LOGGER.info("Exile Lens: tour {} done, {} shots, report {}", tourName, report.size(), out);
        tourName = null;
        mc.options.hideGui = false;
        if (!autoTour.isEmpty()) {
            // Give the last screenshot's writer thread a moment, then quit so an unattended run ends.
            Util.backgroundExecutor().execute(() -> {
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                mc.execute(mc::stop);
            });
        }
    }

    private static void send(Minecraft mc, String command) {
        String c = command.startsWith("/") ? command.substring(1) : command;
        if (c.startsWith("@ground ")) {
            String[] a = c.substring("@ground ".length()).trim().split("\\s+");
            toGround(mc, Integer.parseInt(a[0]), Float.parseFloat(a[1]), Float.parseFloat(a[2]));
            return;
        }
        if (c.startsWith("@biome ")) {
            gotoBiome(mc, c.substring("@biome ".length()).trim());
            return;
        }
        mc.player.connection.sendCommand(c);
    }

    /**
     * "@ground <lift> <yaw> <pitch>": put the camera lift blocks above the highest block (water counts) where it
     * stands. Unlike spreadplayers it works over oceans, which spreadplayers refuses.
     */
    private static void toGround(Minecraft mc, int lift, float yaw, float pitch) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            return;
        }
        UUID uuid = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(uuid);
            if (p == null) {
                return;
            }
            ServerLevel level = p.serverLevel();
            int x = p.getBlockX();
            int z = p.getBlockZ();
            int y = level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
            p.teleportTo(level, x + 0.5, y + lift, z + 0.5, yaw, pitch);
        });
    }

    /**
     * "@biome <id>": fly to the nearest such biome, high up so its chunks generate. Vanilla /locate can't feed a
     * teleport, so this asks the integrated server directly (single player only).
     */
    private static void gotoBiome(Minecraft mc, String id) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            ExileLens.LOGGER.warn("Exile Lens: @biome needs a single player world");
            return;
        }
        UUID uuid = mc.player.getUUID();
        ResourceLocation biome = ResourceLocation.parse(id);
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(uuid);
            if (p == null) {
                return;
            }
            ServerLevel level = p.serverLevel();
            Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(h -> h.is(biome), p.blockPosition(), 6400, 32, 64);
            if (found == null) {
                ExileLens.LOGGER.warn("Exile Lens: no {} within 6400 blocks", id);
                return;
            }
            BlockPos pos = found.getFirst();
            ExileLens.LOGGER.info("Exile Lens: {} at {} {}", id, pos.getX(), pos.getZ());
            p.teleportTo(level, pos.getX() + 0.5, 250, pos.getZ() + 0.5, p.getYRot(), p.getXRot());
        });
    }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        if (a != null) {
            a.forEach(e -> out.add(e.getAsString()));
        }
        return out;
    }
}
