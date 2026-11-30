package io.github.stainlessstasis.manifold.client.animation;

import io.github.stainlessstasis.manifold.animation.PhasedAnimationStates;
import net.minecraft.client.animation.AnimationDefinition;
import io.github.stainlessstasis.manifold.port.client.BakedAnimation;
import net.minecraft.client.model.geom.ModelPart;

public class BakedAnimationPhases {
    private final BakedAnimation idle;
    private final BakedAnimation startup;
    private final BakedAnimation loop;
    private final BakedAnimation cooldown;

    public BakedAnimationPhases(
            ModelPart root,
            AnimationDefinition idleDefinition,
            AnimationDefinition startupDefinition,
            AnimationDefinition loopDefinition,
            AnimationDefinition cooldownDefinition
    ) {
        this.idle = BakedAnimation.bake(idleDefinition, root);
        this.startup = BakedAnimation.bake(startupDefinition, root);
        this.loop = BakedAnimation.bake(loopDefinition, root);
        this.cooldown = BakedAnimation.bake(cooldownDefinition, root);
    }

    public void apply(PhasedAnimationStates states, float ageInTicks) {
        if (states.idle.isStarted()) {
            idle.apply(states.idle, ageInTicks);
        }
        if (states.startup.isStarted()) {
            startup.apply(states.startup, ageInTicks);
        }
        if (states.loop.isStarted()) {
            loop.apply(states.loop, ageInTicks);
        }
        if (states.cooldown.isStarted()) {
            cooldown.apply(states.cooldown, ageInTicks);
        }
    }
}