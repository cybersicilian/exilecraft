package com.cybersicilian.exile.compat.roads;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** Keep exactly one ground modifier when crossing between a worn trail and a paved surface. */
public final class RoadPace {
    private static final ResourceLocation PAVING = ResourceLocation.parse("blockrunner:block_speed");
    private static final ResourceLocation TRAIL = ResourceLocation.parse("trmt:path_speed_buff");

    private RoadPace() {}

    public static void settle(AttributeInstance speed, ResourceLocation nearby) {
        if (speed == null) return;
        AttributeModifier old = speed.getModifier(nearby);
        if (old != null && old.amount() != 0) {
            // Older saves may carry Via’s permanent +40%. The marker still counts walking distance.
            speed.removeModifier(nearby);
            speed.addTransientModifier(new AttributeModifier(nearby, 0, old.operation()));
        }
        // TRMT tolerates a few misses. Block Runner already knows the exact new surface, even when slow.
        if (speed.getModifier(PAVING) != null && speed.getModifier(TRAIL) != null)
            speed.removeModifier(TRAIL);
    }
}
