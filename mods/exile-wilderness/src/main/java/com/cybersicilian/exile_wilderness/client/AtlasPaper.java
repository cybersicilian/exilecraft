package com.cybersicilian.exile_wilderness.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * The atlas as a thing of leather and paper ({@link AtlasScreen}): the boards, the stacked leaves, and the page's own
 * texture laid over both pages and over the maps printed on them, so land, water and bare page read as one sheet of
 * paper. The grain is made once, in code, as a tileable texture of a GUI pixel a texel: a mottled tone, fibres
 * running mostly across the page, and dark and pale flecks. Over it the leaves wear darker toward their edges and the
 * fold casts its shadow across both pages, over the map too.
 *
 * The grain and the shading are drawn with the depth test off, so they lie over the sheets (drawn a little above the
 * page) and under whatever is drawn after them: names, marks, the neatline and the cartouche.
 */
final class AtlasPaper {
    private static final ResourceLocation GRAIN = ResourceLocation.fromNamespaceAndPath("exile_wilderness", "atlas_paper_grain");
    /** Texels a side; the pattern repeats this often, and the two pages take it at different offsets. */
    private static final int SIZE = 256;
    private static final int LEATHER = 0xFF5A3420;
    private static final int LEATHER_DARK = 0xFF2E1A0E;
    private static final int PAGE_EDGE = 0xFFCDBD94;
    private static final int UNDER_LEAF = 0xFFB8A47A;
    /** The grain's two inks: a brown that darkens and a cream that lifts, each at the strength the tone asks. */
    private static final int DARK = 0x4A2E14;
    private static final int PALE = 0xFFF4D6;
    private static final float DARK_ALPHA = 56;
    private static final float PALE_ALPHA = 44;
    /** Wear toward each leaf's outer edges, and the fold's shadow either side of the spine. */
    private static final int WEAR = 7;
    private static final int FOLD = 9;
    private static boolean made;

    private AtlasPaper() {
    }

    /** Leather boards, two pages, the stacked leaves under each page and the stitched spine. */
    static void book(GuiGraphics g, int[] b) {
        g.fill(b[0] - 1, b[1] - 1, b[2] + 1, b[3] + 1, LEATHER_DARK);
        g.fill(b[0], b[1], b[2], b[3], LEATHER);
        int mid = (b[0] + b[2]) / 2;
        for (int leaf = 3; leaf >= 1; leaf--) { // leaves fanning out under the top page, outer edges and foot
            int c = leaf == 1 ? AtlasScreen.PAGE : leaf == 2 ? PAGE_EDGE : UNDER_LEAF;
            g.fill(b[0] + 6 - leaf, b[1] + 6, mid, b[3] - 7 + leaf, c);
            g.fill(mid, b[1] + 6, b[2] - 6 + leaf, b[3] - 7 + leaf, c);
        }
        g.fill(mid - 1, b[1] + 2, mid + 1, b[3] - 2, LEATHER_DARK); // spine, between the pages
    }

    /** The top leaves' grain, worn edges and the fold's shadow, over the pages and the maps on them. */
    static void age(GuiGraphics g, int[] b) {
        make();
        int mid = (b[0] + b[2]) / 2;
        int x0 = b[0] + 5;
        int x1 = b[2] - 5;
        int y0 = b[1] + 6;
        int y1 = b[3] - 6;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        tile(g, x0, y0, mid - 1, y1, 0, 0);
        tile(g, mid + 1, y0, x1, y1, 97, 151); // another part of the sheet, so the pages don't match
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        for (int i = 0; i < WEAR; i++) { // each step one pixel further in, fainter
            int a = (WEAR - i) * (WEAR - i) * 34 / (WEAR * WEAR);
            int c = a << 24 | DARK;
            shade(g, x0 + i, y0 + i, mid - 1, y0 + i + 1, c); // left leaf: head, foot, fore-edge
            shade(g, x0 + i, y1 - i - 1, mid - 1, y1 - i, c);
            shade(g, x0 + i, y0 + i + 1, x0 + i + 1, y1 - i - 1, c);
            shade(g, mid + 1, y0 + i, x1 - i, y0 + i + 1, c); // right leaf
            shade(g, mid + 1, y1 - i - 1, x1 - i, y1 - i, c);
            shade(g, x1 - i - 1, y0 + i + 1, x1 - i, y1 - i - 1, c);
        }
        for (int i = 0; i < FOLD; i++) { // the paper curving down into the binding
            int c = ((FOLD - i) * (FOLD - i) * 70 / (FOLD * FOLD)) << 24 | DARK;
            shade(g, mid - 2 - i, y0, mid - 1 - i, y1, c);
            shade(g, mid + 1 + i, y0, mid + 2 + i, y1, c);
        }
    }

