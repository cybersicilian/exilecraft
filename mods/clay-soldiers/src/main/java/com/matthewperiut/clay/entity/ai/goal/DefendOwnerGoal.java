package com.matthewperiut.clay.entity.ai.goal;

import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enemy;
import org.jetbrains.annotations.Nullable;

/**
 * The owner layer's targeting, for owned soldiers only. In order: whatever last hurt the owner, whatever the owner last
 * hit (both as a tamed wolf does), then the nearest {@link Enemy} that targets the owner or stands within 8 blocks of
 * them. Every target must be within the soldier's follow range and not an ally (see
 * {@link SoldierDollEntity#isOwnerAlly}). Checks twice a second.
 */
public class DefendOwnerGoal extends TargetGoal {
    private static final double NEAR_OWNER_SQR = 8.0 * 8.0;
    private static final int CHECK_INTERVAL = 10;
    private final SoldierDollEntity soldier;
    @Nullable
    private LivingEntity candidate;
    private int seenHurtByTimestamp;
    private int seenHurtTimestamp;
    private int pendingHurtByTimestamp;
    private int pendingHurtTimestamp;
    private int cooldown;

    public DefendOwnerGoal(SoldierDollEntity soldier) {
        super(soldier, false, false);
        this.soldier = soldier;
        setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (!soldier.isOwned() || --cooldown > 0) {
            return false;
        }
        cooldown = CHECK_INTERVAL;
        LivingEntity owner = soldier.getOwner();
        if (owner == null || !owner.isAlive()) {
            return false;
        }
        candidate = pick(owner);
        return candidate != null;
    }

    @Nullable
    private LivingEntity pick(LivingEntity owner) {
        TargetingConditions conditions = TargetingConditions.forCombat().range(getFollowDistance()).ignoreLineOfSight();
        pendingHurtByTimestamp = seenHurtByTimestamp;
        pendingHurtTimestamp = seenHurtTimestamp;

        LivingEntity attacker = owner.getLastHurtByMob();
        if (owner.getLastHurtByMobTimestamp() != seenHurtByTimestamp && valid(attacker, conditions)) {
            pendingHurtByTimestamp = owner.getLastHurtByMobTimestamp();
            return attacker;
        }
        LivingEntity victim = owner.getLastHurtMob();
        if (owner.getLastHurtMobTimestamp() != seenHurtTimestamp && valid(victim, conditions)) {
            pendingHurtTimestamp = owner.getLastHurtMobTimestamp();
            return victim;
        }
        double range = getFollowDistance();
        return soldier.level().getEntitiesOfClass(Mob.class, soldier.getBoundingBox().inflate(range),
                        mob -> mob instanceof Enemy && (mob.getTarget() == owner || mob.distanceToSqr(owner) <= NEAR_OWNER_SQR)
                                && valid(mob, conditions))
                .stream()
                .min(Comparator.comparingDouble(soldier::distanceToSqr))
                .orElse(null);
    }

    private boolean valid(@Nullable LivingEntity target, TargetingConditions conditions) {
        return target != null && target != soldier && !soldier.isOwnerAlly(target) && canAttack(target, conditions);
    }

    @Override
    public void start() {
        mob.setTarget(candidate);
        seenHurtByTimestamp = pendingHurtByTimestamp;
        seenHurtTimestamp = pendingHurtTimestamp;
        super.start();
    }
}
