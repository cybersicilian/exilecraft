package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile.rules.sense.Fidelity;
import com.cybersicilian.exile.rules.survey.Readings.Instrument;
import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.api.WantedStars;
import com.cybersicilian.exile_core.geo.GeoFrames;
import com.cybersicilian.exile_core.geo.GeoText;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.ask.QuestPins;
import com.cybersicilian.exile_core.skills.NavigationPerks;
import com.cybersicilian.exile_core.skills.Senses;
import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.dusk.DuskBanner;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.places.PlaceSync;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * The compass bar: needs a compass, carried or worn (Ian, 2026-12-02: "needs a compass, place names do show up
 * regardless, and a gps gets you coordinates"). A thin gilt line across the top of the screen shows which way you face, as a compass card unrolled (the dusk look,
 * 2026-12-02). Cardinals are letters (north in red, as on the needle), the points between are ticks, and the places you
 * have found nearby (villages, landmarks) and the Foundry are pips along it, fading toward the ends. Under it, the location banner names the region
 * you're in and the river or lake you're standing in; it shows for a few seconds when you arrive somewhere, then fades
 * (Ian, 2026-12-01: "it should show briefly"), compass or not. It is a {@link DuskBanner}, the level-up banners' look and
 * their animation (Ian, 2026-12-02: "Location banners should look like the level up banners"). A GPS writes your
 * coordinates under the line. Outside the overworld the card swings about, as a compass does there, and marks nothing.
 * How much the card tells you grows with Navigation ({@link Fidelity}, docs/progression/skills-niche-12.md; Ian,
 * 2026-12-03): untrained it shows the four cardinals and drifts a little; at 20 the half-points and the places you have
 * found; at 45 it holds steady with a tick every 15 degrees; at 70 a near place's pip is brighter than a far one; at 99
 * it holds north in every world. Navigation's perks (Exile Core's {@code NavigationPerks}) add to it: Star Bearing shows the
 * cardinals alone without a compass at night under open sky; Waymark, Back Bearing and Homeward pin your own pip, where
 * you last died and your bed; Lead the Way lends a party leader's level.
 *
 * Words on the HUD are against the pack's rule (docs/feedback.md); the location tag is Ian's exception (2026-11-29).
 */
