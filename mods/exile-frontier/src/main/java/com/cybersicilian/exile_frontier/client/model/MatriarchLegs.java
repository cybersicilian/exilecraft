package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity;
import com.cybersicilian.exile_frontier.client.legs.Gait;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Direction;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * The Splinter Matriarch's feet ({@link Gait}): her eight legs plant on whatever she stands on, a floor, a wall or a
 * ceiling, and step in two sets of four as she crawls. They let go to her clips while she hangs under her web, while
 * she is in the air (a pounce, a fall), and through the clips whose legs are the gesture.
 */
public final class MatriarchLegs {
    private static final Gait.Legs LEGS = new Gait.Legs(
            List.of("leg_l1", "leg_l2", "leg_l3", "leg_l4", "leg_r1", "leg_r2", "leg_r3", "leg_r4"),
            Set.of("leg_l1", "leg_r2", "leg_l3", "leg_r4"), "body", 4.0F, 0.9, 5, 0.35);
    /** Her action clips whose legs are the gesture: the legs are the clip's while one plays. */
    private static final Set<String> LEG_CLIPS = Set.of("arrive", "dropped", "drop_bite", "pounce", "pluck", "shatter",
            "reform", "death");

    private MatriarchLegs() {
    }

    /** Her model's {@code setCustomAnimations}, after her clips: plants her feet. */
    public static void pose(GeoModel<SplinterMatriarchEntity> model, SplinterMatriarchEntity her,
            AnimationState<SplinterMatriarchEntity> state) {
        Gait.pose(model, her, state.getPartialTick(), LEGS, onFeet(her) ? 1.0F : 0.0F);
    }

    private static boolean onFeet(SplinterMatriarchEntity her) {
        if (her.deathTime > 0 || her.hanging()) return false;
        if (her.surface() == Direction.UP && !her.onGround()) return false;
        var manager = her.getAnimatableInstanceCache().getManagerForId(her.getId());
        AnimationController<?> action = manager.getAnimationControllers().get("action");
        if (action == null || action.getAnimationState() == AnimationController.State.STOPPED
                || action.getCurrentAnimation() == null) {
            return true;
        }
        String clip = action.getCurrentAnimation().animation().name();
        return !LEG_CLIPS.contains(clip.substring(clip.lastIndexOf('.') + 1));
    }
}