    /** A fill over whatever is there, without testing or writing depth. */
    private static void shade(GuiGraphics g, int x0, int y0, int x1, int y1, int argb) {
        if (x1 > x0 && y1 > y0) {
            g.fill(RenderType.guiOverlay(), x0, y0, x1, y1, argb);
        }
    }

    /** Covers the box with the grain, starting ({@code ou}, {@code ov}) into it and wrapping at its edges. */
    private static void tile(GuiGraphics g, int x0, int y0, int x1, int y1, int ou, int ov) {
        for (int y = y0; y < y1; ) {
            int v = Math.floorMod(y - y0 + ov, SIZE);
            int h = Math.min(SIZE - v, y1 - y);
            for (int x = x0; x < x1; ) {
                int u = Math.floorMod(x - x0 + ou, SIZE);
                int w = Math.min(SIZE - u, x1 - x);
                g.blit(GRAIN, x, y, u, v, w, h, SIZE, SIZE);
                x += w;
            }
            y += h;
        }
    }

    /** Makes the grain texture the first time the atlas is drawn. */
    private static void make() {
        if (made) {
            return;
        }
        made = true;
        Random r = new Random(0x9A9E8L); // the same paper every time
        float[] tone = new float[SIZE * SIZE];
        float[] broad = lattice(r, 8);
        float[] fine = lattice(r, 32);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) { // mottling: broad clouds and a finer tooth, about -0.5 to 0.5
                tone[y * SIZE + x] = 0.7f * (noise(broad, 8, x, y) - 0.5f) + 0.45f * (noise(fine, 32, x, y) - 0.5f);
            }
        }
        for (int f = 0; f < 220; f++) { // fibres, mostly across the page
            double angle = (r.nextDouble() - 0.5) * 0.9 + (r.nextInt(5) == 0 ? Math.PI / 2 : 0);
            int len = 4 + r.nextInt(14);
            float dark = r.nextInt(3) == 0 ? -0.35f : 0.3f; // some pale, most dark
            double fx = r.nextInt(SIZE);
            double fy = r.nextInt(SIZE);
            for (int s = 0; s < len; s++) {
                int i = Math.floorMod((int) fy, SIZE) * SIZE + Math.floorMod((int) fx, SIZE);
                tone[i] += dark * (s == 0 || s == len - 1 ? 0.5f : 1);
                fx += Math.cos(angle);
                fy += Math.sin(angle);
            }
        }
        for (int i = 0; i < SIZE * SIZE / 300; i++) { // flecks: dark specks of bark and grit, a few pale ones
            tone[r.nextInt(SIZE * SIZE)] += r.nextInt(4) == 0 ? -0.7f : 1.1f;
        }
        DynamicTexture texture = new DynamicTexture(SIZE, SIZE, false);
        NativeImage image = texture.getPixels();
        if (image == null) {
            return;
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float t = tone[y * SIZE + x];
                int rgb = t > 0 ? DARK : PALE;
                int a = Math.min(255, Math.round(Math.abs(t) * (t > 0 ? DARK_ALPHA : PALE_ALPHA)));
                image.setPixelRGBA(x, y, a << 24 | (rgb & 0xFF) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 0xFF)); // ABGR
            }
        }
        texture.upload();
        Minecraft.getInstance().getTextureManager().register(GRAIN, texture);
    }

    /** Random values on a {@code cells}-square lattice that wraps, for tileable noise. */
    private static float[] lattice(Random r, int cells) {
        float[] v = new float[cells * cells];
        for (int i = 0; i < v.length; i++) {
            v[i] = r.nextFloat();
        }
        return v;
    }

    /** Smoothly interpolated lattice noise at texel ({@code x}, {@code y}), 0 to 1, wrapping at the texture's edge. */
    private static float noise(float[] lattice, int cells, int x, int y) {
        float step = (float) SIZE / cells;
        float fx = x / step;
        float fy = y / step;
        int ix = (int) fx;
        int iy = (int) fy;
        float tx = smooth(fx - ix);
        float ty = smooth(fy - iy);
        int x0 = ix % cells;
        int x1 = (ix + 1) % cells;
        int y0 = iy % cells;
        int y1 = (iy + 1) % cells;
        float top = lerp(lattice[y0 * cells + x0], lattice[y0 * cells + x1], tx);
        float bottom = lerp(lattice[y1 * cells + x0], lattice[y1 * cells + x1], tx);
        return lerp(top, bottom, ty);
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
