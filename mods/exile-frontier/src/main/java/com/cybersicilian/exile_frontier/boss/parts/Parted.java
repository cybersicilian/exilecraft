package com.cybersicilian.exile_frontier.boss.parts;

import net.saksolm.monsterexpansion.entity.custom.MonsterPartHost;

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
}
