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

/**
 * A Moon ram (#2654, docs/progression/balance/roster.json): a horned grazer of the crater walls, lesser kin of the
 * Selenarch.
 * <ul>
 *   <li><b>Moonram</b> ({@code Selenaries vulgaris}, common): paws and lowers its head, then charges in a straight
 *   line; its butt <b>launches</b> ({@link RamCharge}).</li>
 *   <li><b>Ringhorn</b> ({@code S. anulicornis}, bruiser): the herd's old ram. It rears, and its stamp throws everyone
 *   in the ring of cracked dust up into a slow fall ({@link RamStamp}).</li>
 * </ul>
 * Break its horns ({@link MoonParts#HORNS}) and the Moonram's butt is an ordinary blow, the Ringhorn's ring half as wide.
 */
public class RamEntity extends MoonBeast {
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private Goal verb;

    public RamEntity(EntityType<? extends RamEntity> type, Level level) {
        super(type, level, "moon_ram", type == MoonFauna.RINGHORN.get() ? "rear" : "lower",
                type == MoonFauna.RINGHORN.get() ? "stamp" : "charge");
    }

    /** The Moonram: 12% of an on-band Act 9 player a butt, before the throw. */
    public static AttributeSupplier.Builder moonram() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 90.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** The Ringhorn: a bruiser, 15% of an on-band player a stamp. */
    public static AttributeSupplier.Builder ringhorn() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 160.0)
                .add(Attributes.ARMOR, 14.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** The Ringhorn's form: it stamps instead of charging. */
    public boolean stamps() {
        return getType() == MoonFauna.RINGHORN.get();
    }

    Goal verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return getType() == MoonFauna.RINGHORN.get() ? MoonParts.RINGHORN : MoonParts.RAM;
    }

    @Override
    protected void registerGoals() {
        verb = getType() == MoonFauna.RINGHORN.get() ? new RamStamp(this) : new RamCharge(this);
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, verb);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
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
        return SoundEvents.GOAT_SCREAMING_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GOAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GOAT_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.GOAT_STEP, 0.2F, 0.6F);
    }

    @Override
    public float getVoicePitch() {
        return stamps() ? 0.5F : 0.7F;
    }
}
