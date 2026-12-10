package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/**
 * Immovable, the Heavy prefab's born trait (Immersive Armors' heavy set, DESIGN-CALLS gear call 10, #3018): each
 * piece takes a quarter off knockback from blows and from blasts and slows the walk by 4% (data,
 * {@code tinkering/modifiers/immovable.json}). With all four pieces nothing knocks the wearer back, and they also can't
 * be shoved by other bodies or reeled in by a fishing hook ({@code mixin/ImmovablePushMixin},
 * {@code mixin/ImmovableHookMixin}).
 */
public final class Immovable {
    public static final ModifierId IMMOVABLE = new ModifierId(ExileTinkers.id("immovable"));
    /** Pieces that root the wearer: a full set. */
    static final int ROOTED = 4;

    private Immovable() {
    }

    /** Whether {@code entity} wears a full immovable set, so it can't be shoved or pulled. */
    public static boolean rooted(LivingEntity entity) {
        return Worn.pieces(entity, IMMOVABLE) >= ROOTED;
    }
}
