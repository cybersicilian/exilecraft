package com.cybersicilian.exile_core.api;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/**
 * The one answer to "who notices whom" (docs/realms.md § R10). Stealth installs the real one (light, sneaking, cover,
 * noise, facing, the Rogue's Stealth meter); crime, pickpocketing, lockpicking, townsfolk and raids all ask it instead
 * of each testing line of sight their own way. The live instance is {@link ExileServices#sight()}.
 */
public interface Sight {
    /** How well {@code observer} notices {@code target} right now: 0 unseen to 1 plainly seen. */
    double noticed(LivingEntity observer, LivingEntity target);

    /** Whether {@code observer} sees {@code target} well enough to tell on them. */
    default boolean sees(LivingEntity observer, LivingEntity target) {
        return noticed(observer, target) >= 0.5;
    }

    /** Everyone within {@code radius} of {@code target}, other than the target, who {@link #sees} it. */
    default List<LivingEntity> witnesses(ServerLevel level, LivingEntity target, double radius) {
        AABB box = target.getBoundingBox().inflate(radius);
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> e != target && e.isAlive() && sees(e, target));
    }

    /** Until stealth installs the real one: seen within 32 blocks by anyone with a clear line of sight. */
    Sight PLAIN = (observer, target) ->
            observer.distanceToSqr(target) <= 32 * 32 && observer.hasLineOfSight(target) ? 1 : 0;
}