public final class CompassBar {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "compass_bar");

    private static final int WIDTH = 182; // the hotbar's width
    private static final int HEIGHT = 11;
    private static final float SPAN = 100; // degrees from the centre to either end
    /** How far the server marks found places (PlaceDiscovery's range, before Navigation widens it): far pips dim from here. */
    private static final double REACH = 1024;
    private static final String[] POINTS = {"N", "", "E", "", "S", "", "W", ""};
    private static final int LINE = 9; // the gilt line's place, under the letters
    private static final int SHADE = 0x0A0705;
    private static final int GILT = 0xC9A45A;
    private static final int GOLD = 0xFFF0D58E;
    private static final int TAG = 0xFFEADFB8;
    /** The wanted stars' red. */
    private static final int WANTED = 0xD8503C;
    /** A party member's blue (RGB), on the bar and the minimap. */
    static final int ALLY = 0x6FB0E8;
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
        boolean stars = !compass && starBearing(mc, player);
        if (compass || stars) {
            bar(g, mc, player, delta, x0, y0, stars);
            compass = true; // the card takes its row either way
        }
        int y = compass ? y0 + HEIGHT + 4 : y0;
        if (coordinates(g, mc.font, player, cx, y)) {
            y += 10;
        }
        float fade = brief();
        if (fade > 0) {
            DuskBanner.standing(tag(g, mc.font, PlaceSync.current(), player, cx, y + DuskBanner.CROWN, fade));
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

    /** Star Bearing: night, open sky, and the perk. */
    private static boolean starBearing(Minecraft mc, LocalPlayer player) {
        return mc.level.dimensionType().natural() && mc.level.isNight() && mc.level.canSeeSky(player.blockPosition().above())
                && FightSync.clientHas(NavigationPerks.STAR_BEARING);
    }

    /** The unrolled card; by the stars alone ({@code stars}) only its cardinals, held steady. */
    private static void bar(GuiGraphics g, Minecraft mc, LocalPlayer player, DeltaTracker delta, int x0, int y0, boolean stars) {
        float facing = Mth.wrapDegrees(player.getViewYRot(delta.getGameTimeDeltaPartialTick(true)) + 180); // 0 = north
        int nav = Math.max(Senses.navigation(), NavigationPerks.lent()); // Lead the Way: a leader's eye
        long t = mc.level.getGameTime();
        if (stars) {
            // the sky holds still
        } else if (!mc.level.dimensionType().natural() && !Fidelity.holdsNorth(nav)) {
            facing += (float) (Math.sin(t * 0.05) * 140 + Math.sin(t * 0.13) * 60); // no north here
        } else {
            facing += Fidelity.drift(nav) * (float) (Math.sin(t * 0.021) * 0.7 + Math.sin(t * 0.057) * 0.3); // an unpractised eye
        }
        int line = y0 + LINE;
        g.fill(x0, line + 1, x0 + WIDTH, line + 2, 0x78 << 24 | SHADE);
        g.fill(x0, line, x0 + WIDTH, line + 1, 0xC8 << 24 | GILT);
        diamond(g, x0 - 1, line, 1, 0xFF << 24 | GILT);
        diamond(g, x0 + WIDTH, line, 1, 0xFF << 24 | GILT);
        Font font = mc.font;
        for (int deg = 0; deg < 360; deg += 15) {
            float rel = Mth.wrapDegrees(deg - facing);
            if (Math.abs(rel) > SPAN || deg % (stars ? 90 : Fidelity.tickEvery(nav)) != 0) {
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
        if (stars) {
            lubber(g, x0, line);
            return;
        }
        PlaceSync here = PlaceSync.current();
        for (PlaceSync.Mark m : Fidelity.placesShown(nav) ? here.marks() : List.<PlaceSync.Mark>of()) {
            double dx = m.x() + 0.5 - player.getX();
            double dz = m.z() + 0.5 - player.getZ();
            if (dx * dx + dz * dz < 64) {
                continue; // standing on it
            }
            float rel = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(dx, -dz)) - facing);
            if (Math.abs(rel) <= SPAN) {
                pip(g, column(x0, rel), y0 + HEIGHT / 2 - 1, m.kind(), Math.round(fade(rel) * Fidelity.nearness(nav, Math.sqrt(dx * dx + dz * dz), REACH)));
            }
        }
        // Party members (Exile Core's companies, docs/companies.md): a small blue figure where each stands.
        for (com.cybersicilian.exile_core.company.CompanyNet.Mark m : com.cybersicilian.exile_core.company.client.CompanyClient.marks()) {
            double dx = m.x() - player.getX();
            double dz = m.z() - player.getZ();
            if (dx * dx + dz * dz < 16) {
                continue; // beside you
            }
            float rel = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(dx, -dz)) - facing);
            if (Math.abs(rel) <= SPAN) {
                pip(g, column(x0, rel), y0 + HEIGHT / 2 - 1, "ally", fade(rel));
                if (m.health() >= 0) health(g, column(x0, rel), y0 + HEIGHT / 2 - 6, m.health(), fade(rel));   // Social's Headcount
            }
        }
        // Navigation's own marks: the waymark, where you last died, your bed; and a place somebody pointed you to.
        final float heading = facing; // the lambdas below need a final copy
        NavigationPerks.waymark().ifPresent(m -> own(g, player, x0, y0, heading, m.getX() + 0.5, m.getZ() + 0.5, "waymark"));
        if (FightSync.clientHas(NavigationPerks.BACK_BEARING)) {
            player.getLastDeathLocation().filter(d -> d.dimension() == player.level().dimension())
                    .ifPresent(d -> own(g, player, x0, y0, heading, d.pos().getX() + 0.5, d.pos().getZ() + 0.5, "grave"));
        }
        NavigationPerks.bed().ifPresent(b -> own(g, player, x0, y0, heading, b.getX() + 0.5, b.getZ() + 0.5, "bed"));
        NavigationPerks.lead().ifPresent(l -> own(g, player, x0, y0, heading, l.getX() + 0.5, l.getZ() + 0.5, "lead"));
        // The server grants one active objective to Waymark. Star Bearing returned above.
        QuestPins.Pin job = QuestPins.bearing(player.level().dimension().location());
        if (job != null) own(g, player, x0, y0, heading, job.x() + 0.5, job.z() + 0.5, "quest");
        lubber(g, x0, line);
    }

    /** One of your own marks on the card, unless you stand on it. */
    private static void own(GuiGraphics g, LocalPlayer player, int x0, int y0, float facing, double x, double z, String kind) {
        double dx = x - player.getX(), dz = z - player.getZ();
        if (dx * dx + dz * dz < 16) {
            return;
        }
        float rel = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(dx, -dz)) - facing);
        if (Math.abs(rel) <= SPAN) {
            pip(g, column(x0, rel), y0 + HEIGHT / 2 - 1, kind, fade(rel));
        }
    }

    /** The lubber mark: where you face, a gold diamond on the line. */
    private static void lubber(GuiGraphics g, int x0, int line) {
        int cx = x0 + WIDTH / 2;
        diamond(g, cx, line, 2, 0xFF << 24 | SHADE);
        diamond(g, cx, line, 1, GOLD);
    }

    /** How much of the tag shows (1 full, 0 none): a few seconds after arriving somewhere, then fading. */
    private static float brief() {
        long since = System.currentTimeMillis() - Math.max(PlaceSync.arrivedAt(), WantedStars.changedAt());   // new stars show it again
        return since < BRIEF_MS ? 1f : Math.max(0f, 1f - (since - BRIEF_MS) / (float) FADE_MS);
    }

    /**
     * The location banner, innermost place first: the building you stand in, the village or landmark (if any) or else
     * the region, and beneath it, smaller, whose the building is, what it all lies in and the water you're on, and for a
     * few seconds after the name changes, who discovered it first on the server. Its emblem says what the heading names.
     * The banner plays in when you arrive; a name that changes while it shows settles in afresh. Fade (1 = full) is its
     * going. Returns its bottom. Where the land has recommended levels (#2843; Ian, 2026-12-11: "Yes", levels show
     * without a theodolite) the banner carries them as a badge, crossed swords and the figures ("⚔ 50–200"): a
     * region's ring band in the overworld, a dimension's own band elsewhere. With no place to name, a dimension that
     * has a band heads the banner itself, so walking into it shows its levels once.
     */
    private static int tag(GuiGraphics g, Font font, PlaceSync here, LocalPlayer player, int cx, int y, float fade) {
        PlaceSync.Building in = here.building();
        // Stepping onto a river or lake alone heads the banner with its name, the region under it (#2562).
        boolean water = in.none() && here.place().isEmpty() && !here.water().isEmpty() && PlaceSync.waterLed();
        String top = water ? here.water() : !in.none() ? in.what().getString() : !here.place().isEmpty() ? here.place() : here.region();
        boolean dimension = top.isEmpty() && here.hasLevels();
        if (dimension) {
            top = com.cybersicilian.exile_core.geo.GeoText.dimension(player.level().dimension().location()).getString();
        }
        if (top.isEmpty()) {
            return y;
        }
        String under = water ? here.region() : String.join(" \u00b7 ", Stream.of(in.none() ? "" : here.place(),
                        in.none() && here.place().isEmpty() ? "" : here.region(), here.water())
                .filter(s -> !s.isEmpty()).toList());
        long now = System.currentTimeMillis();
        long since = now - PlaceSync.changedAt();
        List<DuskBanner.Line> lines = new ArrayList<>();
        if (!in.none()) {
            lines.add(new DuskBanner.Line(in.owner(), Dusk.TEXT, true));
        }
        lines.add(new DuskBanner.Line(Component.literal(under), Dusk.TEXT, true));
        if (here.hasLevels()) { // the levels this land is meant for: an icon and its figures, no words
            lines.add(new DuskBanner.Line(Component.literal(levels(here.levelFrom(), here.levelTo())), Dusk.GILT, false));
        }
        if (!water && !here.by().isEmpty() && since < 9000) { // who found it first (the place, not the water), while fresh
            lines.add(new DuskBanner.Line(Component.translatable("exile_wilderness.discovered_by", here.by()), Dusk.MUTED, true));
        }
        int stars = WantedStars.stars();
        if (stars > 0) { // how wanted you are here, GTA style (docs/crime/realm.md): red stars, the rest hollow
            lines.add(new DuskBanner.Line(Component.literal("\u2605".repeat(stars) + "\u2606".repeat(WantedStars.MOST - stars)), WANTED, false));
        }
        String kind = water ? "water" : !in.none() ? "village" : dimension || here.place().isEmpty() ? "region" : nearest(here, player);
        DuskBanner.Banner banner = new DuskBanner.Banner(emblem(kind), Component.literal(top), lines, false);
        long age = now - PlaceSync.arrivedAt();
        return DuskBanner.draw(g, font, banner, cx, y, age, Math.min(age, since), fade);
    }

    /** The level badge: crossed swords, then the band's figures ("⚔ 50–200", or "⚔ 50" for a single level). */
    static String levels(int from, int to) {
        return "\u2694 " + (from == to ? Integer.toString(from) : from + "\u2013" + to);
    }

    /** The kind of the found place nearest you (the one you're in), a landmark if none is near. */
    private static String nearest(PlaceSync here, LocalPlayer player) {
        return here.marks().stream()
                .filter(m -> !"foundry".equals(m.kind()) || player.distanceToSqr(m.x() + 0.5, player.getY(), m.z() + 0.5) < 256 * 256)
                .min(Comparator.comparingDouble(m -> player.distanceToSqr(m.x() + 0.5, player.getY(), m.z() + 0.5)))
                .map(PlaceSync.Mark::kind).orElse("landmark");
    }

    /** The banner's emblem: the place's pip, twice its size, in a dark diamond; a compass needle for a region. */
    private static DuskBanner.Emblem emblem(String kind) {
        return (g, cx, cy, a) -> {
            DuskArt.diamond(g, cx, cy, 9, DuskArt.argb(Dusk.EDGE, a));
            g.pose().pushPose();
            g.pose().translate(cx - 0.5f, cy - 0.5f, 0);
            g.pose().scale(2, 2, 1);
            pip(g, 0, 0, kind, a);
            g.pose().popPose();
        };
    }

    /** Social's Headcount (#2104): a party member's health, a five-pixel bar over their figure, red as it runs low. */
    private static void health(GuiGraphics g, int x, int y, float share, int alpha) {
        int a = alpha << 24, full = Math.round(5 * Mth.clamp(share, 0, 1));
        g.fill(x - 2, y, x + 3, y + 1, a | SHADE);
        if (full > 0) g.fill(x - 2, y, x - 2 + full, y + 1, a | (share > 0.3f ? 0x8FD06A : WANTED));
    }

    /**
     * A place's pip on the card: a little house for a village, a diamond for a landmark, a gold star for the Foundry, a
     * blue figure for a party member, and
     * (on the location banner) a compass needle, north in red, for a region, and two blue ripples for a river or lake.
     */
    private static void pip(GuiGraphics g, int x, int y, String kind, int alpha) {
        int a = alpha << 24;
        switch (kind) {
            case "region" -> {
                int north = a | 0xE05A48, south = a | 0xF0E8D8;
                g.fill(x, y - 3, x + 1, y - 1, north);
                g.fill(x - 1, y - 1, x + 2, y, north);
                g.fill(x - 1, y, x + 2, y + 1, a | (GOLD & 0xFFFFFF));
                g.fill(x - 1, y + 1, x + 2, y + 2, south);
                g.fill(x, y + 2, x + 1, y + 4, south);
            }
            case "village" -> {
                int c = a | 0x8FD06A;
                g.fill(x, y - 3, x + 1, y - 2, c);
                g.fill(x - 1, y - 2, x + 2, y - 1, c);
                g.fill(x - 2, y - 1, x + 3, y, c);
                g.fill(x - 1, y, x + 2, y + 3, c);
            }
            case "water" -> { // two ripples, for a river or lake on the location banner
                int c = a | 0x5FA8D3;
                g.fill(x - 2, y - 2, x - 1, y - 1, c);
                g.fill(x - 1, y - 1, x + 1, y, c);
                g.fill(x + 1, y - 2, x + 3, y - 1, c);
                g.fill(x - 2, y + 1, x - 1, y + 2, c);
                g.fill(x - 1, y + 2, x + 1, y + 3, c);
                g.fill(x + 1, y + 1, x + 3, y + 2, c);
            }
            case "ally" -> {
                int c = a | ALLY;
                g.fill(x, y - 3, x + 1, y - 2, c);
                g.fill(x - 1, y - 1, x + 2, y + 2, c);
                g.fill(x - 1, y + 2, x, y + 4, c);
                g.fill(x + 1, y + 2, x + 2, y + 4, c);
            }
            case "waymark" -> { // a pin: a red head on a pale shank
                int head = a | 0xE05A48, shank = a | 0xF0E8D8;
                g.fill(x - 1, y - 3, x + 2, y, head);
                g.fill(x, y, x + 1, y + 4, shank);
            }
            case "grave" -> { // a little cross, bone white
                int c = a | 0xD8D0C0;
                g.fill(x, y - 3, x + 1, y + 4, c);
                g.fill(x - 2, y - 1, x + 3, y, c);
            }
            case "bed" -> { // a bed side on: red blanket on a pale pillow
                g.fill(x - 3, y, x - 1, y + 2, a | 0xF0E8D8);
                g.fill(x - 1, y, x + 4, y + 2, a | 0xC8463A);
                g.fill(x - 3, y + 2, x + 4, y + 3, a | 0x8A6A44);
            }
            case "quest" -> {
                g.fill(x - 1, y - 4, x + 2, y + 4, a | SHADE);
                g.fill(x, y - 3, x + 1, y + 1, a | 0xFFCB52);
                g.fill(x, y + 2, x + 1, y + 3, a | 0xFFCB52);
            }
            case "lead" -> { // a pointing hand's arrow, pale gold: somebody told you to go there
                int c = a | 0xE8C870;
                g.fill(x - 2, y - 3, x + 3, y - 2, c);
                g.fill(x - 1, y - 2, x + 2, y - 1, c);
                g.fill(x, y - 1, x + 1, y + 3, c);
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
