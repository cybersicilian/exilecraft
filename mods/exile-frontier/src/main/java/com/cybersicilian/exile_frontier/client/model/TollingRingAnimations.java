package com.cybersicilian.exile_frontier.client.model;

import static com.cybersicilian.exile_frontier.client.model.Keys.pos;
import static com.cybersicilian.exile_frontier.client.model.Keys.position;
import static com.cybersicilian.exile_frontier.client.model.Keys.rot;
import static com.cybersicilian.exile_frontier.client.model.Keys.rotation;

import com.cybersicilian.exile_frontier.boss.TollingRingBells;
import net.minecraft.client.animation.AnimationDefinition;

/** Keyframe animations for {@link TollingRingModel}. */
public final class TollingRingAnimations {
    /** Bells sway a few degrees, each a beat behind the one before, so a ripple runs round the hoop. */
    public static final AnimationDefinition IDLE;
    /**
     * Matches the entity's telegraph: started a second before the toll lands, every bell draws back for the first
     * half second and swings hard through at 1.0 s, when the toll hits, then settles.
     */
    public static final AnimationDefinition TOLL;
    private static final AnimationDefinition[] BREAK_OFF = new AnimationDefinition[TollingRingBells.PHASES + 1];

    static {
        AnimationDefinition.Builder idle = AnimationDefinition.Builder.withLength(2.0F).looping();
        AnimationDefinition.Builder toll = AnimationDefinition.Builder.withLength(1.6F);
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            float beat = i * 0.25F;
            idle.addAnimation(TollingRingModel.bellName(i), rotation(
                    rot(0.0F, 0, 0, sway(beat)),
                    rot(0.5F, 0, 0, sway(beat + 0.5F)),
                    rot(1.0F, 0, 0, sway(beat + 1.0F)),
                    rot(1.5F, 0, 0, sway(beat + 1.5F)),
                    rot(2.0F, 0, 0, sway(beat))));
            toll.addAnimation(TollingRingModel.bellName(i), rotation(
                    rot(0.0F, 0, 0, 0),
                    rot(0.5F, 0, 0, -24),
                    rot(1.0F, 0, 0, 42),
                    rot(1.3F, 0, 0, -10),
                    rot(1.6F, 0, 0, 0)));
        }
        IDLE = idle.build();
        TOLL = toll.build();
        for (int phase = 2; phase <= TollingRingBells.PHASES; phase++) {
            AnimationDefinition.Builder snap = AnimationDefinition.Builder.withLength(TollingRingBells.BREAK_SECONDS);
            for (int i = 0; i < TollingRingBells.COUNT; i++) {
                if (TollingRingBells.brokenAt(i) == phase) {
                    String bell = TollingRingModel.bellName(i);
                    snap.addAnimation(bell, rotation(rot(0.0F, 0, 0, 0), rot(0.3F, 0, 0, 40), rot(1.0F, 25, 0, 70)));
                    snap.addAnimation(bell, position(pos(0.0F, 0, 0, 0), pos(0.3F, 0, 2, 0), pos(1.0F, 0, -14, 0)));
                }
            }
            BREAK_OFF[phase] = snap.build();
        }
        BREAK_OFF[0] = BREAK_OFF[2];
        BREAK_OFF[1] = BREAK_OFF[2];
    }

    private TollingRingAnimations() {
    }

    private static float sway(float seconds) {
        return (float) Math.sin(seconds * Math.PI) * 6.0F;
    }

    /** The bells snapping off as the ring enters {@code phase}. */
    public static AnimationDefinition breakOff(int phase) {
        return BREAK_OFF[Math.max(0, Math.min(phase, TollingRingBells.PHASES))];
    }
}
