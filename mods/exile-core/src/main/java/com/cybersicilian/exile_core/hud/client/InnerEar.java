package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.Senses;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * Self Awareness's Inner Ear on the HUD (docs/progression/skills-niche-12.md; #2120), each known to the client through
 * {@link FightSync}:
 * <ul>
 *   <li><b>Gut Feeling</b>: the calories bar pulses from a minute before it drops into the red (under 10%, where
 *       stamina comes back at half speed). The client times the bar's own steps down, so the minute follows how hard
 *       you are working; {@code food.client.FoodClient} asks it.</li>
 *   <li><b>Pins and Needles</b>: a status effect's badge flickers in its last ten seconds; without the perk it holds
 *       still to the end ({@code mixin.EffectEndFlickerMixin}).</li>
 *   <li><b>Body Clock</b>: the crown's diamond tints with the time of day where you stand (the local sun): gold at
 *       noon, amber at dawn and dusk, blue at night ({@link HudPlate#middle}).</li>
 * </ul>
 */
public final class InnerEar {
    /** The calories bar's red line, as {@code FoodClient} colours it. */
    static final float RED = 0.10f;
    static final long WARN_MS = 60_000;
    /** The calories gauge moves in nineteenths (the vanilla food level, 1 to 20). */
    static final int STEPS = 19;
    static final int NOON = 0xF2D47A, DUSK = 0xE07A3A, NIGHT = 0x3A4C8C;

    private static float lastFraction = -1f;
    private static long stepAt, msPerStep;
    /** Whether the time since {@link #stepAt} is only part of a step (just after eating, or at the first reading). */
    private static boolean partial = true;

    private InnerEar() {}

    /** Gut Feeling: whether the calories bar, at {@code f}, will drop into the red within a minute. */
    public static boolean gutFeeling(float f, long now) {
        if (f < lastFraction - 1e-4f) {
            if (!partial) msPerStep = now - stepAt;
            partial = false;
            stepAt = now;
        } else if (f > lastFraction + 1e-4f) {
            partial = true;   // ate, or the first reading: the next step down is not a whole one
            stepAt = now;
        }
        lastFraction = f;
        if (f < RED || msPerStep <= 0 || !FightSync.clientHas(Senses.GUT_FEELING)) return false;
        int stepsLeft = Math.round(f * STEPS) - 1;   // to the last nineteenth, the first under 10%
        long left = (stepsLeft - 1) * msPerStep + Math.max(0, msPerStep - (now - stepAt));
        return left <= WARN_MS;
    }

    /** Pins and Needles: whether status badges may flicker as they near their end. */
    public static boolean feelsEnding() {
        return FightSync.clientHas(Senses.PINS_AND_NEEDLES);
    }

    /** Body Clock: the crown diamond's resting core, tinted with the time of day, or {@code plain} without the perk. */
    static int bodyClock(int plain) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimensionType().hasFixedTime() || !FightSync.clientHas(Senses.BODY_CLOCK)) return plain;
        float sun = Mth.cos(mc.level.getTimeOfDay(1f) * Mth.TWO_PI);   // 1 at noon, -1 at midnight
        return sun >= 0 ? Bezel.mix(DUSK, NOON, sun * 2.5f) : Bezel.mix(DUSK, NIGHT, -sun * 2.5f);
    }
}
