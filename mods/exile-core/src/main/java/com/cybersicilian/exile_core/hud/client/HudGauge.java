package com.cybersicilian.exile_core.hud.client;

import javax.annotation.Nullable;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * One reading on the HUD plate, with no words or numbers (one-mod rule: feedback is diegetic). Any mod adds one
 * with {@link HudPlate#vital} (the four big bars: health, stamina, mana, calories) or {@link HudPlate#gauge} (thin
 * rows, such as air, adrenaline or a vehicle's fuel), so every reading joins the same instrument instead of drawing
 * its own bar somewhere else.
 *
 * <p>{@link #read} runs every frame. Return null to leave the row out, so a gauge shows only while it means
 * something (air while under water, adrenaline while it builds). The plate eases the shown value toward the
 * reading, so needles swing and tallies fill like the physical things they are.
 */
@FunctionalInterface
public interface HudGauge {
    @Nullable Reading read(LocalPlayer player, long nowMs);

    /** How the reading asks for attention, if at all. Each face shows these in its own way. */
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
     * What a gauge shows this frame. {@code colour} is the liquid in a sight glass on the dial-glass face (the slate
     * and amber faces draw in their own single ink). {@code glyph} names the gauge.
     */
    record Reading(float fraction, int colour, HudGlyph glyph, Signal signal) {
        public Reading {
            fraction = Mth.clamp(fraction, 0f, 1f);
        }

        public static Reading of(float fraction, int colour, HudGlyph glyph) {
            return new Reading(fraction, colour, glyph, Signal.NONE);
        }

        public Reading with(Signal s) {
            return new Reading(fraction, colour, glyph, s);
        }

        public boolean low() {
            return signal == Signal.LOW || signal == Signal.SHUDDER;
        }
    }
}
