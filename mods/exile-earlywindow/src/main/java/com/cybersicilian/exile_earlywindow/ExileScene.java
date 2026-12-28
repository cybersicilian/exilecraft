package com.cybersicilian.exile_earlywindow;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.earlydisplay.RenderElement;
import net.neoforged.fml.earlydisplay.SimpleBufferBuilder;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.progress.ProgressMeter;
import net.neoforged.fml.loading.progress.StartupNotificationManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What the startup window shows: the night-camp backdrop, the Exilecraft logo animating through the tech ladder, and
 * under it NeoForge's progress as brass-framed bars, each labelled with the step it counts. A bar's fill takes the
 * colours of the era the logo is in, so the bars change material with the letters. Memory in use sits small in the
 * bottom-right corner, the pack, game and loader versions in the bottom-left. Before the first bar exists, the newest
 * loader message stands where the bars will be.
 *
 * <p>Laid out on the window's logical 854 x 480 grid ({@link #u}), the stock window's own, which NeoForge scales to
 * the framebuffer and letterboxes into the real window.
 */
final class ExileScene {
    private static final Logger LOGGER = LoggerFactory.getLogger("ExileWindow");
    private static final int PARCHMENT = 0xE6D6B4;
    private static final int DIM = 0xA89B82;
    private static final int BRASS = 0xBE965A;
    private static final int TROUGH = 0x0A0C14;
    private static final int WARN = 0xC83C32;
    private static final int LOGO_W = 560;
    private static final int LOGO_TOP = 52;
    private static final int BAR_W = 420;
    private static final int[] BAR_TOP = {296, 340};
    private static final int[] BAR_H = {12, 8};
    private static final int INDETERMINATE_MS = 1600;
    private static final long GB = 1L << 30;

    private final List<String> discoveries = readDiscoveries();
    private long discoverySince;
    private int discoveryIndex = -1;
    private final Text text;
    private final String pack = PackLabel.load(FMLPaths.GAMEDIR.get());
    private final String versions;
    private static final boolean ANIMATED = Boolean.parseBoolean(System.getProperty("exilecraft.optimize.title", "true"));
    private final LogoAnimation logo;
    private Texture backdrop;
    private Texture atlas;
    private boolean broken;

    ExileScene(Text text, String versions) {
        this.text = text;
        this.versions = versions;
        this.logo = LogoAnimation.read("exile_earlywindow/logo.txt");
        GameStart.acknowledge(FMLPaths.GAMEDIR.get());
    }

    List<RenderElement> elements() {
        Painter art = this::art;
        Painter bars = this::bars;
        Painter footer = this::footer;
        return List.of(art.asElement(), bars.asElement(), footer.asElement());
    }

    private static int u(RenderElement.DisplayContext ctx, float logical) {
        return Math.round(logical * ctx.scale());
    }

    /** The era showing now: the bars and the memory gauge borrow its colours. */
    private LogoAnimation.Era era() {
        return logo.eraOf(ANIMATED ? logo.frameNow() : 0);
    }

    // The backdrop and the logo. Their textures load on the first frame, when GL's context is current.
    private void art(SimpleBufferBuilder bb, RenderElement.DisplayContext ctx, Painter.Fade fade) {
        if (broken) {
            return;
        }
        try {
            if (backdrop == null) {
                backdrop = Texture.load("exile_earlywindow/backdrop.png", 12);
                atlas = Texture.load(ANIMATED ? "exile_earlywindow/logo_atlas.png" : "exile_earlywindow/exilecraft_logo.png", 13);
            }
        } catch (RuntimeException e) {
            broken = true; // the bars and footer still draw, over black
            LOGGER.error("Startup window art failed to load", e);
            return;
        }
        backdrop.bind();
        Quads.textured(bb, ctx, backdrop.unit);
        Quads.image(bb, 0, 0, ctx.scaledWidth(), ctx.scaledHeight(), 0f, 0f, 1f, 1f, fade.alpha());
        bb.draw();

        float[] uv = ANIMATED ? logo.cell(logo.frameNow(), atlas.width, atlas.height) : new float[]{0f, 0f, 1f, 1f};
        float h = LOGO_W * (ANIMATED ? (float) logo.frameHeight / logo.frameWidth : (float) atlas.height / atlas.width);
        float x0 = (ctx.width() - LOGO_W) / 2f;
        atlas.bind();
        Quads.textured(bb, ctx, atlas.unit);
        Quads.image(bb, u(ctx, x0), u(ctx, LOGO_TOP), u(ctx, x0 + LOGO_W), u(ctx, LOGO_TOP + h), uv[0], uv[1], uv[2], uv[3],
                fade.alpha());
        bb.draw();
    }

