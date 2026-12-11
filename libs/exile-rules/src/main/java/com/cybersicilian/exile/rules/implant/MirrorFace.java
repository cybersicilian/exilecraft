package com.cybersicilian.exile.rules.implant;

import com.cybersicilian.exile.rules.body.BodyPart;

/**
 * Where on a mirror's glass a body part shows (#2967): the player's reflection fills the glass the way the player
 * model fills its 16 x 32 skin layout, head on the top quarter, arms and torso across the middle three eighths, legs
 * below. A reflection keeps sides as the viewer sees them, so the player's right arm is on the viewer's right.
 *
 * <p>{@code u} runs 0 to 1 from the viewer's left edge of the glass to the right; {@code v} from the bottom edge up.
 * Values outside 0 to 1 are clamped to the nearest edge.
 */
public final class MirrorFace {
    /** Where the head starts, from the bottom: the head is the top 8 of 32 pixels. */
    public static final double HEAD_FROM = 0.75;
    /** Where the torso and arms start, from the bottom: the legs are the bottom 12 of 32 pixels. */
    public static final double TORSO_FROM = 0.375;
    /** Each arm's share of the width: 4 of 16 pixels. */
    public static final double ARM_WIDTH = 0.25;

    private MirrorFace() {}

    /** The body part the reflection shows at ({@code u}, {@code v}) on the glass. */
    public static BodyPart partAt(double u, double v) {
        double x = clamp(u);
        double y = clamp(v);
        BodyPart.Side side = x < 0.5 ? BodyPart.Side.LEFT : BodyPart.Side.RIGHT;
        if (y >= HEAD_FROM) return BodyPart.HEAD;
        if (y < TORSO_FROM) return BodyPart.leg(side);
        if (x < ARM_WIDTH || x > 1 - ARM_WIDTH) return BodyPart.arm(side);
        return BodyPart.TORSO;
    }

    private static double clamp(double d) { return Math.max(0, Math.min(1, d)); }
}
