package com.cybersicilian.exile_frontier.moon;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;

/**
 * A vacuum drifter (#2654, docs/progression/balance/roster.json): a translucent swimmer of the airless places, from
 * the End to the Moon. It flies, never falls, and has no lungs.
 * <ul>
 *   <li><b>Airleech</b> ({@code Hirudovacuus spiritivorus}, skirmisher, Acts 8-10): drifts close and latches on, then
 *   drinks its host's suit air ({@link DrifterLatch}) until it is struck off.</li>
 *   <li><b>Tidewraith</b> ({@code H. aestuans}, common): circles slowly and pulls whoever is near it inward, off any
 *   ledge between ({@link DrifterPull}).</li>
 * </ul>
 * Break its fins ({@link MoonParts#FINS}) and it drifts at half speed.
 */
public class DrifterEntity extends MoonBeast {
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private Goal verb;

    public DrifterEntity(EntityType<? extends DrifterEntity> type, Level level) {
        super(type, level, "vacuum_drifter", type == MoonFauna.TIDEWRAITH.get() ? "gather" : "lunge",
                type == MoonFauna.TIDEWRAITH.get() ? "pull" : "latch");
        moveControl = new FlyingMoveControl(this, 10, true);
        setNoGravity(true);
    }

    /** The Airleech: small and frail; its harm is the air it drinks. */
    public static AttributeSupplier.Builder airleech() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.5)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** The Tidewraith: a slow, sturdy drifter whose touch stings; its pull is the danger. */
    public static AttributeSupplier.Builder tidewraith() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 70.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FLYING_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** The Tidewraith's form: it pulls instead of latching. */
    public boolean pulls() {
        return getType() == MoonFauna.TIDEWRAITH.get();
    }

    Goal verb() {
        return verb;
    }

    /** How fast it drifts now: half, once its fins are broken. */
    double drift() {
        return broken(MoonParts.FINS) ? 0.5 : 1.0;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return pulls() ? MoonParts.DRIFTER : MoonParts.AIRLEECH;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setCanPassDoors(true);
        return nav;
    }

    @Override
    protected void registerGoals() {
        verb = getType() == MoonFauna.TIDEWRAITH.get() ? new DrifterPull(this) : new DrifterLatch(this);
        goalSelector.addGoal(2, verb);
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Any blow that lands knocks a latched Airleech off its host. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && verb instanceof DrifterLatch latch) latch.struck();
        return hit;
    }

    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        boolean hit = super.hurtPart(part, source, amount);
        if (hit && verb instanceof DrifterLatch latch) latch.struck();
        return hit;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.PHANTOM_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SLIME_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SLIME_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return pulls() ? 0.5F : 1.6F;
    }
}
