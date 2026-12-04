package com.cybersicilian.exile_command.order;

import com.cybersicilian.exile_command.logic.Stance;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * How a unit under orders walks and fights: one per order goal, holding its swing cooldown and repath timer.
 * Melee units swing themselves (they may have no attack goal of their own); others are given the target.
 */
final class Combat {
    private static final double SPEED = 1.0;
    private static final int SWING_COOLDOWN = 20;

    private final PathfinderMob mob;
    private int cooldown;
    private int repath;

    Combat(PathfinderMob mob) {
        this.mob = mob;
    }

    void tick() {
        if (cooldown > 0) cooldown--;
        if (repath > 0) repath--;
    }

    /** Holding {@code post}: fight within the stance's reach of it, else stand there. True while fighting. */
    boolean hold(BlockPos post, Stance stance) {
        LivingEntity foe = stance.fights() ? keepOrFind(post.getCenter(), stance.engage(), stance.leash()) : null;
        if (foe != null) {
            fight(foe);
            return true;
        }
        mob.setTarget(null);
        if (!near(post, 1.5)) walk(post);
        else mob.getNavigation().stop();
        return false;
    }

    /** On the move: a foe within reach of the unit itself (attack-move, patrol), or null to keep walking. */
    @Nullable
    LivingEntity foeOnTheWay(Stance stance) {
        double reach = stance.engageOnTheMove();
        return reach <= 0 ? null : keepOrFind(mob.position(), reach, reach + 4);
    }

    /** The current target while it stays within {@code leash} of {@code around}, else the nearest within {@code reach}. */
    @Nullable
    private LivingEntity keepOrFind(Vec3 around, double reach, double leash) {
        LivingEntity foe = mob.getTarget();
        if (foe != null && foe.isAlive() && foe instanceof Enemy && foe.distanceToSqr(around) <= leash * leash) return foe;
        List<LivingEntity> foes = mob.level().getEntitiesOfClass(LivingEntity.class, new AABB(around, around).inflate(reach),
                e -> e instanceof Enemy && e.isAlive() && !e.isInvisible() && e.distanceToSqr(around) <= reach * reach);
        LivingEntity best = null;
        for (LivingEntity e : foes) if (best == null || mob.distanceToSqr(e) < mob.distanceToSqr(best)) best = e;
        return best;
    }

    void fight(LivingEntity target) {
        mob.setTarget(target);
        mob.getLookControl().setLookAt(target, 30F, 30F);
        boolean melee = mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE);
        if (melee && mob.isWithinMeleeAttackRange(target) && mob.getSensing().hasLineOfSight(target)) {
            mob.getNavigation().stop();
            if (cooldown <= 0) {
                mob.swing(InteractionHand.MAIN_HAND);
                mob.doHurtTarget(target);
                cooldown = SWING_COOLDOWN;
            }
        } else if (repath <= 0) {
            mob.getNavigation().moveTo(target, SPEED);
            repath = 10;
        }
    }

    void walk(BlockPos to) {
        if (repath <= 0 || mob.getNavigation().isDone()) {
            mob.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, SPEED);
            repath = 20;
        }
    }

    boolean near(BlockPos p, double d) {
        return mob.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5) <= d * d;
    }

    void stop() {
        mob.getNavigation().stop();
        mob.setTarget(null);
    }
}
