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
    /** A limp, driven by limb swing: the good leg steps, the peg drags after it stiffly and the body dips onto it. */
    public static final AnimationDefinition WALK = AnimationDefinition.Builder.withLength(1.0F).looping()
            .addAnimation("left_leg", rotation(rot(0, -24, 0, 0), rot(0.5F, 18, 0, 0), rot(1, -24, 0, 0)))
            .addAnimation("right_leg", rotation(rot(0, 14, 0, 0), rot(0.5F, -8, 0, 0), rot(1, 14, 0, 0)))
            .addAnimation("torso", rotation(rot(0, 0, 0, 2), rot(0.5F, 3, 0, -6), rot(1, 0, 0, 2)))
            .addAnimation("torso", position(pos(0, 0, 0, 0), pos(0.5F, 0, -1, 0), pos(1, 0, 0, 0)))
            .addAnimation("left_arm", rotation(rot(0, 10, 0, 0), rot(0.5F, -8, 0, 0), rot(1, 10, 0, 0)))
            .build();

    private CaretakerAnimations() {
    }
}
