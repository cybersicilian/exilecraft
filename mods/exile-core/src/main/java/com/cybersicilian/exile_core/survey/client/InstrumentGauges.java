package com.cybersicilian.exile_core.survey.client;

import com.cybersicilian.exile.rules.survey.Readings;
import com.cybersicilian.exile.rules.survey.Readings.Instrument;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hud.client.Bezel;
import com.cybersicilian.exile_core.hud.client.HudGauge;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.hud.client.HudPlate;
import com.cybersicilian.exile_core.hud.client.HudSide;
import com.cybersicilian.exile_core.survey.InstrumentReadings;
import com.cybersicilian.exile_core.survey.InstrumentReadings.Meter;
import com.cybersicilian.exile_core.survey.Survey;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Carry once, read always (#1174, #2949, Terraria's info accessories): a carried, worn or fused instrument adds its row
 * to the HUD plate, on the right under the mount's. The first wave (compass, watch, depth meter) reads client state and
 * keeps its exact figures on the F3 roll; the nine second-wave instruments (Tide's fish finder, climate gauge, weather
 * radio and lunar calendar; Terra Curio's stopwatch, metal detector, Strike Tally, Naturalist's Lens and tally counter)
 * sync their readings from the server ({@link InstrumentReadings}) and show their figures beside the row, with names on hover. Tide's own text lines are dropped via {@code #tide:gauged} (Tide FORK.md change 18) and Terra
 * Curio's overlay is silenced by {@code exile-compat}'s {@code InfoHudOverlayMixin}.
 */
public final class InstrumentGauges {
    /** Below the mount's rows on the right ({@link HudPlate#ORDER_MOUNT}). */
    static final int ORDER = HudPlate.ORDER_MOUNT + 10;
    static final int BRASS = 0xFFC9A04A, DIAL = 0xFFE8D9A8, PLUMB = 0xFF5F8FB0;
    static final int SEA = 0xFF4CA8A8, COLD = 0xFF6BA6D8, WARM = 0xFFD97B48, SKY = 0xFF7CA4C8, STORM = 0xFF6B7EC8;
    static final int MOON = 0xFFD4DAF0, TEMPO = 0xFFD9AE58, ORE = 0xFFD68B46, STRIKE = 0xFFC85A4B;
    static final int LENS = 0xFF5FB878, TALLY = 0xFFC4B08A;

    private InstrumentGauges() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> InstrumentReadings.clearClient());
        gauge("heading", Instrument.COMPASS, 0, (p, level, tick) -> {
            double yaw = Mth.positiveModulo(p.getViewYRot(tick) + 180, 360);
            return HudGauge.Reading.of((float) (yaw / 360), BRASS, HudGlyph.NEEDLE);
        });
        gauge("hour", Instrument.WATCH, 1, (p, level, tick) ->
                HudGauge.Reading.of(Readings.minutes(level.getTimeOfDay(tick)) / 1440f, DIAL, HudGlyph.DIAL));
        gauge("depth", Instrument.DEPTH, 2, (p, level, tick) ->
                HudGauge.Reading.of((float) ((p.getY() - level.getMinBuildHeight()) / level.getHeight()), PLUMB, HudGlyph.SOUNDING));

        meter(Meter.FISH_FINDER, 3, r -> HudGauge.Reading.of(r.fraction(), SEA, HudGlyph.FISH)
                .with(r.alert() ? HudGauge.Signal.READY : HudGauge.Signal.NONE).detail(r.detail()));
        meter(Meter.CLIMATE_GAUGE, 4, r -> HudGauge.Reading.of(r.fraction(), Bezel.mix(COLD, WARM, r.fraction()), HudGlyph.THERMOMETER)
                .with(r.alert() ? HudGauge.Signal.LOW : HudGauge.Signal.NONE).detail(r.detail()));
        meter(Meter.WEATHER_RADIO, 5, r -> HudGauge.Reading.of(r.fraction(), r.alert() ? STORM : SKY, HudGlyph.WEATHER)
                .with(r.alert() ? HudGauge.Signal.LOW : HudGauge.Signal.NONE).detail(r.detail()));
        meter(Meter.LUNAR_CALENDAR, 6, r -> HudGauge.Reading.of(r.fraction(), MOON, HudGlyph.MOON)
                .with(r.alert() ? HudGauge.Signal.READY : HudGauge.Signal.NONE).detail(r.detail()));
        meter(Meter.STOPWATCH, 7, r -> HudGauge.Reading.of(r.fraction(), TEMPO, HudGlyph.STOPWATCH)
                .with(r.alert() ? HudGauge.Signal.READY : HudGauge.Signal.NONE).detail(r.detail()));
        meter(Meter.METAL_DETECTOR, 8, r -> HudGauge.Reading.of(r.fraction(), ORE, HudGlyph.ORE_VEIN)
                .with(r.alert() ? HudGauge.Signal.READY : HudGauge.Signal.NONE).detail(r.detail()));
        meter(Meter.DPS_METER, 9, r -> HudGauge.Reading.of(r.fraction(), STRIKE, HudGlyph.STRIKE)
                .with(r.alert() ? HudGauge.Signal.READY : HudGauge.Signal.NONE).detail(r.detail()));
        meter(Meter.LIFE_FORM_ANALYZER, 10, r -> HudGauge.Reading.of(r.fraction(), LENS, HudGlyph.LENS)
                .with(r.alert() ? HudGauge.Signal.READY : HudGauge.Signal.NONE).detail(r.detail()));
        meter(Meter.TALLY_COUNTER, 11, r -> HudGauge.Reading.of(r.fraction(), TALLY, HudGlyph.TALLY)
                .with(r.alert() ? HudGauge.Signal.READY : HudGauge.Signal.NONE).detail(r.detail()));
    }

    /** What one first-wave instrument shows this frame. */
    @FunctionalInterface
    private interface Dial {
        HudGauge.Reading read(LocalPlayer player, Level level, float tick);
    }

    /** How one synced second-wave reading maps to a HUD row. */
    @FunctionalInterface
    private interface MeterDial {
        HudGauge.Reading read(InstrumentReadings.Reading reading);
    }

    private static void gauge(String name, Instrument instrument, int step, Dial dial) {
        HudPlate.gauge(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "instrument/" + name), ORDER + step, HudSide.RIGHT,
                (player, nowMs) -> read(player, instrument, dial));
    }

    private static void meter(Meter meter, int step, MeterDial dial) {
        HudPlate.gauge(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "instrument/" + meter.id()), ORDER + step, HudSide.RIGHT,
                (player, nowMs) -> {
                    if (!InstrumentRoll.survival() || !InstrumentReadings.clientHas(meter)) return null;
                    return dial.read(InstrumentReadings.clientReading(meter));
                });
    }

    private static @Nullable HudGauge.Reading read(LocalPlayer player, Instrument instrument, Dial dial) {
        if (!InstrumentRoll.survival()) return null;
        var carried = Survey.instruments(player);
        if (!carried.contains(instrument)) return null;   // avoid querying the sky for an absent dial
        float tick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        if (!Readings.reads(instrument, carried, InstrumentRoll.sight(player, tick))) return null;
        return dial.read(player, player.level(), tick);
    }
}
