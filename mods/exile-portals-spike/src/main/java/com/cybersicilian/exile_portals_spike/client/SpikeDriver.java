package com.cybersicilian.exile_portals_spike.client;

import com.cybersicilian.exile_portals_spike.ExilePortalsSpike;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * The scripted test (-Dexile.spike.auto=true): makes a world, opens the window, shoots it on and off, measures frame
 * time with it on and off, applies a far-side delta, crosses with and without the loading screen, then does it all
 * again with Iris's shader pack on, writes run/spike/results.txt and quits. -Dexile.spike.steps picks parts:
 * sodium, iris, cross (default all).
 */
public final class SpikeDriver {
    private static final boolean AUTO = Boolean.getBoolean("exile.spike.auto");
    private static final String STEPS = System.getProperty("exile.spike.steps", "all");
    private record Step(String name, int delay, Runnable run, BooleanSupplier until) {}

    private static final Deque<Step> steps = new ArrayDeque<>();
    private static final List<String> results = new ArrayList<>();
    private static boolean worldRequested, started;
    private static Step current;
    private static int wait, untilTicks;
    // perf
    private static String perfLabel;
    private static long perfUntil, lastFrame;
    private static long[] frames = new long[8192];
    private static int count;
    private static final Set<Integer> CROSS_SHOTS = Set.of(1, 2, 3, 5, 8, 12, 20, 30, 45);
    private static String crossTag;

    private SpikeDriver() {}

    static void tick() {
        if (!AUTO) return;
        Minecraft mc = Minecraft.getInstance();
        if (!worldRequested && (mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen)) {
            worldRequested = true;
            mc.options.onboardAccessibility = false;
            mc.options.pauseOnLostFocus = false;
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            mc.options.renderDistance().set(12);
            mc.options.save();
            MacAwake.hold();
            String name = "portalspike-" + System.currentTimeMillis() / 1000;
            mc.createWorldOpenFlows().createFreshLevel(name, new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    true, new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(1571L, true, false),
                    WorldPresets::createNormalWorldDimensions, mc.screen);
            return;
        }
        if (worldRequested && !started && mc.player != null && mc.screen == null) {
            started = true;
            mc.options.hideGui = true;
            plan();
        }
        if (!started) return;
        if (mc.screen instanceof PauseScreen) mc.setScreen(null);
        if (perfLabel != null) return;
        if (current != null && current.until() != null && !current.until().getAsBoolean() && untilTicks++ < 1200) return;
        if (wait > 0) {
            wait--;
            return;
        }
        current = steps.poll();
        untilTicks = 0;
        if (current == null) {
            finish(mc);
            return;
        }
        ExilePortalsSpike.LOG.info("portalspike: step {}", current.name());
        current.run().run();
        wait = current.delay();
    }

    private static void add(String name, int wait, Runnable run) { steps.add(new Step(name, wait, run, null)); }

    private static void until(String name, BooleanSupplier until) { steps.add(new Step(name, 0, () -> {}, until)); }

    private static void cmd(String c) { Minecraft.getInstance().player.connection.sendCommand(c); }

    private static void plan() {
        add("setup", 100, () -> {
            cmd("gamerule doDaylightCycle false");
            cmd("gamerule doWeatherCycle false");
            cmd("time set 6000");
            cmd("weather clear");
        });
        add("open", 200, () -> cmd("portalspike open"));
        until("mesh", () -> FarBoxes.currentMesh() != null);
        // Parts: sodium (views and perf), cross (Sodium crossings), iris (views and perf), iriscross (Iris crossings).
        Set<String> parts = STEPS.equals("all") ? Set.of("sodium", "cross", "iris", "iriscross") : Set.of(STEPS.split(","));
        if (parts.contains("sodium")) views("sodium");
        if (parts.contains("cross")) crossings("sodium");
        if (SpikeClient.irisLoaded() && (parts.contains("iris") || parts.contains("iriscross"))) {
            add("shaders on", 400, () -> SpikeClient.setShaders(true));
            add("shaders state", 20, () -> {
                results.add("shaders on: " + SpikeClient.shadersOn() + "; mesh before remesh: " + FarBoxes.mesh.format);
                FarBoxes.remesh();
            });
            add("remeshed", 20, () -> results.add("iris mesh format: " + FarBoxes.mesh.format));
            if (parts.contains("iris")) views("iris");
            if (parts.contains("iriscross")) crossings("iris");
        }
    }

    private static void views(String tag) {
        String angle = "tp @s 2.5 201 0.5 90 52", top = "tp @s 0.5 205 0.5 0 90";
        add(tag + " angle", 160, () -> { cmd(angle); fly(); });
        for (WindowRenderer.Mode m : WindowRenderer.Mode.values()) shot(tag + "-angle-" + m, m);
        add(tag + " top", 160, () -> { cmd(top); fly(); });
        for (WindowRenderer.Mode m : WindowRenderer.Mode.values()) shot(tag + "-top-" + m, m);
        for (String view : List.of("angle", "top")) {
            add(tag + " " + view + " for perf", 100, () -> { cmd(view.equals("angle") ? angle : top); fly(); });
            for (int i = 0; i < 3; i++) {
                for (WindowRenderer.Mode m : WindowRenderer.Mode.values()) {
                    // Run 2 lost flight here and fell through the window mid-perf: hold it every part.
                    add("perf", 0, () -> { fly(); perf(tag + "-" + view + "-" + m, m, 6); });
                }
            }
        }
        add(tag + " delta", 40, () -> {
            cmd(top);
            WindowRenderer.mode = WindowRenderer.Mode.STENCIL;
            cmd("portalspike farset 0 -6 0 minecraft:glowstone");
            cmd("portalspike farset 1 -6 0 minecraft:gold_block");
            cmd("portalspike farset -1 -6 0 minecraft:diamond_block");
        });
        add(tag + " delta shot", 20, () -> {
            grab(tag + "-top-delta");
            results.add(String.format(Locale.ROOT, "%s delta: arrival to remeshed %.1f ms, mesh rebuild %.1f ms (%d quads, %d KB)",
                    tag, FarBoxes.lastDeltaMs, FarBoxes.mesh.buildNanos / 1e6, FarBoxes.mesh.quads, FarBoxes.mesh.bytes / 1024));
        });
    }

