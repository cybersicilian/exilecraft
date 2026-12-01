package com.cybersicilian.exile_command.order;

import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.role.Roles;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * How a unit under orders walks and fights: one per order goal, holding its swing cooldown and repath timer.
 * Melee units swing themselves (they may have no attack goal of their own). Ranged units ({@link RangedAttackMob})
 * shoot themselves too, because the order goal holds MOVE and LOOK and so blocks their own bow and crossbow goals
 * (#467); a crossbow is loaded with an arrow for each shot, as the mob's own goal would. Others are given the target.
 */
final class Combat {
    private static final double SPEED = 1.0;
    private static final int SWING_COOLDOWN = 20;
    /** Ranged units shoot from within this many blocks, once per {@link #SHOT_COOLDOWN} ticks (a skeleton's pace). */
    static final double SHOOT_RANGE = 15;
    private static final int SHOT_COOLDOWN = 30;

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
        if (foe != null && foe.isAlive() && foe instanceof Enemy && !Roles.unit(foe) && foe.distanceToSqr(around) <= leash * leash) return foe;
        List<LivingEntity> foes = mob.level().getEntitiesOfClass(LivingEntity.class, new AABB(around, around).inflate(reach),
                e -> e instanceof Enemy && !Roles.unit(e) && e.isAlive() && !e.isInvisible() && e.distanceToSqr(around) <= reach * reach);
        LivingEntity best = null;
        for (LivingEntity e : foes) if (best == null || mob.distanceToSqr(e) < mob.distanceToSqr(best)) best = e;
        return best;
    }

    void fight(LivingEntity target) {
        mob.setTarget(target);
        mob.getLookControl().setLookAt(target, 30F, 30F);
        if (mob instanceof RangedAttackMob archer) {
            shoot(archer, target);
            return;
        }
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

    private void shoot(RangedAttackMob archer, LivingEntity target) {
        if (mob.distanceToSqr(target) <= SHOOT_RANGE * SHOOT_RANGE && mob.getSensing().hasLineOfSight(target)) {
            mob.getNavigation().stop();
            if (cooldown <= 0) {
                if (mob instanceof CrossbowAttackMob) load(mob.getItemInHand(ProjectileUtil.getWeaponHoldingHand(mob, Items.CROSSBOW)));
                archer.performRangedAttack(target, 1.0F);
                cooldown = SHOT_COOLDOWN;
            }
        } else if (repath <= 0) {
            mob.getNavigation().moveTo(target, SPEED);
            repath = 10;
        }
    }

    /** An empty crossbow takes an arrow, as the crossbow goal's charge would give it. */
    private static void load(ItemStack crossbow) {
        if (crossbow.getItem() instanceof CrossbowItem && !CrossbowItem.isCharged(crossbow)) {
            crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStack(Items.ARROW)));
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
