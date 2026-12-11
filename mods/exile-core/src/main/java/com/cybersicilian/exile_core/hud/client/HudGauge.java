package com.cybersicilian.exile_core.hud.client;

import javax.annotation.Nullable;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * One reading on the HUD plate, with no words or numbers (one-mod rule: feedback is diegetic). Any mod adds one
 * with {@link HudPlate#vital} (the four bars: health, stamina, mana, calories) or {@link HudPlate#gauge} (thin
 * rows, such as air, adrenaline or a vehicle's fuel), so every reading joins the same HUD instead of drawing
 * its own bar somewhere else.
 *
 * <p>{@link #read} runs every frame. Return null to leave the row out, so a gauge shows only while it means
 * something (air while under water, adrenaline while it builds). The plate eases the shown value toward the reading.
 */
@FunctionalInterface
public interface HudGauge {
    @Nullable Reading read(LocalPlayer player, long nowMs);

    /** How the reading asks for attention, if at all. */
    enum Signal {
        NONE,
        /** Full and ready to spend. */
        READY,
        /** Running out. */
        LOW,
        /** You just tried and it wasn't there: the reading shudders, and shows as LOW. */
        SHUDDER
    }

    /**
     * What a gauge shows this frame. {@code colour} is the bar's; {@code glyph} names a secondary row; optional
     * {@code detail} appends a short synced figure beside the row's name when words are shown (Alt or first seen, #2949).
     */
    record Reading(float fraction, int colour, HudGlyph glyph, Signal signal, @Nullable String detail) {
        public Reading {
            fraction = Mth.clamp(fraction, 0f, 1f);
        }

        public Reading(float fraction, int colour, HudGlyph glyph, Signal signal) {
            this(fraction, colour, glyph, signal, null);
        }

        public static Reading of(float fraction, int colour, HudGlyph glyph) {
            return new Reading(fraction, colour, glyph, Signal.NONE, null);
        }

        public Reading with(Signal s) {
            return new Reading(fraction, colour, glyph, s, detail);
        }

        public Reading detail(@Nullable String text) {
            return new Reading(fraction, colour, glyph, signal, text);
        }

        public boolean low() {
            return signal == Signal.LOW || signal == Signal.SHUDDER;
        }
    }
}
