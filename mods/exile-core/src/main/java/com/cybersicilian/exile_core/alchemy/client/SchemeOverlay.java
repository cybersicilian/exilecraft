package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile.rules.alchemy.AlchemyMemory;
import com.cybersicilian.exile.rules.alchemy.Vec3;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity;
import com.cybersicilian.exile_core.alchemy.CauldronView;
import com.cybersicilian.exile_core.alchemy.RememberedBrews;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.Comparator;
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
 * The alchemist's scheme (Ian, 28 Nov 2026: "a piece of paper and a scheme much like Potion Craft"). While you look at a
 * filled cauldron, its brew map is held up in the top-right corner on a plain chart (Ian, 2026-12-03, by card; mock-up in
 * {@code docs/media/gui/alchemy-scheme/}): every mark at its art's own size and words at the GUI's, so nothing smears.
 * The work stays in the world (paddle, ladle, bellows, salts and herbs on the cauldron itself); the scheme is only how
 * you read it, so it never takes the mouse or pauses the game. North on the scheme is north in the world.
 *
 * <p>On the sheet ({@link SchemeChart}): the fog hatched outside what you've learned, with a pin prick for each effect
 * still in it; known effects as their icons, sealed once brewed here and ticked when you've brewed them before; curdles
 * at their true size; the queued path as one ink line, red where it would cross a curdle; and the bottle. Potion Craft's
 * conveniences (Ian: "nice to use"): the effect you're steering for shows its field, inked solid once the bellows
 * would brew it; icons nearest the bottle lie on top; what's in your hand shows as a ghost before you use it ({@link SchemeHand}); the effect the bellows would
 * brew hangs on a tab under the sheet with the bellows' pumps; depth slides out on a tab at the left only while it
 * matters ({@link SchemeDepth}, #1219). On a fresh pot your bookmarks for its base sit above the sheet (#1220).
 */
public final class SchemeOverlay {
    public static final ResourceLocation LAYER = id("alchemy_scheme");
    private static final String DIR = "textures/alchemy/";
    private static final ResourceLocation SEAL = id(DIR + "seal_small.png");
    /** Brew kinds in ordinal order, then the blank mark for a node still in fog. */
    private static final String[] KINDS = {"flask", "draught", "coating", "unknown"};
    private static final int ICON = 16, TAB = 19, RIBBON = 0xFF8A2A1A, PRICK = 0xAA3B2414, SLUDGE = 0xFF6A3A1A;
    private static final int CURDLE_FILL = 0x508A2A1A, CURDLE_FAINT = 0x288A2A1A;
    /** Bookmarks shown on the strip; the rest wait in the Ledger. */
    private static final int MAX_MARKS = 4;
    /** Map units (squared) within which the nearest known effect is the one the depth tab lines up with. */
    private static final float STEER_NEAR = 9f;

    private static final Map<String, ResourceLocation> ICONS = new HashMap<>();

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

        // held up in the top-right corner, clear of the hand and the hotbar; whole pixels, never scaled
        int radius = Mth.clamp(Math.round(g.guiHeight() * 0.24f), 64, 110), size = SchemeChart.size(radius);
        int x0 = g.guiWidth() - size - 8;
        AlchemyMemory memory = RememberedBrews.latest;
        List<AlchemyMemory.Recipe> marks = v.fresh() ? memory.bookmarks(v.mapId()) : List.of();
        int y0 = 8 + (marks.isEmpty() ? 0 : bookmarks(g, mc.font, marks, x0, 8, size));
        float k = radius / v.outer();
        SchemeChart.Plot p = new SchemeChart.Plot(x0 + size / 2, y0 + size / 2, k);
        Font font = mc.font;

        RenderSystem.enableBlend();
        SchemeChart.sheet(g, x0, y0, radius, Math.min(radius, Math.round(v.clear() * k)),
                v.outer() > v.inner() + 0.01f ? Math.round(v.inner() * k) : 0);
        g.drawString(font, "N", p.cx() - font.width("N") / 2, p.cy() - radius - 4, SchemeChart.INK, false);
        if (v.sludge()) {
            Component s = Component.translatable("exile_core.alchemy.scheme.sludge");
            g.drawString(font, s, p.cx() - font.width(s) / 2, p.cy() - 4, SLUDGE, false);
        } else {
            Brew b = brew(g, v, p, memory.effectsOn(v.mapId()), mc);
            tab(g, font, v, x0, y0, size, b);
            SchemeDepth.draw(g, v, x0, y0, size, b.steerZ, b.ghost);
        }
        long t = mc.level.getGameTime();
        int bob = Math.round(Mth.sin((t + delta.getGameTimeDeltaPartialTick(false)) * 0.15f));
        String kind = "oil".equals(v.base()) ? "coating" : "draught";   // oil makes coatings, every other base draughts
        int mx = p.x(v.markerX()) - 8, my = p.y(v.markerY()) - 13 + bob;
        g.blit(id(DIR + "marker_" + kind + "_halo.png"), mx, my, 0f, 0f, ICON, ICON, ICON, ICON);
        g.blit(id(DIR + "marker_" + kind + ".png"), mx, my, 0f, 0f, ICON, ICON, ICON, ICON);
        RenderSystem.disableBlend();
    }

    /** What the brew drawing found: the effect to name, the depth to steer for, the hand's ghost. */
    private record Brew(String label, int labelKind, float steerZ, Vec3 ghost) {}

    private static Brew brew(GuiGraphics g, CauldronView v, SchemeChart.Plot p, Set<String> remembered, Minecraft mc) {
        int[] n = v.nodes();
        String[] ids = v.nodeIds();
        String label = null;
        int labelKind = 0, steer = -1;
        float best = Float.MAX_VALUE, nearest = STEER_NEAR;
        for (int i = 0, k = 0; i + CauldronView.NODE - 1 < n.length; i += CauldronView.NODE, k++) {
            String effect = k < ids.length ? ids[k] : "";
            int state = n[i + 5];
            // named only when the bellows would brew it now: something is in, and the marker sits in its field,
            // depth too (a node under the centre at depth 5 is not in plain water)
            float d = Mth.square(n[i] / 100f - v.markerX()) + Mth.square(n[i + 1] / 100f - v.markerY())
                    + Mth.square(n[i + 2] / 100f - v.markerZ());
            if (!v.fresh() && !effect.isEmpty() && state != 1 && d <=Mth.square(n[i + 3] / 100f) && d < best) {
                best = d;
                label = effect;
                labelKind = n[i + 4];
            }
            float plan = Mth.square(n[i] / 100f - v.markerX()) + Mth.square(n[i + 1] / 100f - v.markerY());
            if (!effect.isEmpty() && state != 1 && plan < nearest) {
                nearest = plan;
                steer = i;
            }
        }
        if (label != null) {   // the depth to line up with is the one being brewed
            for (int i = 0, k = 0; i + CauldronView.NODE - 1 < n.length; i += CauldronView.NODE, k++) {
                if (k < ids.length && ids[k].equals(label)) steer = i;
            }
        }
        float steerZ = steer < 0 ? Float.NaN : n[steer + 2] / 100f;
        String brewing = label;
        Vec3[] ghost = new Vec3[1];
        SchemeHand.Curdles curdles = new SchemeHand.Curdles(v.curdles(), p);
        int steering = steer;
        g.drawManaged(() -> {
            curdles(g, v, p);
            field(g, v, p, steering, brewing != null);
            pricks(g, v, p);
            if (v.preview()) {
                path(g, v, p, curdles);
                ghost[0] = SchemeHand.draw(g, v, p, curdles, mc.player);
            }
        });
        // known effects, farthest from the bottle first, so where it is stays on top when icons crowd
        List<Integer> known = new ArrayList<>();
        for (int i = 0, k = 0; i + CauldronView.NODE - 1 < n.length; i += CauldronView.NODE, k++) {
            if (k < ids.length && !ids[k].isEmpty()) known.add(k);
        }
        known.sort(Comparator.comparingDouble((Integer k) -> -Math.hypot(n[k * CauldronView.NODE] / 100f - v.markerX(),
                n[k * CauldronView.NODE + 1] / 100f - v.markerY())));
        for (int k : known) {
            int i = k * CauldronView.NODE, x = p.x(n[i] / 100f), y = p.y(n[i + 1] / 100f);
            g.blit(iconFor(ids[k], n[i + 4]), x - 8, y - 8, 0f, 0f, ICON, ICON, ICON, ICON);
            if (n[i + 5] == 1) g.blit(SEAL, x + 2, y + 2, 0f, 0f, 8, 8, 8, 8);
            else if (remembered.contains(ids[k])) tick(g, x + 6, y - 4);   // inked in: you've brewed it before
        }
        return new Brew(label, labelKind, steerZ, ghost[0]);
    }

    /** Curdle patches at their true size; faint when keyed to a reagent this brew lacks. */
    private static void curdles(GuiGraphics g, CauldronView v, SchemeChart.Plot p) {
        int[] c = v.curdles();
        for (int i = 0; i + CauldronView.CURDLE - 1 < c.length; i += CauldronView.CURDLE) {
            boolean live = c[i + 4] != 0;
            SchemeChart.disc(g, p.x(c[i] / 100f), p.y(c[i + 1] / 100f), c[i + 3] / 100f * p.k(),
                    live ? CURDLE_FILL : CURDLE_FAINT, live ? SchemeChart.CURDLE : CURDLE_FILL);
        }
    }

    /**
     * The field of the effect being steered for (Potion Craft's circle; fields overlap too much to draw them all): dashed
     * while the bottle is outside it, inked solid once the bellows would brew it, in ember while they heat it.
     */
    private static void field(GuiGraphics g, CauldronView v, SchemeChart.Plot p, int i, boolean inside) {
        if (i < 0) return;
        int[] n = v.nodes();
        int argb = n[i + 5] == 2 ? SchemeChart.EMBER : inside ? SchemeChart.INK : SchemeChart.INK_FAINT;
        SchemeChart.ring(g, p.x(n[i] / 100f), p.y(n[i + 1] / 100f), Math.round(n[i + 3] / 100f * p.k()), argb,
                inside || n[i + 5] == 2 ? 1 : 2);
    }

    /** A pin prick for each effect still in fog: something is there, not what. */
    private static void pricks(GuiGraphics g, CauldronView v, SchemeChart.Plot p) {
        int[] n = v.nodes();
        String[] ids = v.nodeIds();
        for (int i = 0, k = 0; i + CauldronView.NODE - 1 < n.length; i += CauldronView.NODE, k++) {
            if (k < ids.length && !ids[k].isEmpty()) continue;
            int x = p.x(n[i] / 100f), y = p.y(n[i + 1] / 100f);
            g.fill(x - 2, y - 2, x + 2, y + 2, SchemeChart.PAPER);
            g.fill(x - 1, y - 1, x + 1, y + 1, PRICK);
        }
    }

    /** The queued path from the bottle, one ink line, red where it would cross a curdle, a dot where it ends. */
    private static void path(GuiGraphics g, CauldronView v, SchemeChart.Plot p, SchemeHand.Curdles curdles) {
        Vec3 at = new Vec3(v.markerX(), v.markerY(), v.markerZ());
        List<Vec3> pts = SchemeHand.path(v);
        for (Vec3 q : pts) {
            SchemeChart.line(g, p.x((float) at.x()), p.y((float) at.y()), p.x((float) q.x()), p.y((float) q.y()),
                    curdles.ink(at, q, SchemeChart.INK), 1);
            at = q;
        }
        if (!pts.isEmpty()) g.fill(p.x((float) at.x()) - 1, p.y((float) at.y()) - 1, p.x((float) at.x()) + 2,
                p.y((float) at.y()) + 2, SchemeChart.INK);
    }

    /** A small inked tick, on a speck of paper so it reads over the icon's frame. */
    private static void tick(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 4, x + 6, y + 2, SchemeChart.PAPER);
        g.fill(x, y - 1, x + 1, y, SchemeChart.INK);
        g.fill(x + 1, y, x + 2, y + 1, SchemeChart.INK);
        g.fill(x + 2, y - 1, x + 3, y, SchemeChart.INK);
        g.fill(x + 3, y - 2, x + 4, y - 1, SchemeChart.INK);
        g.fill(x + 4, y - 3, x + 5, y - 2, SchemeChart.INK);
    }

    /** The tab under the sheet: the effect the bellows would brew (icon and name) and the pumps it has had. */
    private static void tab(GuiGraphics g, Font font, CauldronView v, int x0, int y0, int size, Brew b) {
        int pips = v.heat() > 0 ? Math.max(1, v.pumps()) : 0;
        if (b.label == null && pips == 0) return;
        Component name = b.label == null ? null : Component.translatable("exile_core.alchemy.effect." + b.label);
        int w = 6 + (name != null ? ICON + 4 + font.width(name) : 0) + (pips > 0 ? (name != null ? 6 : 0) + pips * 5 - 2 : 0);
        int tx = x0 + (size - w) / 2, ty = y0 + size - 1, x = tx + 3;
        g.fill(tx, ty, tx + w, ty + TAB, SchemeChart.INK);
        g.fill(tx + 1, ty, tx + w - 1, ty + TAB - 1, SchemeChart.PAPER);
        if (name != null) {
            g.blit(iconFor(b.label, b.labelKind), x, ty + 1, 0f, 0f, ICON, ICON, ICON, ICON);
            g.drawString(font, name, x + ICON + 4, ty + 5, SchemeChart.INK, false);
            x += ICON + 4 + font.width(name) + 6;
        }
        for (int i = 0; i < pips; i++) {
            g.fill(x + i * 5, ty + 7, x + i * 5 + 3, ty + 10, i < v.heat() ? SchemeChart.EMBER : 0x403B2414);
        }
    }

    /** The bookmark strip above the sheet: a ribbon, the brew's effects as icons, then their names. Returns its height. */
    private static int bookmarks(GuiGraphics g, Font font, List<AlchemyMemory.Recipe> marks, int x0, int y, int size) {
        int n = Math.min(MAX_MARKS, marks.size()), row = ICON + 2, h = n * row + 4;
        g.fill(x0, y, x0 + size, y + h, SchemeChart.INK);
        g.fill(x0 + 1, y + 1, x0 + size - 1, y + h - 1, SchemeChart.PAPER);
        for (int i = 0; i < n; i++) {
            int ry = y + 2 + i * row, x = x0 + 12;
            g.fill(x0 + 5, ry, x0 + 8, ry + ICON, RIBBON);
            StringBuilder names = new StringBuilder();
            for (String e : marks.get(i).card().effectIds()) {
                g.blit(iconFor(e, 1), x, ry + 1, 0f, 0f, ICON, ICON, ICON, ICON);
                x += ICON + 1;
                if (!names.isEmpty()) names.append(" + ");
                names.append(Component.translatable("exile_core.alchemy.effect." + e).getString());
            }
            int room = x0 + size - 5 - (x + 3);
            if (room > 12) g.drawString(font, font.plainSubstrByWidth(names.toString(), room), x + 3, ry + 5, SchemeChart.INK, false);
        }
        return h + 3;
    }

    /** An effect's own icon if the art has one, otherwise its kind's frame. */
    static ResourceLocation iconFor(String effect, int kindOrdinal) {
        ResourceLocation own = effect.isEmpty() ? null : optional(DIR + "effect/" + effect + ".png");
        return own != null ? own : id(DIR + "frame_" + KINDS[Mth.clamp(kindOrdinal, 0, KINDS.length - 1)] + ".png");
    }

    private static ResourceLocation optional(String path) {
        return ICONS.computeIfAbsent(path, k -> {
            ResourceLocation rl = id(k);
            return Minecraft.getInstance().getResourceManager().getResource(rl).isPresent() ? rl : null;
        });
    }

    /** Drops the cached effect icons, so a resource reload picks up new art. */
    public static void clearIconCache() { ICONS.clear(); }
}
