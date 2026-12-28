package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import com.cybersicilian.exile_core.client.perf.GeneratedTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * The scheme's sheet, composed from drawn art (Ian, 2026-12-03: the plain chart "doesn't look to the same level of quality
 * I would expect in my UI"; mock-up {@code docs/media/gui/alchemy-scheme/scheme-fine.png}, art from
 * {@code tools/gui/alchemy_scheme/}): the parchment cut to size (corners kept, edges and middle tiled, never stretched), the
 * fog outside what you've learned as one bank of chart clouds with a single puffy edge toward the clear, the map's rim
 * as a double ring with a tick every 15 degrees, and the compass rose in the corner (on a sheet big enough for it). It
 * changes only with the window and the fog, so each size and fog is baked into one texture and drawn as one quad; the
 * last few are kept, so the cauldron's scheme and the Ledger's brew charts (#2108) each keep their own.
 */
public final class SchemeSheet {
    private static final String BASE = "alchemy_scheme_sheet/";
    /** Baked sheets kept at once: the cauldron's, and a Ledger screen's worth of brew charts. */
    private static final int KEEP = 12;
    private static final String ART = "textures/alchemy/scheme/";
    private static final String[] CLOUDS = {"cloud_wide", "cloud_round", "cloud_low"};
    /** Paper kept whole at each corner of the drawn sheet; the rest tiles. */
    private static final int CORNER = 24;
    /** Cloud spacing, and how far past the clear they start (their puffs spill back over it). */
    private static final int STEP = 15, SPILL = 9, WASHED = 14;
    private static final int WASH = 0xFFBEC1C4, EDGE = 0xFF6F7378, RIM_OUTER = 0x783B2414, TICK = 0xA03B2414;
    private record Key(int radius, int clear, int inner) {}

    private static final Map<Key, ResourceLocation> BAKED = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, ResourceLocation> eldest) {
            if (size() <= KEEP) return false;
            Minecraft.getInstance().getTextureManager().release(eldest.getValue());
            return true;
        }
    };

    private SchemeSheet() {}

    /**
     * The sheet, top-left at x0, y0: a rim of {@code radius} GUI pixels, clear of fog out to {@code clear} (the rim's
     * radius or more for none), and the inner map's dashed ring at {@code inner} (0 for none).
     */
    public static void draw(GuiGraphics g, int x0, int y0, int radius, int clear, int inner) {
        ResourceLocation tex = BAKED.computeIfAbsent(new Key(radius, Math.max(0, clear), Math.max(0, inner)), SchemeSheet::bake);
        int s = SchemeChart.size(radius);
        g.blit(tex, x0, y0, 0f, 0f, s, s, s, s);
    }

    /** Forget the baked sheets, so a resource reload draws them again from the new art. */
    static void invalidate() {
        for (ResourceLocation tex : BAKED.values()) Minecraft.getInstance().getTextureManager().release(tex);
        BAKED.clear();
    }

    private static ResourceLocation bake(Key key) {
        int radius = key.radius(), clear = key.clear(), inner = key.inner();
        int size = SchemeChart.size(radius), c = size / 2;
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, size, size, true);
        try (NativeImage paper = read("paper")) {
            if (paper != null) slice(img, paper, size);
        }
        fog(img, c, radius, clear);
        SchemeChart.circle(radius + 1, (dx, dy) -> over(img, c + dx, c + dy, SchemeChart.INK), 1);
        SchemeChart.circle(radius + 3, (dx, dy) -> over(img, c + dx, c + dy, RIM_OUTER), 1);
        if (inner > 0 && inner < radius) SchemeChart.circle(inner, (dx, dy) -> over(img, c + dx, c + dy, RIM_OUTER), 3);
        for (int a = 0; a < 360; a += 15) {   // a tick every 15 degrees between the rims, longer at the quarters
            double s = Math.sin(Math.toRadians(a)), co = Math.cos(Math.toRadians(a));
            for (int r = a % 90 == 0 ? radius - 2 : radius + 1; r < radius + 4; r++) {
                over(img, c + (int) Math.round(s * r), c - (int) Math.round(co * r), TICK);
            }
        }
        try (NativeImage rose = read("compass")) {
            if (rose != null && size >= 4 * rose.getWidth()) stamp(img, rose, 4, 4);   // a Ledger chart has no room for it
        }
        ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, BASE + radius + "_" + clear + "_" + inner);
        Minecraft.getInstance().getTextureManager().register(tex, GeneratedTexture.create(img));
        return tex;
    }

    /**
     * One bank of clouds over everything past the clear: a mist wash deep in it so no paper shows between clouds, the
     * clouds laid top row first so lower ones overlap, then one edge round the whole bank, clipped to the rim.
     */
    private static void fog(NativeImage img, int c, int radius, int clear) {
        int size = img.getWidth();
        int[] bank = new int[size * size];
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            double d = Math.hypot(x - c, y - c);
            if (d > clear + WASHED && d <= radius) bank[y * size + x] = WASH;
        }
        NativeImage[] clouds = new NativeImage[CLOUDS.length];
        for (int i = 0; i < clouds.length; i++) clouds[i] = read(CLOUDS[i]);
        Random rnd = new Random(7L * 31 + radius);   // the same clouds every bake: only the clear changes
        List<int[]> spots = new ArrayList<>();
        for (int gy = -radius - STEP; gy < radius + STEP; gy += STEP) {
            for (int gx = -radius - STEP; gx < radius + STEP; gx += STEP) {
                int x = gx + (Math.floorMod(gy / STEP, 2) == 1 ? STEP / 2 : 0) + rnd.nextInt(7) - 3;
                int y = gy + rnd.nextInt(7) - 3, which = rnd.nextInt(clouds.length);
                if (Math.hypot(x, y) >= clear + SPILL) spots.add(new int[]{y, x, which});
            }
        }
        spots.sort(Comparator.<int[]>comparingInt(s -> s[0]).thenComparingInt(s -> s[1]));
        for (int[] s : spots) {
            NativeImage cloud = clouds[s[2]];
            if (cloud == null) continue;
            int ox = c + s[1] - cloud.getWidth() / 2, oy = c + s[0] - cloud.getHeight() / 2;
            for (int v = 0; v < cloud.getHeight(); v++) for (int u = 0; u < cloud.getWidth(); u++) {
                int argb = get(cloud, u, v), x = ox + u, y = oy + v;
                if ((argb >>> 24) != 0 && x >= 0 && y >= 0 && x < size && y < size) bank[y * size + x] = argb;
            }
        }
        for (NativeImage cloud : clouds) if (cloud != null) cloud.close();
        boolean[] in = new boolean[size * size];
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            in[y * size + x] = (bank[y * size + x] >>> 24) != 0 && Math.hypot(x - c, y - c) <= radius;
        }
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            if (!in[y * size + x]) continue;
            boolean edge = Math.hypot(x - c, y - c) < radius - 1 && (x == 0 || y == 0 || x == size - 1 || y == size - 1
                    || !in[y * size + x - 1] || !in[y * size + x + 1] || !in[(y - 1) * size + x] || !in[(y + 1) * size + x]);
            put(img, x, y, edge ? EDGE : bank[y * size + x]);
        }
    }

    /** The drawn sheet at any size: corners whole, edges and middle tiled from the art's own pixels. */
    private static void slice(NativeImage img, NativeImage src, int size) {
        int sw = src.getWidth(), sh = src.getHeight(), k = Math.min(CORNER, Math.min(sw, sh) / 3);
        for (int y = 0; y < size; y++) {
            int sy = y < k ? y : y >= size - k ? sh - (size - y) : k + (y - k) % (sh - 2 * k);
            for (int x = 0; x < size; x++) {
                int sx = x < k ? x : x >= size - k ? sw - (size - x) : k + (x - k) % (sw - 2 * k);
                put(img, x, y, get(src, sx, sy));
            }
        }
    }

    private static void stamp(NativeImage img, NativeImage art, int x0, int y0) {
        for (int y = 0; y < art.getHeight(); y++) for (int x = 0; x < art.getWidth(); x++) over(img, x0 + x, y0 + y, get(art, x, y));
    }

    private static NativeImage read(String name) {
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, ART + name + ".png");
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(rl)) {
            return NativeImage.read(in);
        } catch (IOException e) {
            return null;
        }
    }

    // NativeImage keeps ABGR; these speak ARGB like the rest of the GUI

    private static int get(NativeImage img, int x, int y) {
        int abgr = img.getPixelRGBA(x, y);
        return (abgr & 0xFF00FF00) | ((abgr >> 16) & 0xFF) | ((abgr & 0xFF) << 16);
    }

    private static void put(NativeImage img, int x, int y, int argb) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return;
        img.setPixelRGBA(x, y, (argb & 0xFF00FF00) | ((argb >> 16) & 0xFF) | ((argb & 0xFF) << 16));
    }

    /** {@code argb} laid over what is there at its own alpha. */
    private static void over(NativeImage img, int x, int y, int argb) {
        int a = argb >>> 24;
        if (a == 0 || x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return;
        int under = get(img, x, y);
        put(img, x, y, a == 255 || (under >>> 24) == 0 ? argb : SchemeChart.mix(under, argb, a));
    }
}
