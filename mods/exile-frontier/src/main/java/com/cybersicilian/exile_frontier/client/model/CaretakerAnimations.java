package com.cybersicilian.exile_frontier.client.model;

import static com.cybersicilian.exile_frontier.client.model.Keys.pos;
import static com.cybersicilian.exile_frontier.client.model.Keys.position;
import static com.cybersicilian.exile_frontier.client.model.Keys.rot;
import static com.cybersicilian.exile_frontier.client.model.Keys.rotation;

import net.minecraft.client.animation.AnimationDefinition;

/** Keyframe animations for {@link CaretakerModel}: a worn idle and a limp. */
public final class CaretakerAnimations {
    /** It sags and catches itself; the head droops, the loose jaw rattles and the torn cable swings. */
    public static final AnimationDefinition IDLE = AnimationDefinition.Builder.withLength(6.0F).looping()
            .addAnimation("torso", rotation(rot(0, 0, 0, 0), rot(2.5F, 4, 0, 1), rot(2.8F, 1, 0, -1), rot(6, 0, 0, 0)))
            .addAnimation("head", rotation(rot(0, 0, 0, 0), rot(2.5F, 9, 0, -4), rot(2.9F, 0, 0, 3), rot(4.5F, 2, 0, 0),
                    rot(6, 0, 0, 0)))
            .addAnimation("jaw", rotation(rot(0, 0, 0, 0), rot(2.5F, 10, 0, 0), rot(2.8F, -4, 0, 0), rot(3, 6, 0, 0),
                    rot(3.2F, 0, 0, 0), rot(6, 0, 0, 0)))
            .addAnimation("left_arm", rotation(rot(0, 0, 0, 0), rot(2.6F, -4, 0, 0), rot(3.1F, 3, 0, 0), rot(6, 0, 0, 0)))
            .addAnimation("cable", rotation(rot(0, 6, 0, 3), rot(1.5F, -6, 0, -3), rot(3, 10, 0, 4), rot(4.5F, -7, 0, -3),
                    rot(6, 6, 0, 3)))
            .build();
    /**
     * A limp, driven by limb swing, broad enough to read at its slow shuffle. The loop starts with the good leg planted
     * forward. Through the first half it pushes back while the peg is hauled forward, stiff, barely lifting; the body
     * drops and lurches onto the peg as it lands. Through the second half the good leg lifts clear and swings through,
     * the body heaves back up and over it, and the claw arm swings against the good leg. Hip and torso bob and roll
     * together; the head nods against the bob, and the jaw and torn cable swing late.
     */
    public static final AnimationDefinition WALK = AnimationDefinition.Builder.withLength(1.0F).looping()
            .addAnimation("left_leg", rotation(rot(0, -32, 0, 0), rot(0.5F, 26, 0, 0), rot(0.75F, -10, 0, 0),
                    rot(1, -32, 0, 0)))
            .addAnimation("left_leg", position(pos(0, 0, 0, 0), pos(0.5F, 0, 0, 0), pos(0.7F, 0, 1.5F, 0),
                    pos(0.9F, 0, 0.5F, 0), pos(1, 0, 0, 0)))
            .addAnimation("right_leg", rotation(rot(0, 22, 0, -3), rot(0.3F, 0, 0, -8), rot(0.5F, -16, 0, -2),
                    rot(1, 22, 0, -3)))
            .addAnimation("right_leg", position(pos(0, 0, 0, 0), pos(0.25F, 0, 0.75F, 0), pos(0.45F, 0, 0, 0),
                    pos(1, 0, 0, 0)))
            .addAnimation("hip", rotation(rot(0, 0, 4, 3), rot(0.5F, 0, -4, -7), rot(1, 0, 4, 3)))
            .addAnimation("hip", position(pos(0, 0, 0, 0), pos(0.5F, 0, -1.5F, 0), pos(0.6F, 0, -1.2F, 0),
                    pos(0.8F, 0, 0.5F, 0), pos(1, 0, 0, 0)))
            .addAnimation("torso", rotation(rot(0, 2, 6, 4), rot(0.5F, 8, -6, -9), rot(0.6F, 6, -5, -8),
                    rot(0.8F, 0, 2, 2), rot(1, 2, 6, 4)))
            .addAnimation("torso", position(pos(0, 0, 0, 0), pos(0.5F, 0.5F, -1.5F, 0), pos(0.6F, 0.5F, -1.2F, 0),
                    pos(0.8F, -0.3F, 0.5F, 0), pos(1, 0, 0, 0)))
            .addAnimation("head", rotation(rot(0, -2, -4, -2), rot(0.55F, -8, 4, 5), rot(0.85F, 4, 0, 0),
                    rot(1, -2, -4, -2)))
            .addAnimation("jaw", rotation(rot(0, 0, 0, 0), rot(0.55F, 0, 0, 0), rot(0.65F, 14, 0, 0),
                    rot(0.8F, 2, 0, 0), rot(1, 0, 0, 0)))
            .addAnimation("left_arm", rotation(rot(0, 18, 0, 0), rot(0.5F, -20, 0, -6), rot(1, 18, 0, 0)))
            .addAnimation("left_forearm", rotation(rot(0, -6, 0, 0), rot(0.2F, 6, 0, 0), rot(0.7F, -14, 0, 0),
                    rot(1, -6, 0, 0)))
            .addAnimation("right_arm", rotation(rot(0, -10, 0, 0), rot(0.5F, 12, 0, 4), rot(1, -10, 0, 0)))
            .addAnimation("cable", rotation(rot(0, 12, 0, 4), rot(0.25F, 4, 0, 0), rot(0.6F, -16, 0, -5),
                    rot(1, 12, 0, 4)))
            .addAnimation("stack", rotation(rot(0, 0, 0, 0), rot(0.55F, 0, 0, 0), rot(0.65F, -5, 0, 4),
                    rot(0.8F, 2, 0, -1), rot(1, 0, 0, 0)))
            .build();

    private CaretakerAnimations() {
    }
}
