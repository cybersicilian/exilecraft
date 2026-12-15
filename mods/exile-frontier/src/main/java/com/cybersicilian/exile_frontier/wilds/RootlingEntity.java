package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;

/**
 * A rootling (#2487, docs/progression/balance/roster.json): a squat, mole-footed burrower that dens among the roots
 * of old trees and comes up as a band when timber falls near the den ({@link RootlingWake}).
 * <ul>
 *   <li><b>Rootling</b> ({@code Radicipes vulgaris}, swarm, Acts 0-1): chitters and rushes as one of a band
 *   ({@link RootlingBand}); alone it backs off and waits for the others.</li>
 *   <li><b>Rootling Mender</b> ({@code R. medicus}, skirmisher, Acts 0-2): keeps the band between itself and the fight
 *   and stops, visibly, to lick sap onto a hurt bandmate ({@link RootlingMend}). Kill it first.</li>
 *   <li><b>Stump Brute</b> ({@code R. robustus}, bruiser, Acts 1-2): digs its claws in, then heaves a clod of earth
 *   and roots at the farthest target ({@link BruteHeave}).</li>
 * </ul>
 * Break its claws ({@link WildParts#CLAWS}) and the Brute cannot heave; a Rootling's bite is halved.
 */
public class RootlingEntity extends WildBeast {
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private Goal verb;

    public RootlingEntity(EntityType<? extends RootlingEntity> type, Level level) {
        super(type, level, "rootling",
                type == WildFauna.ROOTLING_MENDER.get() ? "tend" : type == WildFauna.STUMP_BRUTE.get() ? "dig" : "chitter",
                type == WildFauna.ROOTLING_MENDER.get() ? "mend" : type == WildFauna.STUMP_BRUTE.get() ? "heave" : "rush");
    }

    /** The Rootling: a swarm mob of Acts 0 and 1, a nuisance alone and a danger in fives. */
    public static AttributeSupplier.Builder rootling() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 9.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    /** The Mender: a skirmisher that barely bites; its harm is the band it keeps standing. */
    public static AttributeSupplier.Builder mender() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 1.5)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    /** The Stump Brute: a bruiser of Acts 1 and 2. */
    public static AttributeSupplier.Builder stumpBrute() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    public boolean mends() {
        return getType() == WildFauna.ROOTLING_MENDER.get();
    }

    public boolean heaves() {
        return getType() == WildFauna.STUMP_BRUTE.get();
    }

    Goal verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return heaves() ? WildParts.STUMP_BRUTE : WildParts.ROOTLING;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        if (getType() == WildFauna.ROOTLING_MENDER.get()) {
            verb = new RootlingMend(this);
            goalSelector.addGoal(2, verb);
            goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, 7.0F, 1.0, 1.25));
        } else if (getType() == WildFauna.STUMP_BRUTE.get()) {
            verb = new BruteHeave(this);
            goalSelector.addGoal(2, verb);
            goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        } else {
            verb = new RootlingBand(this);
            goalSelector.addGoal(2, verb);
            // Alone it backs off; the band's rush (above) outranks this while there is a band.
            goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, 6.0F, 1.0, 1.2));
        }
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** A Rootling with broken claws bites for half. */
    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity victim) {
        if (!heaves() && !mends() && broken(WildParts.CLAWS) && victim instanceof LivingEntity living) {
            return strike(living, 0.5F);
        }
        return super.doHurtTarget(victim);
    }

    /** Any blow that lands stops a Mender's tending. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && verb instanceof RootlingMend mend) mend.struck();
        return hit;
    }

    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        boolean hit = super.hurtPart(part, source, amount);
        if (hit && verb instanceof RootlingMend mend) mend.struck();
        return hit;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ARMADILLO_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ARMADILLO_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ARMADILLO_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.ARMADILLO_STEP, 0.15F, heaves() ? 0.6F : 1.3F);
    }

    @Override
    public float getVoicePitch() {
        return heaves() ? 0.5F : mends() ? 1.2F : 1.5F + (random.nextFloat() - 0.5F) * 0.2F;
    }
}
