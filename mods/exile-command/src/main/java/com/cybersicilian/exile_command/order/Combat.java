package com.cybersicilian.exile_command.order;

import com.cybersicilian.exile.rules.command.Volley;
import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.skill.Commanding;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * How a unit under orders walks and fights: one per order goal, holding its swing cooldown and repath timer.
 * Melee units swing themselves (they may have no attack goal of their own). Ranged units ({@link RangedAttackMob})
 * shoot themselves too, because the order goal holds MOVE and LOOK and so blocks their own bow and crossbow goals
 * (#467); a crossbow is loaded with an arrow for each shot, as the mob's own goal would. Others are given the target.
 * Drill (#1048): a volley looses the mob's own free arrows at a spot on the beat ({@link Volley}); a shield wall stands
 * at its slot facing one way with the off-hand shield raised.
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
    /** Whether this goal raised the unit's shield or bow, so only what it raised is lowered. */
    private boolean braced, drawn;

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
        double pace = Commanding.pace(mob, SPEED);
        if (repath <= 0 || mob.getNavigation().isDone()) {
            if (near(to, 2.0)) {
                mob.getMoveControl().setWantedPosition(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, pace);
                return;
            }
            Path path = mob.getNavigation().createPath(to, 0);
            if (path != null) mob.getNavigation().moveTo(path, pace);
            repath = 20;
        }
    }

    boolean near(BlockPos p, double d) {
        return mob.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5) <= d * d;
    }

    void stop() {
        mob.getNavigation().stop();
        mob.setTarget(null);
        lower();
        ease();
    }

    // --- drill (#1048) ---

    /** A bow, crossbow or other projectile weapon in either hand, or empty. */
    static ItemStack rangedWeapon(LivingEntity e) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = e.getItemInHand(hand);
            if (s.getItem() instanceof ProjectileWeaponItem) return s;
        }
        return ItemStack.EMPTY;
    }

    /** A shield (anything that can block) in the off hand. */
    static boolean shielded(LivingEntity e) {
        return e.getOffhandItem().canPerformAction(ItemAbilities.SHIELD_BLOCK);
    }

    /**
     * Volley at {@code spot}: out of reach, walk toward it; in reach, stand, face it, bow up, and loose on the beat.
     * False once the unit holds no ranged weapon.
     */
    boolean volley(BlockPos spot) {
        ItemStack weapon = rangedWeapon(mob);
        if (weapon.isEmpty()) return false;
        Vec3 aim = Vec3.atBottomCenterOf(spot);
        mob.setTarget(null);
        if (!Volley.inReach(aim.x - mob.getX(), aim.z - mob.getZ())) {
            ease();
            walk(spot);
            return true;
        }
        mob.getNavigation().stop();
        mob.setAggressive(true);
        drawn = true;
        mob.getLookControl().setLookAt(aim.x, aim.y + 2, aim.z);
        if (Volley.looses(mob.level().getGameTime())) loose(weapon, aim);
        return true;
    }

    /** One arrow in a high arc onto {@code aim}, the mob's own (free, unpickable), as a skeleton's shot is. */
    private void loose(ItemStack weapon, Vec3 aim) {
        ItemStack ammo = mob.getProjectile(weapon);
        if (ammo.isEmpty()) ammo = new ItemStack(Items.ARROW);
        AbstractArrow arrow = ProjectileUtil.getMobArrow(mob, ammo, 1.0F, weapon);
        if (weapon.getItem() instanceof ProjectileWeaponItem w) arrow = w.customArrow(arrow, ammo, weapon);
        var dir = Volley.aim(aim.x - arrow.getX(), aim.y - arrow.getY(), aim.z - arrow.getZ(), Volley.SPEED);
        if (dir.isEmpty()) return;
        double[] d = dir.get();
        arrow.shoot(d[0], d[1], d[2], (float) Volley.SPEED, Volley.SPREAD);
        mob.swing(weapon == mob.getMainHandItem() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        mob.playSound(weapon.getItem() instanceof CrossbowItem ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.SKELETON_SHOOT,
                1.0F, 1.0F / (mob.getRandom().nextFloat() * 0.4F + 0.8F));
        mob.level().addFreshEntity(arrow);
    }

    /**
     * Stands at {@code at} square to {@code faces}: body, head and look turned toward it (a wall bearer, a drawn
     * formation's unit on arrival, #2619).
     */
    void face(BlockPos at, BlockPos faces) {
        float yaw = (float) (Mth.atan2(-(faces.getX() - at.getX()), faces.getZ() - at.getZ()) * Mth.RAD_TO_DEG);
        mob.setYRot(yaw);
        mob.yBodyRot = yaw;
        mob.setYHeadRot(yaw);
        mob.getLookControl().setLookAt(faces.getX() + 0.5, mob.getEyeY(), faces.getZ() + 0.5);
    }

    /**
     * Shield wall slot {@code slot}: walk there shield down, then stand square to {@code faces} with the shield
     * raised, chasing nothing. False once the off hand holds no shield.
     */
    boolean wall(BlockPos slot, BlockPos faces) {
        if (!shielded(mob)) {
            lower();
            return false;
        }
        mob.setTarget(null);
        if (!near(slot, 1.0)) {
            lower();
            walk(slot);
            return true;
        }
        mob.getNavigation().stop();
        face(slot, faces);
        if (!mob.isUsingItem()) {
            mob.startUsingItem(InteractionHand.OFF_HAND);
            braced = true;
        }
        return true;
    }

    /** Lowers a shield this goal raised (the wall broke or the order changed). */
    void lower() {
        if (braced && mob.isUsingItem() && mob.getUsedItemHand() == InteractionHand.OFF_HAND) mob.stopUsingItem();
        braced = false;
    }

    /** Lowers a bow this goal drew for a volley. */
    void ease() {
        if (drawn) mob.setAggressive(false);
        drawn = false;
    }
}
