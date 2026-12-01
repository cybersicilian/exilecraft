package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.places.PlaceSync;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;

/**
 * The compass bar: while you carry a compass, a strip across the top of the screen shows which way you face, as a
 * compass card unrolled. Cardinals are letters (north in red, as on the needle), the points between are ticks, and the
 * places you have found nearby (villages, landmarks) and the Foundry are pips along it, fading toward the ends. Under
 * it, the location tag names the region you're in and the river or lake you're standing in. Outside the overworld the
 * card swings about, as a compass does there, and marks nothing. Without a compass there is no card, but the tag alone
 * shows for a few seconds when you arrive somewhere, then fades (Ian, 2026-12-01: "it should show briefly").
 *
 * Words on the HUD are against the pack's rule (docs/feedback.md); the location tag is Ian's exception (2026-11-29).
 */
public final class CompassBar {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "compass_bar");
    /** Items that show the bar when carried anywhere in the inventory. */
    public static final TagKey<Item> SHOWS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "shows_compass_bar"));

    private static final int WIDTH = 182; // the hotbar's width
    private static final int HEIGHT = 11;
    private static final float SPAN = 100; // degrees from the centre to either end
    private static final String[] POINTS = {"N", "", "E", "", "S", "", "W", ""};
    private static final int FRAME = 0xFF2A1E12;
    private static final int CARD = 0xB0140E08;
    private static final int TICK = 0xFFB8A888;
    private static final int GOLD = 0xFFE8C66A;
    private static final int TAG = 0xFFEADFB8;
    private static final int WATER = 0xFF9CC4E4;
    private static final int BY = 0xFFB8B0A0;
    /** Without a compass: how long the tag shows on arriving somewhere, and how long it takes to fade. */
    private static final long BRIEF_MS = 4000;
    private static final long FADE_MS = 1500;

    private CompassBar() {
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.options.hideGui || player == null || mc.level == null) {
            return;
        }
        if (!player.getInventory().contains(SHOWS)) {
            brief(g, mc);
            return;
        }
        float facing = Mth.wrapDegrees(player.getViewYRot(delta.getGameTimeDeltaPartialTick(true)) + 180); // 0 = north
        if (!mc.level.dimensionType().natural()) {
            long t = mc.level.getGameTime();
            facing += (float) (Math.sin(t * 0.05) * 140 + Math.sin(t * 0.13) * 60); // no north here
        }
        int x0 = (g.guiWidth() - WIDTH) / 2;
        int y0 = 3 + bossBars(mc) * 19;
        g.fill(x0 - 1, y0 - 1, x0 + WIDTH + 1, y0 + HEIGHT + 1, FRAME);
        g.fill(x0, y0, x0 + WIDTH, y0 + HEIGHT, CARD);
        Font font = mc.font;
        for (int deg = 0; deg < 360; deg += 15) {
            float rel = Mth.wrapDegrees(deg - facing);
            if (Math.abs(rel) > SPAN) {
                continue;
            }
            int x = column(x0, rel);
            int alpha = fade(rel);
            if (deg % 45 == 0 && !POINTS[deg / 45].isEmpty()) {
                String p = POINTS[deg / 45];
                int colour = deg == 0 ? 0xE05A48 : 0xF0E8D8;
                g.drawString(font, p, x - font.width(p) / 2 + 1, y0 + 2, alpha << 24 | colour, false);
            } else {
                int h = deg % 45 == 0 ? 5 : 3;
                g.fill(x, y0 + (HEIGHT - h) / 2, x + 1, y0 + (HEIGHT + h) / 2, alpha << 24 | (TICK & 0xFFFFFF));
            }
        }
        PlaceSync here = PlaceSync.current();
        for (PlaceSync.Mark m : here.marks()) {
            double dx = m.x() + 0.5 - player.getX();
            double dz = m.z() + 0.5 - player.getZ();
            if (dx * dx + dz * dz < 64) {
                continue; // standing on it
            }
            float rel = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(dx, -dz)) - facing);
            if (Math.abs(rel) <= SPAN) {
                pip(g, column(x0, rel), y0 + HEIGHT / 2, m.kind(), fade(rel));
            }
        }
        // The lubber line: where you face, a gold notch above and below the card.
        int cx = x0 + WIDTH / 2;
        g.fill(cx - 1, y0 - 2, cx + 2, y0 - 1, GOLD);
        g.fill(cx, y0 - 1, cx + 1, y0 + 1, GOLD);
        g.fill(cx, y0 + HEIGHT - 1, cx + 1, y0 + HEIGHT + 1, GOLD);
        g.fill(cx - 1, y0 + HEIGHT + 1, cx + 2, y0 + HEIGHT + 2, GOLD);
        tag(g, font, here, cx, y0 + HEIGHT + 4, 1f);
    }

    /** No compass: the location tag alone, where it sits under the card, for a few seconds after arriving somewhere. */
    private static void brief(GuiGraphics g, Minecraft mc) {
        long since = System.currentTimeMillis() - PlaceSync.arrivedAt();
        if (since > BRIEF_MS + FADE_MS) {
            return;
        }
        float fade = since < BRIEF_MS ? 1f : 1f - (since - BRIEF_MS) / (float) FADE_MS;
        tag(g, mc.font, PlaceSync.current(), g.guiWidth() / 2, 3 + bossBars(mc) * 19 + HEIGHT + 4, fade);
    }

    /**
     * The location tag, innermost place first: the village or landmark you stand in (if any) or else the region, and
     * beneath it, smaller, what that lies in (the region) and the water you're on, and for a few seconds after the name
     * changes, who discovered it first on the server. It brightens for a moment when a name changes; fade (1 = full)
     * dims it all, for the brief tag that shows without a compass.
     */
    private static void tag(GuiGraphics g, Font font, PlaceSync here, int cx, int y, float fade) {
        String top = !here.place().isEmpty() ? here.place() : here.region();
        if (top.isEmpty()) {
            return;
        }
        String under = String.join(" \u00b7 ", java.util.stream.Stream.of(here.place().isEmpty() ? "" : here.region(), here.water())
                .filter(s -> !s.isEmpty()).toList());
        long since = System.currentTimeMillis() - PlaceSync.changedAt();
        float bright = since < 600 ? since / 600f : since < 6000 ? 1f : Math.max(0.7f, 1f - (since - 6000) / 3000f);
        int alpha = Math.max(8, (int) (bright * fade * 255)) << 24;
        g.drawString(font, top, cx - font.width(top) / 2, y, alpha | (TAG & 0xFFFFFF), true);
        if (!under.isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(cx, y + 10, 0);
            g.pose().scale(0.75f, 0.75f, 1);
            g.drawString(font, under, -font.width(under) / 2, 0, alpha | (WATER & 0xFFFFFF), true);
            g.pose().popPose();
        }
        if (!here.by().isEmpty() && since < 9000) { // who found it first, while the name is fresh
            String by = net.minecraft.network.chat.Component.translatable("exile_wilderness.discovered_by", here.by()).getString();
            g.pose().pushPose();
            g.pose().translate(cx, y + (under.isEmpty() ? 10 : 18), 0);
            g.pose().scale(0.75f, 0.75f, 1);
            g.drawString(font, by, -font.width(by) / 2, 0, alpha | (BY & 0xFFFFFF), true);
            g.pose().popPose();
        }
    }

    /** A place's pip on the card: a little house for a village, a diamond for a landmark, a gold star for the Foundry. */
    private static void pip(GuiGraphics g, int x, int y, String kind, int alpha) {
        int a = alpha << 24;
        switch (kind) {
            case "village" -> {
                int c = a | 0x8FD06A;
                g.fill(x, y - 3, x + 1, y - 2, c);
                g.fill(x - 1, y - 2, x + 2, y - 1, c);
                g.fill(x - 2, y - 1, x + 3, y, c);
                g.fill(x - 1, y, x + 2, y + 3, c);
            }
            case "foundry" -> {
                int c = a | (GOLD & 0xFFFFFF);
                g.fill(x, y - 3, x + 1, y + 4, c);
                g.fill(x - 3, y, x + 4, y + 1, c);
                g.fill(x - 1, y - 1, x + 2, y + 2, c);
            }
            default -> {
                int c = a | 0xE0A050;
                g.fill(x, y - 2, x + 1, y + 3, c);
                g.fill(x - 1, y - 1, x + 2, y + 2, c);
                g.fill(x - 2, y, x + 3, y + 1, c);
            }
        }
    }

    private static int column(int x0, float rel) {
        return x0 + WIDTH / 2 + Math.round(rel / SPAN * (WIDTH / 2f - 4));
    }

    /** Full in the middle, fading over the outer third. */
    private static int fade(float rel) {
        float t = Math.abs(rel) / SPAN;
        return (int) (255 * Mth.clamp((1 - t) * 3, 0.15f, 1));
    }

    /** How many boss bars are showing, so the bar sits under them. */
    private static int bossBars(Minecraft mc) {
        return Math.min(3, mc.gui.getBossOverlay().events.size());
    }
}
