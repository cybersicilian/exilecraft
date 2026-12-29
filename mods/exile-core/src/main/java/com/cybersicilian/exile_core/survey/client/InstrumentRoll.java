package com.cybersicilian.exile_core.survey.client;

import com.cybersicilian.exile.rules.survey.Readings;
import com.cybersicilian.exile.rules.survey.Readings.Instrument;
import com.cybersicilian.exile.rules.survey.Readings.Sight;
import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.client.DialFace;
import com.cybersicilian.exile_core.geo.GeoFrames;
import com.cybersicilian.exile_core.geo.GeoText;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.Precision;
import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * F3 in survival: a leather roll laid open above the hotbar with a loop for each instrument (Ian, 2026-12-02, "Leather
 * roll"). What you carry lies in its loop and reads; an empty loop is a pressed hollow. Each reading is on the thing
 * itself (a needle, hands, a column), with its figure on the plate below. {@link Readings} says what can read here.
 */
public final class InstrumentRoll {
    private static final ResourceLocation LAYER = rl("instrument_roll");
    private static final ResourceLocation ROLL = rl("survey/roll");
    private static final ResourceLocation NEEDLE = rl("survey/needle");
    private static final ResourceLocation HAND = rl("survey/hand");
    /** Each instrument's face sprite, by ordinal (built once, not per instrument per frame). */
    private static final ResourceLocation[] FACES = java.util.Arrays.stream(Instrument.values())
            .map(i -> rl("survey/" + i.id())).toArray(ResourceLocation[]::new);
    /** The roll's art (tools/gui/instrument_roll.py): its size, the first hollow's middle and the step to the next. */
    private static final int WIDTH = 250, HEIGHT = 64, FIRST = 25, HOLLOW_Y = 25;
    private static final float STEP = 33.6f;
    /** The instrument's face, and the top of the writing on its plate. */
    private static final int FACE = 26, PLATE = 48;
    /** Clear of the hotbar and the crown over it. */
    private static final int LIFT = 72;
    private static final int GILT = 0xFFF0D58E;
    private static final int MERCURY = 0xFFC03A2A;
    private static final long UNROLL_MS = 180;

    private static boolean open;
    private static long turnedAt;
    /** Each fixing instrument's last fix and the game tick it was read, for Dead Reckoning (Precision). */
    private static final Map<Instrument, Fix> FIXES = new EnumMap<>(Instrument.class);

    private record Fix(GeoText.Parts parts, long at) {}

    private InstrumentRoll() {}

    private static ResourceLocation rl(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, InstrumentRoll::render));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            open = false;
            FIXES.clear();
        });
    }

    /** Whether this player's F3 is the roll: survival and adventure. */
    public static boolean survival() {
        Minecraft mc = Minecraft.getInstance();
        return mc.gameMode != null && mc.gameMode.getPlayerMode().isSurvival();
    }

    public static void toggle() {
        open = !open;
        turnedAt = System.currentTimeMillis();
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        long since = System.currentTimeMillis() - turnedAt;
        if (player == null || mc.level == null || mc.options.hideGui || !survival() || !open && since > UNROLL_MS) return;
        float part = Mth.clamp(since / (float) UNROLL_MS, 0, 1);
        int shown = Math.round(WIDTH * (open ? part : 1 - part));
        int x0 = (g.guiWidth() - WIDTH) / 2, y0 = g.guiHeight() - LIFT - HEIGHT;
        g.enableScissor(x0, y0, x0 + shown, y0 + HEIGHT);
        g.blitSprite(ROLL, x0, y0, WIDTH, HEIGHT);
        float tick = delta.getGameTimeDeltaPartialTick(true);
        Set<Instrument> carried = Survey.instruments(player);
        Sight sight = sight(player, tick);
        for (Instrument i : Instrument.values()) {
            if (!carried.contains(i)) continue;
            int x = x0 + FIRST + Math.round(i.ordinal() * STEP) - FACE / 2, y = y0 + HOLLOW_Y - FACE / 2;
            g.blitSprite(FACES[i.ordinal()], x, y, FACE, FACE);
            boolean working = Readings.reads(i, carried, sight);
            if (i == Instrument.COMPASS || i == Instrument.WATCH) {
                dial(g, x + FACE / 2, y + 15, i == Instrument.WATCH, working);
            }
            if (working) reading(g, mc.font, player, i, carried, sight, x, y, y0 + PLATE, tick);
            else keptFix(g, mc.font, i, mc.level.getGameTime(), x + FACE / 2, y0 + PLATE);
        }
        g.disableScissor();
    }

    /** What this place lets an instrument see. */
    public static Sight sight(LocalPlayer player, float tick) {
        Level level = player.level();
        float t = level.getTimeOfDay(tick);
        return new Sight(level.dimensionType().natural(), frame(level) != null,
                level.canSeeSky(BlockPos.containing(player.getEyePosition(tick))), t < 0.25f || t > 0.75f, !level.isRaining());
    }

    private static Geo.Frame frame(Level level) { return GeoFrames.client(level.dimension().location()); }

    private static void reading(GuiGraphics g, Font font, LocalPlayer player, Instrument i, Set<Instrument> carried, Sight sight,
                                int x, int y, int plate, float tick) {
        int cx = x + FACE / 2, cy = y + 15; // the dials sit low in their art, under a crown
        float yaw = player.getViewYRot(tick);
        Level level = player.level();
        switch (i) {
            case COMPASS -> {
                turn(g, NEEDLE, cx, cy, -(yaw + 180), 0.85f);
                plate(g, font, cx, plate, Readings.heading(yaw + 180, Readings.reads(Instrument.THEODOLITE, carried, sight)), 0.8f);
            }
            case WATCH -> {
                int minutes = Readings.minutes(level.getTimeOfDay(tick));
                hand(g, cx, cy, minutes / 2f, 5, Dusk.GILT_HI);
                hand(g, cx, cy, minutes % 60 * 6f, 8, Dusk.TEXT);
                plate(g, font, cx, plate, Readings.clock(level.getTimeOfDay(tick)), 0.8f);
            }
            case DEPTH -> {
                double up = Mth.clamp((player.getY() - level.getMinBuildHeight()) / level.getHeight(), 0, 1);
                int h = (int) Math.round(up * 14);
                g.fill(cx - 1, y + 21 - h, cx + 1, y + 21, MERCURY);
                plate(g, font, cx, plate, parts(player, 0).third(), 0.8f);
            }
            case SEXTANT, THEODOLITE, GPS -> {
                if (i == Instrument.SEXTANT) turn(g, HAND, cx, y + 3, 180 + 25 - 50 * level.getTimeOfDay(tick), 1.6f);
                GeoText.Parts p = parts(player, Readings.decimals(i, carried, sight));
                FIXES.put(i, new Fix(p, level.getGameTime()));
                fix(g, font, cx, plate, p);
            }
            case STAR_CHART -> { }
        }
    }

    /** Dead Reckoning (Precision): under a closed sky an instrument keeps showing its last fix for a minute. */
    private static void keptFix(GuiGraphics g, Font font, Instrument i, long now, int cx, int plate) {
        Fix f = FIXES.get(i);
        if (f != null && Readings.keepsFix(FightSync.clientHas(Precision.DEAD_RECKONING), f.at(), now)) fix(g, font, cx, plate, f.parts());
    }

    /** Latitude over longitude on an instrument's plate. */
    private static void fix(GuiGraphics g, Font font, int cx, int plate, GeoText.Parts p) {
        plate(g, font, cx, plate - 1, p.first(), 0.5f);
        plate(g, font, cx, plate + 4, p.second(), 0.5f);
    }

    private static GeoText.Parts parts(LocalPlayer player, int decimals) {
        return GeoText.parts(frame(player.level()), player.getX(), player.getY(), player.getZ(), decimals, 0);
    }

    /** The original case and crown surround a dark face. Time and direction wrap, so keep the
     * fixed divisions and moving hands instead of implying a fraction remaining. */
    private static void dial(GuiGraphics g, int cx, int cy, boolean watch, boolean working) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0);
        DialFace.instrument(g.bufferSource().getBuffer(RenderType.gui()), pose.last().pose(), watch, working);
        pose.popPose();
        g.flush();
    }

    private static void hand(GuiGraphics g, int cx, int cy, float degrees, int length, int colour) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(cx + 0.5f, cy + 0.5f, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(degrees));
        pose.translate(-0.5f, -0.5f, 0);
        g.fill(0, -length, 1, 1, DuskArt.opaque(colour));
        pose.popPose();
    }

    /** A needle or hand about a point, {@code degrees} clockwise from straight up. */
    private static void turn(GuiGraphics g, ResourceLocation sprite, int cx, int cy, float degrees, float scale) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(degrees));
        pose.scale(scale, scale, 1);
        g.blitSprite(sprite, -3, -10, 6, 20);
        pose.popPose();
    }

    private static void plate(GuiGraphics g, Font font, int cx, int y, String text, float scale) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(cx, y, 0);
        pose.scale(scale, scale, 1);
        g.drawString(font, text, -font.width(text) / 2, 0, GILT, true);
        pose.popPose();
    }
}
