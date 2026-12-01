package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity;
import com.cybersicilian.exile_core.alchemy.CauldronView;
import com.cybersicilian.exile_core.alchemy.RememberedBrews;
import com.cybersicilian.exile.rules.alchemy.AlchemyMemory;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * The alchemist's scheme (Ian, 28 Nov 2026: "a piece of paper and a scheme much like Potion Craft"). While you look
 * at a filled cauldron, its brew map is held up beside it on parchment: effects as inked icons, the queued ingredient
 * path as an ink line with the nib at its end, curdle patches as blots, the edge of the fog you haven't learned yet
 * pencilled in, and a little bottle for the marker. The work stays in the world (paddle, ladle, bellows, salts and herbs on the cauldron itself); the scheme is
 * only how you read it, so it never takes the mouse or pauses the game. North on the scheme is north in the world.
 * Brews you remember are inked with a tick beside their node, and on a fresh pot your bookmarks for its base sit on a
 * strip above the sheet, each with its ribbon: an empty hand follows the first you carry the makings for (#1220).
 * Beside the plan, a cutaway of the cauldron in section shows depth ({@link SchemeCutaway}, #1219).
 *
 * <p>Art, all under {@code textures/alchemy/}: {@code chart_paper.png} (128 px), an optional {@code chart_wash_<base>.png},
 * {@code frame_<kind>.png} per brew kind and {@code frame_unknown.png} for a node still in fog, an optional {@code effect/<id>.png} per effect (else the kind's frame),
 * {@code curdle.png}, {@code nib.png} at the head of the queued path, {@code seal.png} on brewed effects and
 * {@code marker_draught.png}/{@code marker_coating.png} for the bottle.
 */
public final class SchemeOverlay {
    public static final ResourceLocation LAYER = id("alchemy_scheme");
    private static final String DIR = "textures/alchemy/";
    static final ResourceLocation PAPER = id(DIR + "chart_paper.png");
    static final ResourceLocation BLOT = id(DIR + "curdle.png");
    private static final ResourceLocation NIB = id(DIR + "nib.png");
    private static final ResourceLocation SEAL = id(DIR + "seal.png");
    /** Brew kinds in ordinal order, then the blank mark for a node still in fog. */
    private static final String[] KINDS = {"flask", "draught", "coating", "unknown"};

    /** The chart is 128 px, like a filled map; the map's outer radius fills it inside a 4 px border. */
    static final int SIZE = 128;
    private static final int MARGIN = 4;
    private static final int ICON = 10;
    static final int INK = 0xFF3B2414;
    static final int INK_FAINT = 0x803B2414;
    private static final int PARCHMENT = 0xFFEADCB8, RIBBON = 0xFF8A2A1A;
    /** Bookmarks shown on the strip; the rest wait in the Ledger. */
    private static final int MAX_MARKS = 4;

    private static final Map<String, ResourceLocation> EFFECT_ICONS = new HashMap<>();

    private SchemeOverlay() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.level == null || mc.screen != null) return;
        HitResult hit = mc.hitResult;
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) return;
        if (!(mc.level.getBlockEntity(bh.getBlockPos()) instanceof AlchemistCauldronBlockEntity be)) return;
        CauldronView v = be.view();
        if (!v.liquid()) return;

        // held up in the top-right corner, clear of the hand and the hotbar, about half the screen's height
        float zoom = Mth.clamp(g.guiHeight() * 0.5f / SIZE, 1f, 2.5f);
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() - SIZE * zoom - 6, 6, 0);
        g.pose().scale(zoom, zoom, 1);
        AlchemyMemory memory = RememberedBrews.latest;
        List<AlchemyMemory.Recipe> marks = v.fresh() ? memory.bookmarks(v.mapId()) : List.of();
        int x0 = 0, y0 = marks.isEmpty() ? 0 : bookmarks(g, mc.font, marks);
        Set<String> remembered = memory.effectsOn(v.mapId());
        RenderSystem.enableBlend();
        g.blit(PAPER, x0, y0, 0f, 0f, SIZE, SIZE, SIZE, SIZE);
        ResourceLocation wash = optional(DIR + "chart_wash_" + v.base() + ".png");
        if (wash != null) g.blit(wash, x0, y0, 0f, 0f, SIZE, SIZE, SIZE, SIZE);

        float r = (SIZE - 2 * MARGIN) / 2f;
        float cx = x0 + SIZE / 2f, cy = y0 + SIZE / 2f;
        float scale = r / v.outer();
        long t = mc.level.getGameTime();

        // the edge of the map, and the edge of what you've learned of it
        circle(g, cx, cy, r, INK, 1);
        if (v.clear() < v.inner() - 0.01f) circle(g, cx, cy, v.clear() * scale, INK_FAINT, 4);
        if (v.outer() > v.inner() + 0.01f) circle(g, cx, cy, v.inner() * scale, INK_FAINT, 3);
        tick(g, cx, y0 + MARGIN + 5, "N", mc.font);

        if (v.sludge()) {
            g.drawCenteredString(mc.font, Component.translatable("exile_core.alchemy.scheme.sludge"), (int) cx, (int) cy - 4, 0xFF6A3A1A);
        } else {
            int[] c = v.curdles();
            for (int i = 0; i + CauldronView.CURDLE - 1 < c.length; i += CauldronView.CURDLE) {
                int size = Math.max(6, Math.round(c[i + 3] / 100f * scale * 2));
                if (c[i + 4] == 0) RenderSystem.setShaderColor(1, 1, 1, 0.35f);   // keyed to a reagent this brew lacks
                blitCentred(g, BLOT, cx + c[i] / 100f * scale, cy - c[i + 1] / 100f * scale, size);
                RenderSystem.setShaderColor(1, 1, 1, 1);
            }
            int[] n = v.nodes();
            String[] ids = v.nodeIds();
            String nearest = null;
            float best = Float.MAX_VALUE;
            for (int i = 0, k = 0; i + CauldronView.NODE - 1 < n.length; i += CauldronView.NODE, k++) {
                float nx = cx + n[i] / 100f * scale, ny = cy - n[i + 1] / 100f * scale;
                String effect = k < ids.length ? ids[k] : "";
                int state = n[i + 5];
                if (state == 2 && (t / 5) % 2 == 0) circle(g, nx, ny, ICON * 0.8f, 0xFFC06020, 1);
                blitCentred(g, iconFor(effect, n[i + 4]), nx, ny, ICON);
                if (state == 1) blitCentred(g, SEAL, nx + 4, ny + 4, 7);
                else if (!effect.isEmpty() && remembered.contains(effect)) {   // inked in: you've brewed it before
                    line(g, nx + 3, ny - 5, nx + 4, ny - 4, INK, 1);
                    line(g, nx + 4, ny - 4, nx + 6, ny - 7, INK, 1);
                }
                float d = Mth.square(n[i] / 100f - v.markerX()) + Mth.square(n[i + 1] / 100f - v.markerY());
                if (!effect.isEmpty() && d < best) { best = d; nearest = effect; }
            }
            // the queued path, from the marker, as a solid ink line
            int[] p = v.path();
            float px = cx + v.markerX() * scale, py = cy - v.markerY() * scale;
            for (int i = 0; i + CauldronView.POINT - 1 < p.length; i += CauldronView.POINT) {
                float qx = cx + p[i] / 100f * scale, qy = cy - p[i + 1] / 100f * scale;
                line(g, px, py, qx, qy, INK, 1);
                px = qx;
                py = qy;
            }
            if (p.length >= CauldronView.POINT) blitCentred(g, NIB, px, py, 7);
            if (nearest != null && best < 9f) {
                Component name = Component.translatable("exile_core.alchemy.effect." + nearest);
                g.drawString(mc.font, name, Math.round(cx - mc.font.width(name) / 2f), y0 + SIZE - 16, INK, false);
            }
        }
        SchemeCutaway.draw(g, v, y0, t);
        float bob = Mth.sin((t + delta.getGameTimeDeltaPartialTick(false)) * 0.15f) * 0.8f;
        blitCentred(g, marker(v.base()), cx + v.markerX() * scale, cy - v.markerY() * scale + bob, 11);

        // bellows progress in the top-left corner of the sheet: one pip per pump
        if (v.heat() > 0) {
            int pumps = Math.max(1, v.pumps());
            for (int i = 0; i < pumps; i++) {
                g.fill(x0 + 8 + i * 6, y0 + 8, x0 + 12 + i * 6, y0 + 12, i < v.heat() ? 0xFFE07020 : 0x60301808);
            }
        }
        RenderSystem.disableBlend();
        g.pose().popPose();
    }

    /** The bookmark strip above the sheet: a ribbon and the brew's effects per line. Returns its height. */
    private static int bookmarks(GuiGraphics g, Font font, List<AlchemyMemory.Recipe> marks) {
        int n = Math.min(MAX_MARKS, marks.size()), h = n * 10 + 3;
        g.fill(2, 0, SIZE - 2, h, INK_FAINT);
        g.fill(3, 0, SIZE - 3, h - 1, PARCHMENT);
        for (int i = 0; i < n; i++) {
            int y = 2 + i * 10;
            g.fill(6, y - 1, 9, y + 8, RIBBON);
            StringBuilder name = new StringBuilder();
            for (String e : marks.get(i).card().effectIds()) {
                if (!name.isEmpty()) name.append(" + ");
                name.append(Component.translatable("exile_core.alchemy.effect." + e).getString());
            }
            g.drawString(font, font.plainSubstrByWidth(name.toString(), SIZE - 18), 12, y, INK, false);
        }
        return h + 2;
    }

    /** An effect's own composited icon if the art has one, otherwise its kind's frame. */
    static ResourceLocation iconFor(String effect, int kindOrdinal) {
        ResourceLocation own = effect.isEmpty() ? null : optional(DIR + "effect/" + effect + ".png");
        return own != null ? own : id(DIR + "frame_" + KINDS[Mth.clamp(kindOrdinal, 0, KINDS.length - 1)] + ".png");
    }

    /** The bottle that marks where the brew is: oil makes coatings, every other base draughts and flasks. */
    static ResourceLocation marker(String base) {
        return id(DIR + "marker_" + ("oil".equals(base) ? "coating" : "draught") + ".png");
    }

    private static ResourceLocation optional(String path) {
        return EFFECT_ICONS.computeIfAbsent(path, k -> {
            ResourceLocation rl = id(k);
            return Minecraft.getInstance().getResourceManager().getResource(rl).isPresent() ? rl : null;
        });
    }

    /** Drops the cached effect icons, so a resource reload picks up new art. */
    public static void clearIconCache() { EFFECT_ICONS.clear(); }

    static void blitCentred(GuiGraphics g, ResourceLocation tex, float x, float y, int size) {
        int ix = Math.round(x - size / 2f), iy = Math.round(y - size / 2f);
        g.blit(tex, ix, iy, size, size, 0f, 0f, 16, 16, 16, 16);
    }

    private static void tick(GuiGraphics g, float x, float y, String s, Font font) {
        g.drawString(font, s, Math.round(x - font.width(s) / 2f), Math.round(y - 4), INK, false);
    }

    /** An inked circle; {@code dash} > 1 leaves gaps for a pencilled edge. */
    private static void circle(GuiGraphics g, float cx, float cy, float r, int argb, int dash) {
        int steps = Math.max(24, Math.round(r * 2.2f));
        for (int i = 0; i < steps; i++) {
            if (dash > 1 && (i / dash) % 2 == 1) continue;
            double a = Math.PI * 2 * i / steps;
            dot(g, cx + (float) Math.sin(a) * r, cy - (float) Math.cos(a) * r, argb);
        }
    }

    static void line(GuiGraphics g, float ax, float ay, float bx, float by, int argb, int dash) {
        float len = (float) Math.hypot(bx - ax, by - ay);
        int steps = Math.max(1, Math.round(len));
        for (int i = 0; i <= steps; i++) {
            if (dash > 1 && (i / dash) % 2 == 1) continue;
            dot(g, Mth.lerp(i / (float) steps, ax, bx), Mth.lerp(i / (float) steps, ay, by), argb);
        }
    }

    static void dot(GuiGraphics g, float x, float y, int argb) {
        int ix = Math.round(x), iy = Math.round(y);
        g.fill(ix, iy, ix + 1, iy + 1, argb);
    }
}
