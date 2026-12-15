package com.cybersicilian.exile_frontier.wilds;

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
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Gloamhound (docs/plans/mob-rosters.md; {@code Canis vespertinus}, the Wake's rare spawn, Acts 0-3): a black
 * dog the size of a calf, after the Black Shuck of the old roads. It walks the open ground at night and stalks
 * ({@link GloamStalk}): it keeps pace at the edge of sight, walks when its quarry walks and stands when they stand,
 * and charges whoever runs or turns their back on it. It will not go into firelight.
 *
 * <p>It is banded two acts above the Wake on purpose: a "not yet" (mobs-for-scaling P7) that a new exile survives
 * by backing away, facing it, to a fire, and comes back for with Act 2's kit. Its head is a weak spot
 * ({@link LandfallParts#HEAD}), which rewards whoever stands and faces it. It burns off with the dawn.
 */
public class GloamhoundEntity extends WildBeast {
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private GloamStalk verb;

    public GloamhoundEntity(EntityType<? extends GloamhoundEntity> type, Level level) {
        super(type, level, "gloamhound", "growl", "charge");
    }

    public static AttributeSupplier.Builder gloamhound() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    GloamStalk verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return LandfallParts.GLOAMHOUND;
    }

    @Override
    protected void registerGoals() {
        verb = new GloamStalk(this);
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, verb);
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    /** Struck, it stops stalking and comes straight on. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && source.getEntity() instanceof Player) verb.provoked();
        return hit;
    }

    /** It is a thing of the night: daylight on open ground unmakes it, unless it was made to persist. */
    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && tickCount % 40 == 0 && level().isDay() && level().canSeeSky(blockPosition())
                && !isPersistenceRequired()) {
            puff(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, position().add(0.0, 0.7, 0.0), 20, 0.5);
            discard();
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null; // it makes no sound until it growls
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WOLF_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WOLF_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        // silent-footed
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }
}