    // NeoForge's progress: at most two bars, the stock window's limit; the first is the step under way.
    private void bars(SimpleBufferBuilder bb, RenderElement.DisplayContext ctx, Painter.Fade fade) {
        List<ProgressMeter> meters = StartupNotificationManager.getCurrentProgress();
        int centre = ctx.scaledWidth() / 2;
        int maxLabel = u(ctx, BAR_W);
        if (meters.isEmpty()) {
            var messages = StartupNotificationManager.getMessages();
            if (!messages.isEmpty()) {
                var newest = messages.get(0);
                text.centred(bb, ctx, centre, u(ctx, BAR_TOP[0]), newest.message().getText(), maxLabel, PARCHMENT, fade.of(230));
            }
            return;
        }
        LogoAnimation.Era era = era();
        for (int i = 0; i < Math.min(2, meters.size()); i++) {
            ProgressMeter meter = meters.get(i);
            int top = u(ctx, BAR_TOP[i]);
            int label = top - text.height() - u(ctx, 4);
            text.centred(bb, ctx, centre, label, meter.label().getText(), maxLabel, i == 0 ? PARCHMENT : DIM, fade.of(255));
            float[] span = meter.steps() == 0 ? sweep() : new float[] {0f, clamp(meter.progress())};
            bar(bb, ctx, centre - u(ctx, BAR_W / 2f), top, u(ctx, BAR_W), u(ctx, BAR_H[i]), span, era.fill(), era.light(), era.glow(), fade);
        }
    }

    /** A step with no count: a short lit segment runs along the bar. */
    private static float[] sweep() {
        float t = (System.nanoTime() / 1_000_000L % INDETERMINATE_MS) / (float) INDETERMINATE_MS;
        float start = t * 1.25f - 0.25f;
        return new float[] {clamp(start), clamp(start + 0.25f)};
    }

    private static float clamp(float f) {
        return Math.max(0f, Math.min(1f, f));
    }

    /** A brass-framed trough filled over [span0, span1] of its width, a lit top row and a glowing leading edge. */
    private static void bar(SimpleBufferBuilder bb, RenderElement.DisplayContext ctx, int x, int y, int w, int h, float[] span,
            int fill, int light, int glow, Painter.Fade fade) {
        int px = u(ctx, 1);
        Quads.flat(bb, ctx);
        Quads.rect(bb, x - 2 * px, y - 2 * px, x + w + 2 * px, y + h + 2 * px, Quads.rgb(0x000000, fade.of(150)));
        Quads.rect(bb, x - px, y - px, x + w + px, y + h + px, Quads.rgb(BRASS, fade.of(255)));
        Quads.rect(bb, x, y, x + w, y + h, Quads.rgb(TROUGH, fade.of(240)));
        float x0 = x + w * span[0];
        float x1 = x + w * span[1];
        Quads.rect(bb, x0, y, x1, y + h, Quads.rgb(fill, fade.of(255)));
        Quads.rect(bb, x0, y, x1, y + Math.max(px, h / 4f), Quads.rgb(light, fade.of(255)));
        if (span[1] > span[0] && span[1] < 1f) {
            Quads.rect(bb, Math.max(x0, x1 - 2 * px), y, x1, y + h, Quads.rgb(glow, fade.of(255)));
        }
        bb.draw();
    }

    // Core has not loaded yet. Use only keys from the last local profile, never text from a server.
    private static List<String> readDiscoveries() {
        try (InputStream in = ExileScene.class.getResourceAsStream("/exile_earlywindow/loading_discoveries.txt")) {
            if (in == null) return List.of();
            Map<String, String> lines = new LinkedHashMap<>();
            for (String row : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                String[] fields = row.split("\t", 4);
                if (fields.length == 4 && !fields[0].isBlank() && fields[0].length() <= 64 && !fields[3].isBlank()) {
                    lines.putIfAbsent(fields[0], fields[3]);
                }
            }
            return order(lines);
        } catch (IOException e) {
            LOGGER.warn("Could not load startup discoveries", e);
            return List.of();
        }
    }

