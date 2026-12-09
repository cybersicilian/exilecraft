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
 * filled cauldron, its brew map is held up at the right of the screen on a plain chart (Ian, 2026-12-03, by card), drawn
 * from art fitted to the pixel grid (mock-up {@code docs/media/gui/alchemy-scheme/scheme-fine.png}): every mark at its
 * art's own size, zoomed by a whole number of screen pixels per art pixel, so nothing smears. Under it stands the
 * strip of tools ({@link SchemeTools}): what the pot takes, what you hold, and the next step.
 * The work stays in the world (paddle, ladle, bellows, salts and herbs on the cauldron itself); the scheme is only how
 * you read it, so it never takes the mouse or pauses the game. North on the scheme is north in the world.
 *
 * <p>On the sheet ({@link SchemeSheet}): a bank of cloud outside what you've learned, with a brass pin for each effect
 * still in it; known effects as their medallions, sealed once brewed here and ticked when you've brewed them before;
 * curdles as blots near their true size; the queued path as one ink line, red where it would cross a curdle, with a cross
 * where it ends; and the flask. Potion Craft's
 * conveniences (Ian: "nice to use"): the effect you're steering for shows its field, inked solid once the bellows
 * would brew it; icons nearest the bottle win the room and the ones they would hide shrink to ink dots (#2109); what's in your hand shows as a ghost before you use it ({@link SchemeHand}); the effect the bellows would
 * brew hangs on a parchment tag under the sheet with the bellows' pumps; depth is a glass tube at the left, shown only
 * while it matters ({@link SchemeDepth}, #1219). On a fresh pot your bookmarks for its base hang as tags above (#1220).
 */
public final class SchemeOverlay {
    public static final ResourceLocation LAYER = id("alchemy_scheme");
    private static final String DIR = "textures/alchemy/";
    private static final ResourceLocation SEAL = id(DIR + "seal_small.png"), TAG = id(DIR + "scheme/tag.png");
    private static final ResourceLocation PIN = id(DIR + "scheme/pin.png"), CROSS = id(DIR + "scheme/cross.png");
    /** Curdle blots, drawn at these sizes; each curdle takes the nearest to its true one. */
    private static final int[] BLOTS = {6, 8, 10, 12, 14, 16, 20, 24, 28, 32};
    private static final ResourceLocation[] BLOT = new ResourceLocation[BLOTS.length];
    static {
        for (int i = 0; i < BLOTS.length; i++) BLOT[i] = id(DIR + "scheme/curdle_" + BLOTS[i] + ".png");
    }
    /** Brew kinds in ordinal order, then the blank mark for a node still in fog. */
    private static final String[] KINDS = {"flask", "draught", "coating", "unknown"};
    private static final int ICON = 16, SLUDGE = 0xFF6A3A1A, ASH = 0xFF9A8A6E, ASH_LIT = 0xFFB8AA8E;
    /** The tag sprite (tools/gui/alchemy_scheme/fit.py): its size and the deckled end kept whole each side. */
    static final int TAG_H = 18;
    private static final int TAG_W = 40, TAG_END = 6, PIN_SIZE = 4, CROSS_SIZE = 7;
    /** The chart's room: share of the screen's height and width, radius bounds in chart pixels, and the margin. */
    private static final double ROOM_H = 0.66, ROOM_W = 0.42;
    private static final int MIN_R = 80, MAX_R = 140, MARGIN = 6;
    /** How far the effect tag hangs below the sheet, and the depth tube's room at the left. */
    private static final int TAB_DROP = TAG_H, DEPTH_W = 24;
    /** Bookmarks shown on the strip; the rest wait in the Ledger. */
    private static final int MAX_MARKS = 4;
    /** Map units (squared) within which the nearest known effect is the one the depth tab lines up with. */
    private static final float STEER_NEAR = 9f;
    /** Chart pixels two full icons keep between their centres (a 16 px icon may lap its frame by 3). */
    private static final int CLEAR_GAP = ICON - 3;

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

        // held up at the right, beside the crosshair, as large as the screen allows (Ian, 2026-12-06: "a bit small");
        // zoomed by a whole number of screen pixels per chart pixel, so the fitted art stays crisp
        AlchemyMemory memory = RememberedBrews.latest;
        List<AlchemyMemory.Recipe> marks = v.fresh() ? memory.bookmarks(v.mapId()) : List.of();
        int marksH = marks.isEmpty() ? 0 : Math.min(MAX_MARKS, marks.size()) * (TAG_H + 1) + 2;
        int extraH = marksH + TAB_DROP + SchemeTools.HEIGHT, extraW = DEPTH_W;
        var window = mc.getWindow();
        double gs = window.getGuiScale();
        int n = Math.max(1, Math.min((int) (window.getHeight() * ROOM_H / (SchemeChart.size(MIN_R) + extraH)),
                (int) (window.getWidth() * ROOM_W / (SchemeChart.size(MIN_R) + extraW))));
        int fitH = (int) (window.getHeight() * ROOM_H / n) - extraH, fitW = (int) (window.getWidth() * ROOM_W / n) - extraW;
        int radius = Mth.clamp(Math.min(fitH, fitW) / 2 - SchemeChart.PAD, MIN_R, MAX_R), size = SchemeChart.size(radius);
        float z = (float) (n / gs);
        double left = g.guiWidth() - MARGIN - size * z, top = (g.guiHeight() - (size + extraH) * z) / 2;
        g.pose().pushPose();
        g.pose().translate(Math.round(left * gs) / gs, Math.round(top * gs) / gs, 0);
        g.pose().scale(z, z, 1);

        int x0 = 0, y0 = marks.isEmpty() ? 0 : bookmarks(g, mc.font, marks, x0, 0, size);
        float k = radius / v.outer();
        SchemeChart.Plot p = new SchemeChart.Plot(x0 + size / 2, y0 + size / 2, k);
        Font font = mc.font;

        RenderSystem.enableBlend();
        SchemeSheet.draw(g, x0, y0, radius, Math.min(radius, Math.round(v.clear() * k)),
                v.outer() > v.inner() + 0.01f ? Math.round(v.inner() * k) : 0);
        boolean inField = false;
        if (v.sludge()) {
            Component s = Component.translatable("exile_core.alchemy.scheme.sludge");
            g.drawString(font, s, p.cx() - font.width(s) / 2, p.cy() - 4, SLUDGE, false);
        } else {
            Brew b = brew(g, v, p, memory.effectsOn(v.mapId()), mc);
            inField = b.label != null;
            tab(g, font, v, x0, y0, size, b);
            SchemeDepth.draw(g, v, x0, y0, size, b.steerZ, b.ghost);
        }
        long t = mc.level.getGameTime();
        int bob = Math.round(Mth.sin((t + delta.getGameTimeDeltaPartialTick(false)) * 0.15f));
        String kind = "oil".equals(v.base()) ? "coating" : "draught";   // oil makes coatings, every other base draughts
        int mx = p.x(v.markerX()) - 8, my = p.y(v.markerY()) - 13 + bob;
        g.blit(id(DIR + "marker_" + kind + "_halo.png"), mx, my, 0f, 0f, ICON, ICON, ICON, ICON);
        g.blit(id(DIR + "marker_" + kind + ".png"), mx, my, 0f, 0f, ICON, ICON, ICON, ICON);
        if (!v.sludge()) {
            SchemeTools.draw(g, font, v, mc.player, mc.level, bh.getBlockPos(), x0, y0 + size + TAB_DROP, size, inField);
        }
        RenderSystem.disableBlend();
        g.pose().popPose();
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
        int[] end = new int[2];
        boolean[] queued = {false};
        curdles(g, v, p);   // art first: a blit goes out at once, the managed fills after it
        pins(g, v, p);
        g.drawManaged(() -> {
            field(g, v, p, steering, brewing != null);
            if (v.preview()) {
                queued[0] = path(g, v, p, curdles, end);
                ghost[0] = SchemeHand.draw(g, v, p, curdles, mc.player);
            }
        });
        if (queued[0]) g.blit(CROSS, end[0] - CROSS_SIZE / 2, end[1] - CROSS_SIZE / 2, 0f, 0f, CROSS_SIZE, CROSS_SIZE, CROSS_SIZE, CROSS_SIZE);
        icons(g, v, p, remembered, steering);
        return new Brew(label, labelKind, steerZ, ghost[0]);
    }

    /**
     * Known effects (#2109). Nearest the bottle first, each gets its full icon unless one already placed would hide
     * it; a crowded-out one stays on the map as an inked dot, so the whole map still shows where every known effect
     * lies while the icons around the bottle all read. The one being steered for always gets its icon. Icons draw
     * farthest first, so what overlaps at the edges lies under the nearer ones.
     */
    private static void icons(GuiGraphics g, CauldronView v, SchemeChart.Plot p, Set<String> remembered, int steering) {
        int[] n = v.nodes();
        String[] ids = v.nodeIds();
        List<Integer> known = new ArrayList<>();
        for (int i = 0, k = 0; i + CauldronView.NODE - 1 < n.length; i += CauldronView.NODE, k++) {
            if (k < ids.length && !ids[k].isEmpty()) known.add(k);
        }
        Comparator<Integer> near = Comparator.comparingDouble((Integer k) -> Math.hypot(
                n[k * CauldronView.NODE] / 100f - v.markerX(), n[k * CauldronView.NODE + 1] / 100f - v.markerY()));
        known.sort(near);
        if (steering >= 0 && known.remove((Integer) (steering / CauldronView.NODE))) known.addFirst(steering / CauldronView.NODE);
        List<Integer> placed = new ArrayList<>();
        for (int k : known) {
            int i = k * CauldronView.NODE, x = p.x(n[i] / 100f), y = p.y(n[i + 1] / 100f);
            boolean free = true;
            for (int o : placed) {
                int j = o * CauldronView.NODE;
                if (Math.max(Math.abs(p.x(n[j] / 100f) - x), Math.abs(p.y(n[j + 1] / 100f) - y)) < CLEAR_GAP) {
                    free = false;
                    break;
                }
            }
            if (free) placed.add(k);
            else dot(g, x, y);
        }
        placed.sort(near.reversed());
        for (int k : placed) {
            int i = k * CauldronView.NODE, x = p.x(n[i] / 100f), y = p.y(n[i + 1] / 100f);
            g.blit(iconFor(ids[k], n[i + 4]), x - 8, y - 8, 0f, 0f, ICON, ICON, ICON, ICON);
            if (n[i + 5] == 1) g.blit(SEAL, x + 2, y + 2, 0f, 0f, 8, 8, 8, 8);
            else if (remembered.contains(ids[k])) tick(g, x + 6, y - 4);   // inked in: you've brewed it before
        }
    }

    /** A known effect crowded out by nearer icons: an ink dot on a speck of paper. */
    private static void dot(GuiGraphics g, int x, int y) {
        g.fill(x - 2, y - 2, x + 2, y + 2, SchemeChart.PAPER);
        g.fill(x - 1, y - 1, x + 1, y + 1, SchemeChart.INK);
    }

    /** Curdle blots at the drawn size nearest their true one; faint when keyed to a reagent this brew lacks. */
    private static void curdles(GuiGraphics g, CauldronView v, SchemeChart.Plot p) {
        int[] c = v.curdles();
        for (int i = 0; i + CauldronView.CURDLE - 1 < c.length; i += CauldronView.CURDLE) {
            int across = Math.round(2 * c[i + 3] / 100f * p.k()), b = 0;
            for (int j = 1; j < BLOTS.length; j++) if (Math.abs(BLOTS[j] - across) < Math.abs(BLOTS[b] - across)) b = j;
            int n = BLOTS[b];
            boolean live = c[i + 4] != 0;
            if (!live) RenderSystem.setShaderColor(1f, 1f, 1f, 0.35f);
            g.blit(BLOT[b], p.x(c[i] / 100f) - n / 2, p.y(c[i + 1] / 100f) - n / 2, 0f, 0f, n, n, n, n);
            if (!live) RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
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

    /** A brass pin for each effect still in fog: something is there, not what. */
    private static void pins(GuiGraphics g, CauldronView v, SchemeChart.Plot p) {
        int[] n = v.nodes();
        String[] ids = v.nodeIds();
        for (int i = 0, k = 0; i + CauldronView.NODE - 1 < n.length; i += CauldronView.NODE, k++) {
            if (k < ids.length && !ids[k].isEmpty()) continue;
            g.blit(PIN, p.x(n[i] / 100f) - PIN_SIZE / 2, p.y(n[i + 1] / 100f) - PIN_SIZE / 2, 0f, 0f,
                    PIN_SIZE, PIN_SIZE, PIN_SIZE, PIN_SIZE);
        }
    }

    /** The queued path from the bottle, one ink line, red where it would cross a curdle; {@code end} gets where it ends. */
    private static boolean path(GuiGraphics g, CauldronView v, SchemeChart.Plot p, SchemeHand.Curdles curdles, int[] end) {
        Vec3 at = new Vec3(v.markerX(), v.markerY(), v.markerZ());
        List<Vec3> pts = SchemeHand.path(v);
        for (Vec3 q : pts) {
            SchemeChart.line(g, p.x((float) at.x()), p.y((float) at.y()), p.x((float) q.x()), p.y((float) q.y()),
                    curdles.ink(at, q, SchemeChart.INK), 1);
            at = q;
        }
        end[0] = p.x((float) at.x());
        end[1] = p.y((float) at.y());
        return !pts.isEmpty();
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

    /** A parchment tag w wide: the drawn tag's deckled ends kept whole, its middle tiled. */
    static void tag(GuiGraphics g, int x, int y, int w) {
        int mid = TAG_W - 2 * TAG_END;
        g.blit(TAG, x, y, 0f, 0f, TAG_END, TAG_H, TAG_W, TAG_H);
        for (int at = x + TAG_END; at < x + w - TAG_END; at += mid) {
            g.blit(TAG, at, y, TAG_END, 0f, Math.min(mid, x + w - TAG_END - at), TAG_H, TAG_W, TAG_H);
        }
        g.blit(TAG, x + w - TAG_END, y, TAG_W - TAG_END, 0f, TAG_END, TAG_H, TAG_W, TAG_H);
    }

    /** The tag under the sheet: the effect the bellows would brew (icon and name) and the pumps it has had, as embers. */
    private static void tab(GuiGraphics g, Font font, CauldronView v, int x0, int y0, int size, Brew b) {
        int pips = v.heat() > 0 ? Math.max(1, v.pumps()) : 0;
        if (b.label == null && pips == 0) return;
        Component name = b.label == null ? null : Component.translatable("exile_core.alchemy.effect." + b.label);
        int w = 16 + (name != null ? ICON + 4 + font.width(name) : 0) + (pips > 0 ? (name != null ? 6 : 0) + pips * 6 - 2 : 0);
        int tx = x0 + (size - w) / 2, ty = y0 + size - 4, x = tx + 8, mid = ty + TAG_H / 2;
        tag(g, tx, ty, w);
        if (name != null) {
            g.blit(iconFor(b.label, b.labelKind), x, mid - ICON / 2, 0f, 0f, ICON, ICON, ICON, ICON);
            g.drawString(font, name, x + ICON + 4, mid - 4, SchemeChart.INK, false);
            x += ICON + 4 + font.width(name) + 6;
        }
        for (int i = 0; i < pips; i++) {   // lit embers for the pumps that took, ash for the rest
            boolean lit = i < v.heat();
            int px = x + i * 6;
            g.fill(px, mid - 2, px + 4, mid + 2, lit ? SchemeChart.EMBER_DARK : ASH);
            g.fill(px + 1, mid - 1, px + 3, mid + 1, lit ? SchemeChart.EMBER : ASH_LIT);
            if (lit) g.fill(px + 1, mid - 1, px + 2, mid, SchemeChart.GLINT);
        }
    }

    /** The bookmarks above the sheet, a tag each: the brew's effects as icons, then their names. Returns their height. */
    private static int bookmarks(GuiGraphics g, Font font, List<AlchemyMemory.Recipe> marks, int x0, int y, int size) {
        int n = Math.min(MAX_MARKS, marks.size()), row = TAG_H + 1;
        for (int i = 0; i < n; i++) {
            int ry = y + i * row, x = x0 + 8, mid = ry + TAG_H / 2;
            tag(g, x0, ry, size);
            StringBuilder names = new StringBuilder();
            for (String e : marks.get(i).card().effectIds()) {
                g.blit(iconFor(e, 1), x, mid - ICON / 2, 0f, 0f, ICON, ICON, ICON, ICON);
                x += ICON + 1;
                if (!names.isEmpty()) names.append(" + ");
                names.append(Component.translatable("exile_core.alchemy.effect." + e).getString());
            }
            int room = x0 + size - 8 - (x + 3);
            if (room > 12) g.drawString(font, font.plainSubstrByWidth(names.toString(), room), x + 3, mid - 4, SchemeChart.INK, false);
        }
        return n * row + 2;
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

    /** Drops the cached effect icons and the baked sheet, so a resource reload picks up new art. */
    public static void clearIconCache() {
        ICONS.clear();
        SchemeSheet.invalidate();
    }
}
