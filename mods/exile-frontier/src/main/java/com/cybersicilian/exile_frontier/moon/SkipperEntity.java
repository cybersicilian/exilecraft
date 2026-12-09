package com.cybersicilian.exile_frontier.moon;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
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

/**
 * A regolith skipper (#2654, docs/progression/balance/roster.json): a many-legged leaper of the Moon's grey plains.
 * <ul>
 *   <li><b>Dustskipper</b> ({@code Saltiregolus pulverulentus}, swarm): pounces from afar onto its mark
 *   ({@link SkipperPounce}).</li>
 *   <li><b>Shardskipper</b> ({@code S. caecans}, skirmisher): lands short of its prey and kicks up a blinding cloud of
 *   regolith, then leaps again from inside it.</li>
 * </ul>
 * Break its legs ({@link MoonParts#LEGS}) and it can only scuttle and bite. Its fall costs it nothing.
 */
public class SkipperEntity extends MoonBeast {
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private SkipperPounce pounce;

    public SkipperEntity(EntityType<? extends SkipperEntity> type, Level level) {
        super(type, level, "regolith_skipper", "crouch", "leap");
    }

    /** The Dustskipper: a swarm mob, 8% of an on-band Act 9 player a pounce (the Selenarch's 20 is 30%). */
    public static AttributeSupplier.Builder dustskipper() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 5.5)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** The Shardskipper: a skirmisher, tougher and weaker in the bite; its cloud is the danger. */
    public static AttributeSupplier.Builder shardskipper() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 48.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** The Shardskipper's form: lands short and blinds. */
    public boolean blinds() {
        return getType() == MoonFauna.SHARDSKIPPER.get();
    }

    SkipperPounce pounce() {
        return pounce;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return MoonParts.SKIPPER;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        pounce = new SkipperPounce(this);
        goalSelector.addGoal(2, pounce);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SILVERFISH_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BONE_BLOCK_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SILVERFISH_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.SAND_STEP, 0.15F, 1.6F);
    }

    @Override
    public float getVoicePitch() {
        return 0.7F + (random.nextFloat() - 0.5F) * 0.2F;
    }
}
