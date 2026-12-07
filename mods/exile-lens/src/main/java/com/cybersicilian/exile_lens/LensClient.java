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
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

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
 * A tour may set "hud": true to keep the HUD; a stop may set "settle": false to shoot right after its last wait.
 * "@key <mapping name>" presses a key binding; "@close" closes any open screen.
 *
 * Tours run in spectator mode (set it in setup) so the camera never falls or stands in grass. A command
 * "@biome <id>" flies to the nearest biome of that id; "@recipes kind|recipe <id>", "@recipes catalogue [words]" and
 * "@recipes plan" open the Ledger's recipe pages (LensRecipes) and "@close" closes them. A stop may give "phases" instead of "commands". "@use" right-clicks the block or
 * entity under the crosshair (else the nearest entity), "@use <dx> <dy> <dz>" right-clicks a block near the player,
 * "@cursor <x> <y>" moves the mouse, "@key <name>" presses a key binding by its mapping name (key.exile_core.ledger)
 * or else that key in the open screen (tab, period), and "@drag <x1> <y1> <x2> <y2>" drags the left button across
 * it, for shooting screens. "@perf <label> <seconds>" measures frame times (LensPerf). "@data <attachment> <SNBT>"
 * merges into one of the player's data attachments (LensData). "@record <name> [fps]" films the game to
 * recordings/<name>.mp4 until "@record stop" or the tour's end (LensRecorder); "@hud on|off" shows or hides the HUD;
 * "@mark <label>" notes the video time; "@track <entity type> [height]" keeps the view on an entity, "@cam x y z
 * [x2 y2 z2 seconds]" films from a standing camera ("@cam orbit" and "@cam shoulder" from one that moves with the
 * fight) and "@useitem" uses the held item (LensCamera).
 *
 * In game: /lens tour <name>. Unattended: -Dexile.lens.autotour=<name> makes a fresh world from the title screen,
 * runs the tour, writes screenshots/lens-<name>.txt (one line per shot: file, position, biome) and quits.
 * -Dexile.lens.titleshot=<ticks> first holds the title screen that many ticks and saves screenshots/lens-title.png,
 * for checking the FancyMenu title layout (pack/config/fancymenu).
 */
final class LensClient {
    private final String autoTour = LensWorld.setting("exile.lens.autotour", "EXILE_LENS_TOUR", "");
    private final Path toursDir = Path.of(System.getProperty("exile.lens.tours", "tours"));
    private boolean autoWorldRequested;
    private boolean autoTourStarted;
    private final int titleShotTicks = Integer.getInteger("exile.lens.titleshot", 0);
    private int titleTicks;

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

    /**
     * A stop: its phases run in order, then a screenshot named after it (no name = no shot). {@code settle} false
     * shoots as soon as the last wait ends instead of waiting for the terrain to hold still (for short-lived
     * effects such as a cue that is gone in two seconds).
     */
    record Stop(String name, List<Phase> phases, boolean settle) {
        Stop(String name, List<Phase> phases) { this(name, phases, true); }

        static Stop of(String name, List<String> commands, int waitTicks) {
            return of(name, commands, waitTicks, true);
        }

