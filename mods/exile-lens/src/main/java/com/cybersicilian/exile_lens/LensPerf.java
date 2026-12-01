package com.cybersicilian.exile_lens;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.ModList;

/**
 * "@perf <label> <seconds>": measures frame times for that many seconds (the tour waits until it is done) and appends
 * one row to screenshots/lens-perf.tsv: fps (mean, median, 1% low), the worst frame, render distance, rendered
 * sections, entities, the integrated server's mean tick time, heap in use and whether shaders are on. The profile
 * a row measured is in its label (tours set it with Exile Core's /graphics). The last column is the share of frames
 * drawn while the window was not focused: macOS and Dynamic FPS throttle such a window, so a row above 0 measured the
 * throttle, not the pack (#1333). docs/performance.md reads these rows.
 */
final class LensPerf {
    static final String HEADER = "label\tframes\tseconds\tmean_fps\tmedian_fps\tlow1_fps\tworst_ms\trd\tsections\tentities\tserver_mspt\theap_mb\tshaders\tunfocused_pct";
    private static long[] frames = new long[4096];
    private static int count;
    private static int unfocused;
    private static long until;
    private static long last;
    private static String label;
    private static boolean registered;

    private LensPerf() {}

    /** True while a measurement runs: the tour holds its next step. */
    static boolean busy() {
        return label != null;
    }

    static void start(String args) {
        String[] a = args.trim().split("\\s+");
        if (!registered) {
            registered = true;
            LensAwake.hold();
            NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> frame());
        }
        label = a[0];
        count = 0;
        unfocused = 0;
        last = 0;
        until = System.nanoTime() + (long) (Double.parseDouble(a.length > 1 ? a[1] : "20") * 1e9);
    }

    private static void frame() {
        if (label == null) return;
        long now = System.nanoTime();
        if (last != 0) {
            if (count == frames.length) frames = Arrays.copyOf(frames, count * 2);
            frames[count++] = now - last;
            if (!Minecraft.getInstance().isWindowActive()) unfocused++;
        }
        last = now;
        if (now >= until) finish();
    }

    private static void finish() {
        Minecraft mc = Minecraft.getInstance();
        long[] f = Arrays.copyOf(frames, count);
        Arrays.sort(f);
        long total = 0;
        for (long n : f) total += n;
        double seconds = total / 1e9;
        IntegratedServer server = mc.getSingleplayerServer();
        Runtime rt = Runtime.getRuntime();
        String row = String.format(Locale.ROOT, "%s\t%d\t%.1f\t%.1f\t%.1f\t%.1f\t%.1f\t%d\t%d\t%d\t%.1f\t%d\t%s\t%.0f",
                label, count, seconds, count == 0 ? 0 : count / seconds, fps(f, 0.5), fps(f, 0.99), count == 0 ? 0 : f[count - 1] / 1e6,
                mc.options.getEffectiveRenderDistance(), mc.levelRenderer.countRenderedSections(),
                mc.level == null ? 0 : mc.level.getEntityCount(), server == null ? 0 : server.getAverageTickTimeNanos() / 1e6,
                (rt.totalMemory() - rt.freeMemory()) >> 20, shaders(), count == 0 ? 0 : 100.0 * unfocused / count);
        ExileLens.LOGGER.info("Exile Lens perf: {}", row);
        Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve("lens-perf.tsv");
        try {
            Files.createDirectories(out.getParent());
            if (!Files.exists(out)) Files.writeString(out, HEADER + "\n", StandardCharsets.UTF_8);
            Files.writeString(out, row + "\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        } catch (IOException e) {
            ExileLens.LOGGER.error("Exile Lens: can't write {}", out, e);
        }
        label = null;
    }

    /** The fps of the frame at this fraction of the sorted frame times (0.99: the 1% low). */
    private static double fps(long[] sorted, double at) {
        if (sorted.length == 0) return 0;
        return 1e9 / sorted[Math.min(sorted.length - 1, (int) (sorted.length * at))];
    }

    private static String shaders() {
        if (!ModList.get().isLoaded("iris")) return "no-iris";
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object inst = api.getMethod("getInstance").invoke(null);
            return String.valueOf(api.getMethod("isShaderPackInUse").invoke(inst));
        } catch (ReflectiveOperationException e) {
            return "?";
        }
    }
}
