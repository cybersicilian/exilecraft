package org.thecelestialworkshop.celestisynth.api.animation.player;

import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

public record PlayerAnimationContainer(@NotNull ResourceLocation animationId) {
    /** The keyframe animation, or null when the file is missing or isn't a keyframe animation. */
    public @org.jetbrains.annotations.Nullable KeyframeAnimation asAnimation() {
        return PlayerAnimationRegistry.getAnimation(animationId) instanceof KeyframeAnimation keyframes ? keyframes : null;
    }

    /** Upstream held these as registry objects; {@code get()} keeps its call sites. */
    public PlayerAnimationContainer get() {
        return this;
    }
}
