package com.cybersicilian.exile_core.survey.client;

import com.cybersicilian.exile.rules.survey.Readings;
import com.cybersicilian.exile.rules.survey.Readings.Instrument;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hud.client.HudGauge;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.hud.client.HudPlate;
import com.cybersicilian.exile_core.hud.client.HudSide;
import com.cybersicilian.exile_core.survey.Survey;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * Carry once, read always (#1174, Terraria's info accessories): a compass, watch or depth meter carried anywhere in
 * the bag, worn, or fused into a combination ({@link Survey#instruments}) adds its row to the HUD plate, on the right
 * under the mount's: the compass the way you face (north at both ends), the watch the hour of the day, the depth meter
 * how high you stand between bedrock and the sky. A row shows only while its instrument is carried and has something
 * to read here ({@link Readings#reads}: a needle needs a north). The exact figures stay on the instrument roll (F3).
 * Tide's own text lines for its watch and depth meter are left out ({@code #tide:gauged}, Tide FORK.md change 18).
 */
public final class InstrumentGauges {
    /** Below the mount's rows on the right ({@link HudPlate#ORDER_MOUNT}). */
    static final int ORDER = HudPlate.ORDER_MOUNT + 10;
    static final int BRASS = 0xFFC9A04A, DIAL = 0xFFE8D9A8, PLUMB = 0xFF5F8FB0;

    private InstrumentGauges() {}

    public static void init() {
        gauge("heading", Instrument.COMPASS, 0, (p, level, tick) -> {
            double yaw = Mth.positiveModulo(p.getViewYRot(tick) + 180, 360);
            return HudGauge.Reading.of((float) (yaw / 360), BRASS, HudGlyph.NEEDLE);
        });
        gauge("hour", Instrument.WATCH, 1, (p, level, tick) ->
                HudGauge.Reading.of(Readings.minutes(level.getTimeOfDay(tick)) / 1440f, DIAL, HudGlyph.DIAL));
        gauge("depth", Instrument.DEPTH, 2, (p, level, tick) ->
                HudGauge.Reading.of((float) ((p.getY() - level.getMinBuildHeight()) / level.getHeight()), PLUMB, HudGlyph.SOUNDING));
    }

    /** What one instrument shows this frame. */
    @FunctionalInterface
    private interface Dial {
        HudGauge.Reading read(LocalPlayer player, Level level, float tick);
    }

    private static void gauge(String name, Instrument instrument, int step, Dial dial) {
        HudPlate.gauge(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "instrument/" + name), ORDER + step, HudSide.RIGHT,
                (player, nowMs) -> read(player, instrument, dial));
    }

    private static @Nullable HudGauge.Reading read(LocalPlayer player, Instrument instrument, Dial dial) {
        if (!InstrumentRoll.survival()) return null;
        var carried = Survey.instruments(player);
        float tick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        if (!Readings.reads(instrument, carried, InstrumentRoll.sight(player, tick))) return null;
        return dial.read(player, player.level(), tick);
    }
}