    private static void shot(String name, WindowRenderer.Mode m) {
        add("mode " + m, 10, () -> WindowRenderer.mode = m);
        add("shot " + name, 10, () -> grab(name));
    }

    private static void crossings(String tag) {
        for (boolean skip : new boolean[]{true, false}) {
            String t = tag + (skip ? "-skip" : "-vanilla");
            add(t + " drop", 0, () -> {
                WindowRenderer.mode = WindowRenderer.Mode.STENCIL;
                Crossing.skipScreen = skip;
                Crossing.predictedFrames = 0;
                crossTag = t;
                cmd("tp @s 0.5 203.5 0.5 0 75");
                Minecraft.getInstance().player.getAbilities().flying = false;
                Minecraft.getInstance().player.onUpdateAbilities();
            });
            add(t + " wait start", 5, () -> {});
            until(t + " crossed", () -> Crossing.active());
            until(t + " settled", () -> !Crossing.active());
            add(t + " result", 60, () -> {
                results.add(t + " crossing: " + Crossing.log.get(Crossing.log.size() - 1));
                grab(t + "-after");
            });
            add(t + " back", 200, () -> { cmd("portalspike back"); crossTag = null; });
            add(t + " fly", 40, SpikeDriver::fly);
        }
    }

    private static void fly() {
        Minecraft mc = Minecraft.getInstance();
        mc.player.getAbilities().flying = true;
        mc.player.onUpdateAbilities();
    }

    private static void grab(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "spike-" + name + ".png", mc.getMainRenderTarget(), msg -> {});
    }

    private static void perf(String label, WindowRenderer.Mode m, int seconds) {
        WindowRenderer.mode = m;
        perfLabel = label;
        count = 0;
        lastFrame = 0;
        perfUntil = System.nanoTime() + seconds * 1_000_000_000L;
        GpuTimer.take(1);
        SpikeClient.cpuNanos = 0;
    }

    static void framePre() {
        if (perfLabel == null) return;
        long now = System.nanoTime();
        if (lastFrame != 0) {
            if (count == frames.length) frames = Arrays.copyOf(frames, count * 2);
            frames[count++] = now - lastFrame;
        }
        lastFrame = now;
        if (now < perfUntil) return;
        long[] f = Arrays.copyOf(frames, count);
        Arrays.sort(f);
        double mean = Arrays.stream(f).average().orElse(0) / 1e6;
        String row = String.format(Locale.ROOT, "perf\t%s\tframes=%d\tmean=%.2fms\tmedian=%.2fms\tp99=%.2fms\twindowGpu=%.3fms\twindowCpu=%.3fms\tfocused=%s",
                perfLabel, count, mean, count == 0 ? 0 : f[count / 2] / 1e6, count == 0 ? 0 : f[Math.min(count - 1, count * 99 / 100)] / 1e6,
                GpuTimer.take(count), count == 0 ? 0 : SpikeClient.cpuNanos / 1e6 / count, Minecraft.getInstance().isWindowActive());
        results.add(row);
        ExilePortalsSpike.LOG.info("portalspike: {}", row);
        perfLabel = null;
    }

    static void framePost() {
        if (crossTag != null && Crossing.active() && CROSS_SHOTS.contains(Crossing.frames())) {
            grab(crossTag + "-f" + Crossing.frames());
        }
    }

    private static void finish(Minecraft mc) {
        results.add("target: " + SpikeClient.targetInfo);
        results.add("mesh format: " + (FarBoxes.mesh == null ? "-" : FarBoxes.mesh.format));
        results.add(String.format(Locale.ROOT, "far box: %d sections, %d KB over the wire; mesh %d quads, %d KB, %.1f ms",
                FarBoxes.box == null ? 0 : FarBoxes.box.open.sectionCount(), FarBoxes.sectionBytes / 1024,
                FarBoxes.mesh == null ? 0 : FarBoxes.mesh.quads, FarBoxes.mesh == null ? 0 : FarBoxes.mesh.bytes / 1024,
                FarBoxes.mesh == null ? 0 : FarBoxes.mesh.buildNanos / 1e6));
        Path out = mc.gameDirectory.toPath().resolve("spike").resolve("results.txt");
        try {
            Files.createDirectories(out.getParent());
            Files.write(out, results);
        } catch (IOException e) {
            ExilePortalsSpike.LOG.error("portalspike: can't write {}", out, e);
        }
        ExilePortalsSpike.LOG.info("portalspike: done, results in {}", out);
        started = false;
        mc.stop();
    }
}
