package com.cybersicilian.exile_frontier.client.model;

import static com.cybersicilian.exile_frontier.client.model.Keys.pos;
import static com.cybersicilian.exile_frontier.client.model.Keys.position;
import static com.cybersicilian.exile_frontier.client.model.Keys.rot;
import static com.cybersicilian.exile_frontier.client.model.Keys.rotation;
import static com.cybersicilian.exile_frontier.client.model.Keys.scale;
import static com.cybersicilian.exile_frontier.client.model.Keys.scaling;

import net.minecraft.client.animation.AnimationDefinition;

/**
 * Keyframe animations for {@link FoundryKeeperModel}. Lengths follow the entity's timings: the pour tips over the
 * 24-tick telegraph and holds as the metal lands; death fits vanilla's 20-tick death.
 */
public final class FoundryKeeperAnimations {
    /** The crucible chest swells with heat and the torso sways a little. */
    public static final AnimationDefinition IDLE = AnimationDefinition.Builder.withLength(2.0F).looping()
            .addAnimation("chest", scaling(scale(0, 1, 1, 1), scale(1, 1.025F, 1, 1.025F), scale(2, 1, 1, 1)))
            .addAnimation("torso", rotation(rot(0, 0, 0, -1), rot(1, 0, 0, 1), rot(2, 0, 0, -1)))
            .build();
    /** A heavy stride, driven by limb swing. */
    public static final AnimationDefinition WALK = AnimationDefinition.Builder.withLength(1.0F).looping()
            .addAnimation("left_leg", rotation(rot(0, -25, 0, 0), rot(0.5F, 25, 0, 0), rot(1, -25, 0, 0)))
            .addAnimation("right_leg", rotation(rot(0, 25, 0, 0), rot(0.5F, -25, 0, 0), rot(1, 25, 0, 0)))
            .addAnimation("left_arm", rotation(rot(0, 18, 0, 0), rot(0.5F, -18, 0, 0), rot(1, 18, 0, 0)))
            .addAnimation("right_arm", rotation(rot(0, -18, 0, 0), rot(0.5F, 18, 0, 0), rot(1, -18, 0, 0)))
            .addAnimation("torso", position(pos(0, 0, 0, 0), pos(0.25F, 0, -0.5F, 0), pos(0.5F, 0, 0, 0),
                    pos(0.75F, 0, -0.5F, 0), pos(1, 0, 0, 0)))
            .build();
    /** Both arms up overhead and down together. */
    public static final AnimationDefinition SLAM = AnimationDefinition.Builder.withLength(0.8F)
            .addAnimation("left_arm", rotation(rot(0, 0, 0, 0), rot(0.3F, -160, 0, -10), rot(0.5F, 20, 0, 0),
                    rot(0.8F, 0, 0, 0)))
            .addAnimation("right_arm", rotation(rot(0, 0, 0, 0), rot(0.3F, -160, 0, 10), rot(0.5F, 20, 0, 0),
                    rot(0.8F, 0, 0, 0)))
            .addAnimation("torso", rotation(rot(0, 0, 0, 0), rot(0.3F, -8, 0, 0), rot(0.5F, 12, 0, 0),
                    rot(0.8F, 0, 0, 0)))
            .build();
    /** Leans in and tips the crucible chest forward as the line glows, holds it while the metal lands. */
    public static final AnimationDefinition POUR = AnimationDefinition.Builder.withLength(1.6F)
            .addAnimation("torso", rotation(rot(0, 0, 0, 0), rot(0.6F, 18, 0, 0), rot(1.2F, 32, 0, 0),
                    rot(1.6F, 0, 0, 0)))
            .addAnimation("left_arm", rotation(rot(0, 0, 0, 0), rot(1.2F, -75, 0, 0), rot(1.6F, 0, 0, 0)))
            .addAnimation("right_arm", rotation(rot(0, 0, 0, 0), rot(1.2F, -75, 0, 0), rot(1.6F, 0, 0, 0)))
            .build();
    /** Phase two: winds the right arm back and hurls a cast copy. */
    public static final AnimationDefinition THROW = AnimationDefinition.Builder.withLength(0.8F)
            .addAnimation("right_arm", rotation(rot(0, 0, 0, 0), rot(0.35F, -150, 0, 20), rot(0.55F, 40, 0, 0),
                    rot(0.8F, 0, 0, 0)))
            .addAnimation("torso", rotation(rot(0, 0, 0, 0), rot(0.35F, 0, 15, 0), rot(0.55F, 0, -10, 0),
                    rot(0.8F, 0, 0, 0)))
            .build();
    /** Sags forward at the hip, head and arms hanging, as the crucible cools. */
    public static final AnimationDefinition DEATH = AnimationDefinition.Builder.withLength(1.0F)
            .addAnimation("torso", rotation(rot(0, 0, 0, 0), rot(0.5F, 20, 0, 0), rot(1, 40, 0, 0)))
            .addAnimation("head", rotation(rot(0, 0, 0, 0), rot(1, 35, 0, 0)))
            // Arms hang along the slumped torso, spread a little, so the long tongs stay above the floor.
            .addAnimation("left_arm", rotation(rot(0, 0, 0, 0), rot(1, 0, 0, -15)))
            .addAnimation("right_arm", rotation(rot(0, 0, 0, 0), rot(1, 0, 0, 15)))
            .build();

    private FoundryKeeperAnimations() {
    }
}