        static Stop of(String name, List<String> commands, int waitTicks, boolean settle) {
            return new Stop(name, List.of(new Phase(commands, waitTicks)), settle);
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
        if (!autoWorldRequested && titleTicks < titleShotTicks) {
            if (mc.screen instanceof AccessibilityOnboardingScreen) {
                mc.options.onboardAccessibility = false;
                mc.options.save();
                mc.setScreen(new TitleScreen());
                return;
            }
            if (mc.screen instanceof TitleScreen) {
                if (++titleTicks == titleShotTicks) {
                    Screenshot.grab(mc.gameDirectory, "lens-title.png", mc.getMainRenderTarget(),
                            msg -> ExileLens.LOGGER.info("Exile Lens: {}", msg.getString()));
                }
                return;
            }
        }
        if (!autoTour.isEmpty()) {
            // A fresh run dir opens the accessibility onboarding screen before the title screen.
            if (!autoWorldRequested && (mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen)) {
                autoWorldRequested = true;
                mc.options.onboardAccessibility = false;
                // An unattended run's window is rarely in front; pausing on lost focus would freeze the world mid-tour.
                mc.options.pauseOnLostFocus = false;
                mc.options.save();
                LensWorld.create(mc, autoTour);
                return;
            }
            if (autoWorldRequested && !autoTourStarted && mc.player != null && mc.level != null) {
                if (mc.screen != null && !(mc.screen instanceof PauseScreen)) {
                    ExileLens.LOGGER.info("Exile Lens: closing {} before the tour", mc.screen.getClass().getName());
                    mc.setScreen(null);
                }
                if (mc.screen == null) {
                    autoTourStarted = true;
                    start(autoTour);
                    waitTicks = 400; // the first chunks around spawn take longest
                }
            }
        }
        if (tourName == null || mc.player == null) {
            return;
        }
        // Another window taking focus pauses a client (and freezes the tour behind the game menu): a tour never pauses.
        if (mc.screen instanceof PauseScreen) {
            mc.setScreen(null);
        }
        if (LensPerf.busy() || seeking) return; // a @biome search holds the tour until it lands (#71)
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
            if (current.name() != null && current.settle() && !settled(mc)) {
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

    /**
     * An unattended run lets no other mod's screen open on its own between joining the world and the tour's first stop:
     * a join notice (First Aid's knockdown rules, #1259) would hold the tour, which starts on an empty screen. Cancelled
     * at opening rather than closed, since First Aid queues a notice that closes unconfirmed to open again. Only while a
     * tour is pending or running: a tour that failed to load (or finished) must not keep the player out of every
     * modded screen, Video Settings included, for the rest of the session.
     */
    @SubscribeEvent
    public void onScreenOpening(ScreenEvent.Opening event) {
        Minecraft mc = Minecraft.getInstance();
        boolean tourPending = autoWorldRequested && (!autoTourStarted || tourName != null);
        if (tourPending && mc.player != null && current == null && phase == 0
                && !event.getNewScreen().getClass().getName().startsWith("net.minecraft.")) {
            ExileLens.LOGGER.info("Exile Lens: kept {} from opening before the tour", event.getNewScreen().getClass().getName());
            event.setCanceled(true);
        }
    }

    private boolean pausedOnLostFocus = true;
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
                String stopName = s.has("name") ? s.get("name").getAsString() : null;
                List<Phase> phases;
                if (s.has("phases")) {
                    phases = new ArrayList<>();
                    for (JsonElement pe : s.getAsJsonArray("phases")) {
                        JsonObject po = pe.getAsJsonObject();
                        phases.add(new Phase(strings(po.getAsJsonArray("commands")),
                                po.has("wait_ticks") ? po.get("wait_ticks").getAsInt() : 0));
                    }
                } else {
                    phases = List.of(new Phase(strings(s.getAsJsonArray("commands")),
                            s.has("wait_ticks") ? s.get("wait_ticks").getAsInt() : 0));
                }
                stops.add(new Stop(stopName, phases, !s.has("settle") || s.get("settle").getAsBoolean()));
            }
        }
        if (tour.has("survey")) {
            addSurvey(tour.getAsJsonObject("survey"));
        }
        // "hud": true keeps the HUD and in-world overlays (cues hide with the HUD) in the shots.
        mc.options.hideGui = !(tour.has("hud") && tour.get("hud").getAsBoolean());
        pausedOnLostFocus = mc.options.pauseOnLostFocus;
        mc.options.pauseOnLostFocus = false;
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
                        new Phase(List.of("@ground " + lift + " " + yaw + " " + pitch), 0)), true));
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
        ExileLens.LOGGER.info("Exile Lens: grabbing {} at game time {}", file, mc.level.getGameTime());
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
        LensRecorder.stop();
        LensCamera.track(mc, "off");
        LensCamera.release(mc);
        tourName = null;
        mc.options.hideGui = false;
        mc.options.pauseOnLostFocus = pausedOnLostFocus;
        if (!autoTour.isEmpty()) {
            // Give the last screenshot's writer thread a moment, then quit so an unattended run ends.
            Util.backgroundExecutor().execute(() -> {
                try {
                    Thread.sleep(3000);
                    LensRecorder.awaitFinished(); // ffmpeg finishes the last video first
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
        if (c.startsWith("@key ")) {
            // "@key <mapping>": press a key binding by its name (key.exile_core.ledger), as if its key were hit.
            // Anything else is a key in the open screen, named as in key.keyboard.* (tab, period, escape).
            String name = c.substring("@key ".length()).trim();
            boolean binding = false;
            for (net.minecraft.client.KeyMapping k : mc.options.keyMappings) {
                if (k.getName().equals(name)) {
                    net.minecraft.client.KeyMapping.click(k.getKey());
                    binding = true;
                }
            }
            if (!binding) key(mc, name);
            return;
        }
        if (c.startsWith("@record")) {
            LensRecorder.command(mc, c.substring("@record".length()));
            return;
        }
        if (c.startsWith("@mark ")) {
            LensRecorder.mark(c.substring("@mark ".length()));
            return;
        }
        if (c.startsWith("@track")) {
            LensCamera.track(mc, c.substring("@track".length()));
            return;
        }
        if (c.startsWith("@cam")) {
            LensCamera.cam(mc, c.substring("@cam".length()));
            return;
        }
        if (c.equals("@useitem")) {
            LensCamera.useItem(mc);
            return;
        }
        if (c.startsWith("@hud ")) {
            mc.options.hideGui = !c.substring("@hud ".length()).trim().equals("on");
            return;
        }
        if (c.startsWith("@data ")) {
            LensData.merge(mc, c.substring("@data ".length()).trim());
            return;
        }
        if (c.startsWith("@perf ")) {
            LensPerf.start(c.substring("@perf ".length()));
            return;
        }
        if (c.startsWith("@close")) {
            mc.setScreen(null);
            return;
        }
        if (c.startsWith("@biome ")) {
            gotoBiome(mc, c.substring("@biome ".length()).trim());
            return;
        }
        if (c.equals("@use")) {
            use(mc);
            return;
        }
        if (c.startsWith("@drag ")) {
            String[] a = c.substring("@drag ".length()).trim().split("\\s+");
            drag(mc, Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]));
            return;
        }
        if (c.startsWith("@cursor ")) {
            String[] a = c.substring("@cursor ".length()).trim().split("\\s+");
            cursor(mc, Double.parseDouble(a[0]), Double.parseDouble(a[1]));
            return;
        }
        if (c.startsWith("@recipes ")) {
            // a page of the Ledger's recipes instead of a view (LensRecipes)
            String[] a = c.substring("@recipes ".length()).trim().split("\\s+", 2);
            if (ModList.get().isLoaded("exile_core")) LensRecipes.open(a[0], a.length > 1 ? a[1] : "");
            else ExileLens.LOGGER.warn("Exile Lens: can't run '{}' without Exile Core", c);
            return;
        }
        if (c.startsWith("@use ")) {
            use(mc, c.substring("@use ".length()).trim().split("\\s+"));
            return;
        }
        mc.player.connection.sendCommand(c);
    }

    /**
     * "@use <dx> <dy> <dz>": use (right-click) the block that far from the player's feet with the main hand, as the
     * player would, so a tour can open doors, gates and hatches. The player must be within reach of it.
     */
    private static void use(Minecraft mc, String[] a) {
        if (mc.gameMode == null || mc.player == null || a.length < 3) {
            return;
        }
        BlockPos pos = mc.player.blockPosition().offset(Integer.parseInt(a[0]), Integer.parseInt(a[1]),
                Integer.parseInt(a[2]));
        mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                        net.minecraft.core.Direction.UP, pos, false));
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
     * "@use": right-click what the crosshair is on, as the player would: a block (a command post, a chest) or an
     * entity; with neither, the nearest entity within 6 blocks (a villager's trades, a horse's inventory). Needs
     * creative or survival, not spectator.
     */
    private static void use(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) {
            return;
        }
        if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult block
                && block.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, block);
            return;
        }
        net.minecraft.world.entity.Entity target = null;
        if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit) {
            target = hit.getEntity();
        } else {
            double best = Double.MAX_VALUE;
            for (net.minecraft.world.entity.Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(6))) {
                double d = e.distanceToSqr(mc.player);
                if (d < best) {
                    best = d;
                    target = e;
                }
            }
        }
        if (target == null) {
            ExileLens.LOGGER.warn("Exile Lens: @use found nothing within 6 blocks");
            return;
        }
        mc.gameMode.interact(mc.player, target, net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    /** "@key <name>": press and release a key in the open screen; names as in key.keyboard.* (tab, period, h). */
    private static void key(Minecraft mc, String name) {
        if (mc.screen == null) {
            ExileLens.LOGGER.warn("Exile Lens: @key {} with no screen open", name);
            return;
        }
        int code = com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard." + name).getValue();
        var screen = mc.screen; // the press may close it (escape)
        if (!ClientHooks.onScreenKeyPressedPre(screen, code, 0, 0)) screen.keyPressed(code, 0, 0);   // keys mods answer over any screen
        screen.keyReleased(code, 0, 0);
    }

    /** "@drag <x1> <y1> <x2> <y2>": a left-button drag across the open screen, in @cursor's GUI coordinates. */
    private static void drag(Minecraft mc, double x1, double y1, double x2, double y2) {
        if (mc.screen == null) {
            return;
        }
        double[] o = origin(mc);
        double ax = o[0] + x1, ay = o[1] + y1, bx = o[0] + x2, by = o[1] + y2;
        mc.screen.mouseClicked(ax, ay, 0);
        mc.screen.mouseDragged(bx, by, 0, bx - ax, by - ay);
        mc.screen.mouseReleased(bx, by, 0);
    }

    /** @cursor's origin: the open container window's top-left corner, else the screen's centre. */
    private static double[] origin(Minecraft mc) {
        var window = mc.getWindow();
        if (mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s) {
            return new double[] {s.getGuiLeft(), s.getGuiTop()};
        }
        return new double[] {window.getGuiScaledWidth() / 2.0, window.getGuiScaledHeight() / 2.0};
    }

    /**
     * "@cursor <x> <y>": move the mouse to GUI pixels from the open container window's top-left corner (or from
     * the screen's centre when none is open), so a shot catches hover states and tooltips.
     */
    private static void cursor(Minecraft mc, double x, double y) {
        var window = mc.getWindow();
        double[] o = origin(mc);
        // GLFW cursor positions are window coordinates, which are not framebuffer pixels on a Retina screen.
        double px = (o[0] + x) * window.getScreenWidth() / window.getGuiScaledWidth();
        double py = (o[1] + y) * window.getScreenHeight() / window.getGuiScaledHeight();
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(window.getWindow(), px, py);
        // An unfocused window gets no cursor callback, so hand the move to the mouse handler directly (dev names).
        try {
            var onMove = net.minecraft.client.MouseHandler.class.getDeclaredMethod("onMove", long.class, double.class, double.class);
            onMove.setAccessible(true);
            onMove.invoke(mc.mouseHandler, window.getWindow(), px, py);
        } catch (ReflectiveOperationException e) {
            ExileLens.LOGGER.warn("Exile Lens: @cursor couldn't reach MouseHandler.onMove: {}", e.toString());
        }
    }

    /** A @biome search is running on the server; the tour's countdown waits for it (a far biome takes a minute). */
    private static volatile boolean seeking;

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
        seeking = true;
        server.execute(() -> {
            try {
                seek(server, uuid, biome, id);
            } finally {
                seeking = false;
            }
        });
    }

    private static void seek(IntegratedServer server, UUID uuid, ResourceLocation biome, String id) {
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
    }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        if (a != null) {
            a.forEach(e -> out.add(e.getAsString()));
        }
        return out;
    }
}
