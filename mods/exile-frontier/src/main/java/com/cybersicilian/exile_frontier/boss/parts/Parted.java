package com.cybersicilian.exile_frontier.boss.parts;

import net.saksolm.monsterexpansion.entity.custom.MonsterPartHost;
import org.jetbrains.annotations.Nullable;

/**
 * A mob whose body is split into Monster Expansion's part hitboxes and shows its damage: a {@link PartedBoss} or an
 * ordinary {@link PartedMob}. Its {@link BossParts} hold the hitboxes, zones, cracks and breaks; its {@link Cracks}
 * are how far the damage drawn on it has spread (client side), which the renderer's {@code BossCracks} and
 * {@code BossWear} draw for any parted mob alike.
 */
public interface Parted extends MonsterPartHost {
    BossParts parts();

    /** How far its drawn damage has spread, for the renderer (client side). */
    Cracks cracks();

    /** What losing each of its limbs costs it: those declared for its model ({@link Limbs#declare}), or none. */
    default Limbs limbs() {
        return Limbs.of(parts().spec().model());
    }

    /** How it moves on what its lost limbs leave it ({@link Gait}): a parted boss's, or null (it only limps). */
    default @Nullable Gait gait() {
        return null;
    }

    /**
     * Observation's Weak Spot (#2143): the zone that breaks first, the unbroken breakable one with the least health
     * left after its hitzone multiplies a blow; null when none can break. Reads the synced crack levels, so either side.
     */
    default @Nullable String weakSpot() {
        BossParts parts = parts();
        String best = null;
        float least = Float.MAX_VALUE;
        for (BossParts.Zone z : parts.spec().zones()) {
            int level = parts.level(z.name());
            if (!z.breakable() || level >= BossParts.BROKEN || z.hitzone() <= 0) continue;
            float left = z.share() * (BossParts.BROKEN - level) / BossParts.BROKEN / z.hitzone();
            if (left < least) {
                least = left;
                best = z.name();
            }
        }
        return best;
    }
}