    /** Same weighted shuffle as Core, isolated from mod classes on the early service layer. */
    private static List<String> order(Map<String, String> lines) {
        List<String> tickets = new ArrayList<>();
        try {
            var config = FMLPaths.CONFIGDIR.get();
            var file = (config == null ? FMLPaths.CONFIGDIR.relative() : config).resolve("exile_core/loading_topics.txt");
            if (Files.isRegularFile(file) && Files.size(file) <= 32768) tickets.addAll(Files.readAllLines(file));
        } catch (IOException | RuntimeException ignored) {
            // First run or loader paths not ready. All clues remain available.
        }
        List<String> pool = new ArrayList<>();
        for (String key : lines.keySet()) {
            int count = Collections.frequency(tickets, key);
            pool.addAll(Collections.nCopies(count == 1 || count == 2 ? count : 4, key));
        }
        Collections.shuffle(pool);
        return new LinkedHashSet<>(pool).stream().map(lines::get).toList();
    }

    private void discovery(SimpleBufferBuilder bb, RenderElement.DisplayContext ctx, Painter.Fade fade) {
        if (discoveries.isEmpty()) return;
        long now = System.nanoTime();
        if (discoveryIndex < 0 || now - discoverySince >= 12_000_000_000L) {
            discoveryIndex = (discoveryIndex + 1) % discoveries.size();
            discoverySince = now;
        }
        int centre = ctx.scaledWidth() / 2;
        int width = ctx.scaledWidth() - u(ctx, 48);
        int top = u(ctx, 364);
        int bottom = ctx.scaledHeight() - u(ctx, 20) - 2 * text.height();
        String clue = discoveries.get(discoveryIndex);
        int split = text.width(clue) <= width ? -1 : clue.lastIndexOf(' ', clue.length() / 2);
        int h = split < 0 ? text.height() : 2 * text.height() + u(ctx, 3);
        if (bottom - top < h || width <= 0) return;
        int y = (top + bottom - h) / 2;
        int alpha = fade.of(245);
        if (split < 0) {
            text.centred(bb, ctx, centre, y, clue, width, PARCHMENT, alpha);
        } else {
            text.centred(bb, ctx, centre, y, clue.substring(0, split), width, PARCHMENT, alpha);
            text.centred(bb, ctx, centre, y + text.height() + u(ctx, 3), clue.substring(split + 1), width, PARCHMENT, alpha);
        }
    }

    // Memory in use, bottom right; the versions, bottom left. Small and dim, out of the way of the bars.
    private void footer(SimpleBufferBuilder bb, RenderElement.DisplayContext ctx, Painter.Fade fade) {
        discovery(bb, ctx, fade);
        int margin = u(ctx, 10);
        int base = ctx.scaledHeight() - margin;

        Runtime rt = Runtime.getRuntime();
        long used = rt.totalMemory() - rt.freeMemory();
        long max = rt.maxMemory();
        float share = clamp((float) used / max);
        String label = String.format("Memory %.1f / %.1f GB", used / (double) GB, max / (double) GB);
        int gaugeW = u(ctx, 120);
        int right = ctx.scaledWidth() - margin;
        int leftWidth = right - Math.max(gaugeW, text.width(label)) - 2 * margin;
        int row = base - text.height();
        text.draw(bb, ctx, margin, row, text.fit(versions, leftWidth), DIM, fade.of(200));
        text.draw(bb, ctx, margin, row - text.height() - u(ctx, 3), text.fit(pack, leftWidth), PARCHMENT, fade.of(245));

        int gaugeTop = base - u(ctx, 4);
        text.draw(bb, ctx, right - text.width(label), gaugeTop - text.height() - u(ctx, 3), label, DIM, fade.of(200));
        LogoAnimation.Era era = era();
        int fill = share < 0.8f ? era.fill() : Quads.mix(era.fill(), WARN, (share - 0.8f) / 0.2f);
        bar(bb, ctx, right - gaugeW, gaugeTop, gaugeW, u(ctx, 4), new float[] {0f, share}, fill, fill, fill, fade);
    }
}
