package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile.rules.survey.Readings.Instrument;
import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.geo.GeoFrames;
import com.cybersicilian.exile_core.geo.GeoText;
import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.places.PlaceSync;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The compass bar: needs a compass, carried or worn (Ian, 2026-12-02: "needs a compass, place names do show up
 * regardless, and a gps gets you coordinates"). A thin gilt line across the top of the screen shows which way you face, as a compass card unrolled (the dusk look,
 * 2026-12-02). Cardinals are letters (north in red, as on the needle), the points between are ticks, and the places you
 * have found nearby (villages, landmarks) and the Foundry are pips along it, fading toward the ends. Under it, the location tag names the region
 * you're in and the river or lake you're standing in; it shows for a few seconds when you arrive somewhere, then fades
 * (Ian, 2026-12-01: "it should show briefly"), compass or not. A GPS writes your coordinates under the line. Outside the overworld the card swings about, as a compass does there,
 * and marks nothing.
 *
 * Words on the HUD are against the pack's rule (docs/feedback.md); the location tag is Ian's exception (2026-11-29).
 */
public final class CompassBar {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "compass_bar");

    private static final int WIDTH = 182; // the hotbar's width
    private static final int HEIGHT = 11;
    private static final float SPAN = 100; // degrees from the centre to either end
    private static final String[] POINTS = {"N", "", "E", "", "S", "", "W", ""};
    private static final int LINE = 9; // the gilt line's place, under the letters
    private static final int SHADE = 0x0A0705;
    private static final int GILT = 0xC9A45A;
    private static final int GOLD = 0xFFF0D58E;
    private static final int TAG = 0xFFEADFB8;
    private static final int WATER = 0xFF9CC4E4;
    private static final int BY = 0xFFB8B0A0;
    /** How long the tag shows on arriving somewhere, and how long it takes to fade. */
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
        int x0 = (g.guiWidth() - WIDTH) / 2;
        int y0 = 3 + bossBars(mc) * 19;
        int cx = x0 + WIDTH / 2;
        boolean compass = Survey.carries(player, Instrument.COMPASS);
        if (compass) {
            bar(g, mc, player, delta, x0, y0);
        }
        int y = compass ? y0 + HEIGHT + 4 : y0;
        if (coordinates(g, mc.font, player, cx, y)) {
            y += 10;
        }
        float fade = brief();
        if (fade > 0) {
            tag(g, mc.font, PlaceSync.current(), cx, y, fade);
        }
    }

    /** A GPS's fix, under the line: latitude and longitude, anywhere on the globe. */
    private static boolean coordinates(GuiGraphics g, Font font, LocalPlayer player, int cx, int y) {
        Geo.Frame frame = GeoFrames.client(player.level().dimension().location());
        if (frame == null || !Survey.carries(player, Instrument.GPS)) {
            return false;
        }
        GeoText.Parts p = GeoText.parts(frame, player.getX(), player.getY(), player.getZ(), GeoText.PLACE, 0);
        String fix = p.first() + "  " + p.second();
        g.drawString(font, fix, cx - font.width(fix) / 2, y, TAG, true);
        return true;
    }

    /** The unrolled card. */
    private static void bar(GuiGraphics g, Minecraft mc, LocalPlayer player, DeltaTracker delta, int x0, int y0) {
        float facing = Mth.wrapDegrees(player.getViewYRot(delta.getGameTimeDeltaPartialTick(true)) + 180); // 0 = north
        if (!mc.level.dimensionType().natural()) {
            long t = mc.level.getGameTime();
            facing += (float) (Math.sin(t * 0.05) * 140 + Math.sin(t * 0.13) * 60); // no north here
        }
        int line = y0 + LINE;
        g.fill(x0, line + 1, x0 + WIDTH, line + 2, 0x78 << 24 | SHADE);
        g.fill(x0, line, x0 + WIDTH, line + 1, 0xC8 << 24 | GILT);
        diamond(g, x0 - 1, line, 1, 0xFF << 24 | GILT);
        diamond(g, x0 + WIDTH, line, 1, 0xFF << 24 | GILT);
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
                g.drawString(font, p, x - font.width(p) / 2 + 1, y0, alpha << 24 | colour, true);
            } else {
                int h = deg % 45 == 0 ? 4 : 2;
                g.fill(x, line - h, x + 1, line, alpha << 24 | GILT);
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
                pip(g, column(x0, rel), y0 + HEIGHT / 2 - 1, m.kind(), fade(rel));
            }
        }
        // The lubber mark: where you face, a gold diamond on the line.
        int cx = x0 + WIDTH / 2;
        diamond(g, cx, line, 2, 0xFF << 24 | SHADE);
        diamond(g, cx, line, 1, GOLD);
    }

    /** How much of the tag shows (1 full, 0 none): a few seconds after arriving somewhere, then fading. */
    private static float brief() {
        long since = System.currentTimeMillis() - PlaceSync.arrivedAt();
        return since < BRIEF_MS ? 1f : Math.max(0f, 1f - (since - BRIEF_MS) / (float) FADE_MS);
    }

    /**
     * The location tag, innermost place first: the building you stand in, the village or landmark (if any) or else the
     * region, and beneath it, smaller, whose the building is, what it all lies in and the water you're on, and for a few seconds after the name
     * changes, who discovered it first on the server. It brightens for a moment when a name changes; fade (1 = full)
     * dims it all as it goes.
     */
    private static void tag(GuiGraphics g, Font font, PlaceSync here, int cx, int y, float fade) {
        PlaceSync.Building in = here.building();
        String top = !in.none() ? in.what().getString() : !here.place().isEmpty() ? here.place() : here.region();
        if (top.isEmpty()) {
            return;
        }
        String under = String.join(" \u00b7 ", java.util.stream.Stream.of(in.none() ? "" : here.place(),
                        in.none() && here.place().isEmpty() ? "" : here.region(), here.water())
                .filter(s -> !s.isEmpty()).toList());
        long since = System.currentTimeMillis() - PlaceSync.changedAt();
        float bright = since < 600 ? since / 600f : since < 6000 ? 1f : Math.max(0.7f, 1f - (since - 6000) / 3000f);
        int alpha = Math.max(8, (int) (bright * fade * 255)) << 24;
        g.drawString(font, top, cx - font.width(top) / 2, y, alpha | (TAG & 0xFFFFFF), true);
        int line = y + 10;
        if (!in.none()) {
            small(g, font, in.owner().getString(), cx, line, alpha | (TAG & 0xFFFFFF));
            line += 8;
        }
        if (!under.isEmpty()) {
            small(g, font, under, cx, line, alpha | (WATER & 0xFFFFFF));
            line += 8;
        }
        if (!here.by().isEmpty() && since < 9000) { // who found it first, while the name is fresh
            String by = net.minecraft.network.chat.Component.translatable("exile_wilderness.discovered_by", here.by()).getString();
            small(g, font, by, cx, line, alpha | (BY & 0xFFFFFF));
        }
    }

    /** A centred line of the tag's small print. */
    private static void small(GuiGraphics g, Font font, String text, int cx, int y, int argb) {
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(0.75f, 0.75f, 1);
        g.drawString(font, text, -font.width(text) / 2, 0, argb, true);
        g.pose().popPose();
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

    private static void diamond(GuiGraphics g, int cx, int cy, int r, int argb) {
        for (int d = -r; d <= r; d++) {
            int half = r - Math.abs(d);
            g.fill(cx - half, cy + d, cx + half + 1, cy + d + 1, argb);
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
