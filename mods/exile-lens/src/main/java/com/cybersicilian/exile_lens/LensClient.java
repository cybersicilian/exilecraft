package com.cybersicilian.exile_lens;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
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

/**
 * Runs camera tours. A tour is JSON in the tours folder (system property exile.lens.tours):
 * setup commands, then stops; each stop runs its commands, waits for chunks to load and render, and takes a
 * screenshot with the HUD hidden. A "survey" block expands into stops on rings around (0, 0).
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
    private int waitTicks;
    private int defaultWait = 200;
    private int shotIndex;

    record Stop(String name, List<String> commands, int waitTicks) {}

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
            if (!autoWorldRequested && mc.screen instanceof TitleScreen) {
                autoWorldRequested = true;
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
        if (current != null) {
            shoot(current.name());
            current = null;
        }
        if (stops.isEmpty()) {
            finish(mc);
            return;
        }
        current = stops.poll();
        for (String c : current.commands()) {
            send(mc, c);
        }
        waitTicks = current.waitTicks() > 0 ? current.waitTicks() : defaultWait;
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
        if (tour.has("render_distance")) {
            mc.options.renderDistance().set(tour.get("render_distance").getAsInt());
        }
        List<String> setup = strings(tour.getAsJsonArray("setup"));
        stops.add(new Stop(null, setup, 40));
        if (tour.has("stops")) {
            for (JsonElement e : tour.getAsJsonArray("stops")) {
                JsonObject s = e.getAsJsonObject();
                stops.add(new Stop(s.get("name").getAsString(), strings(s.getAsJsonArray("commands")),
                        s.has("wait_ticks") ? s.get("wait_ticks").getAsInt() : 0));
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
                stops.add(new Stop("survey-r" + radius + "-" + i, List.of(
                        "spreadplayers " + x + " " + z + " 0 48 false @s",
                        "tp @s ~ ~" + lift + " ~ " + yaw + " " + pitch), 0));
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
        report.add(String.format("%s\t%d %d %d\t%s", file, mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(), biome));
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
        mc.player.connection.sendCommand(c);
    }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        if (a != null) {
            a.forEach(e -> out.add(e.getAsString()));
        }
        return out;
    }
}
