package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An ash kite (#2487, docs/progression/balance/roster.json): a bare-headed carrion bird that follows smoke over burnt
 * ground. It flies, and never falls.
 * <ul>
 *   <li><b>Ashpicker</b> ({@code Cineraetus minor}, swarm, Acts 7-8): circles overhead and comes down only on someone
 *   under half health ({@link AshpickerStoop}). Stay mended and they stay up.</li>
 *   <li><b>Pyre Kite</b> ({@code C. flabellans}, skirmisher, Acts 6-8): lands beside burning ground, spreads its wings
 *   and fans the flames along a lane toward its target ({@link PyreFan}).</li>
 *   <li><b>Bonebreaker</b> ({@code C. ossifragus}, bruiser, Acts 7-8): carries a stone up and lets it go over its
 *   target, its shadow on the ground the whole way down ({@link BoneDrop}).</li>
 * </ul>
 * Break its wings ({@link WildParts#WINGS}) and it flies at half speed and cannot carry a stone up.
 */
public class KiteEntity extends WildBeast {
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private Goal verb;

    public KiteEntity(EntityType<? extends KiteEntity> type, Level level) {
        super(type, level, "ash_kite",
                type == WildFauna.PYRE_KITE.get() ? "spread" : type == WildFauna.BONEBREAKER.get() ? "clutch" : "circle",
                type == WildFauna.PYRE_KITE.get() ? "beat" : type == WildFauna.BONEBREAKER.get() ? "drop" : "stoop");
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    /** The Ashpicker: a swarm mob of Acts 7 and 8, frail and in flocks of six. */
    public static AttributeSupplier.Builder ashpicker() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 45.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    /** The Pyre Kite: a skirmisher of Acts 6 to 8; its beak is poor, the fire it drives is the danger. */
    public static AttributeSupplier.Builder pyreKite() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 90.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FLYING_SPEED, 0.45)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** The Bonebreaker: a bruiser of Acts 7 and 8, heavy and slow to climb. */
    public static AttributeSupplier.Builder bonebreaker() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 300.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FLYING_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 18.0)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    Goal verb() {
        return verb;
    }

    /** Flies toward {@code at} at {@code speed} times its flying speed. */
    void flyTo(Vec3 at, double speed) {
        getMoveControl().setWantedPosition(at.x, at.y, at.z, speed);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return getType() == WildFauna.PYRE_KITE.get() ? WildParts.PYRE_KITE
                : getType() == WildFauna.BONEBREAKER.get() ? WildParts.BONEBREAKER : WildParts.ASHPICKER;
    }

    /** Broken wings: it flies at half speed from then on (the halved speed is saved with its attributes). */
    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!zone.equals(WildParts.WINGS)) return;
        AttributeInstance speed = getAttribute(Attributes.FLYING_SPEED);
        if (speed != null) speed.setBaseValue(speed.getBaseValue() * 0.5);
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
        if (getType() == WildFauna.PYRE_KITE.get()) {
            verb = new PyreFan(this);
        } else if (getType() == WildFauna.BONEBREAKER.get()) {
            verb = new BoneDrop(this);
        } else {
            verb = new AshpickerStoop(this);
        }
        goalSelector.addGoal(2, verb);
        // The Ashpicker never closes but by its stoop; the others peck when their verb has nothing to work with.
        if (getType() != WildFauna.ASHPICKER.get()) goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** A blow that lands on a climbing Bonebreaker makes it drop its stone short. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && verb instanceof BoneDrop drop) drop.struck();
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
        return SoundEvents.PARROT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PHANTOM_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return getType() == WildFauna.BONEBREAKER.get() ? 0.5F : getType() == WildFauna.PYRE_KITE.get() ? 0.8F : 1.5F;
    }
}
