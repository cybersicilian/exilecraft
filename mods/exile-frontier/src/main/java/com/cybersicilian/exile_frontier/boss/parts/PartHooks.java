package com.cybersicilian.exile_frontier.boss.parts;

import java.util.List;
import java.util.function.Function;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartHost;
import org.jetbrains.annotations.Nullable;

/**
 * What a parted mob ({@link PartedBoss}, {@link PartedMob}) gives its {@link BossParts}: itself, its synced crack bits
 * (two longs defined on its own class), where a part is while away from the body (null while on it), and its answer
 * to a break. Each base keeps those hooks protected and hands them over here.
 */
record PartHooks<T extends Mob & MonsterPartHost>(T owner, List<EntityDataAccessor<Long>> partCracks,
        Function<String, Vec3> away, Broken broken) {
    /** A zone just broke at {@code at}: by a blow ({@code source}), or shattered outright (null). */
    interface Broken {
        void at(String zone, Vec3 at, @Nullable DamageSource source);
    }

    /** A new hitbox on the owner's {@code bone}. */
    BossPartEntity<T> hitbox(String bone, float width, float height) {
        return BossPartEntity.on(owner, bone, width, height);
    }

    @Nullable Vec3 partAway(String bone) {
        return away.apply(bone);
    }

    /** A zone broke: a limb's loss lands first ({@link Limbs#lose}: it slows, reels), then the owner's own answer. */
    void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (owner instanceof Parted parted) parted.limbs().lose(owner, parted.parts(), zone);
        broken.at(zone, at, source);
    }
}
