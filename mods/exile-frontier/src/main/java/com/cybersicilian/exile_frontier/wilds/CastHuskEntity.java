package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The Cast Husk (docs/plans/mob-rosters.md, Act 4; {@code Fusilis vacuus}, common, Acts 4-5): a hollow iron figure
 * the Foundry poured and never finished. Its verb is <b>plate</b>: a blow struck with an edge (a held item in
 * {@link CastingsFauna#GLANCES_OFF_PLATE}: swords, axes, the pack's blades) glances off its shell with a clang and
 * sparks and does {@link #GLANCE} of its damage. Any other blow goes through whole: a mace or hammer, a war pick or
 * spear, an arrow. {@link #DENTS} such blows knock the plate off (its pose, {@link #dented}), and then an edge bites
 * too, until a Clinker plates it again ({@link #rearm}). Where it falls a Mouldmaker can stand another up
 * ({@link CastingsFauna#fell}); a Husk made that way drops nothing.
 */
public class CastHuskEntity extends RingBeast implements CastingsFauna.Cast {
    static final float GLANCE = 0.2F, REARM = 8.0F;
    static final int DENTS = 3;
    private int dents;
    private boolean recast;

    public CastHuskEntity(EntityType<? extends CastHuskEntity> type, Level level) {
        super(type, level, "cast_husk", "clang", "dent");
    }

    public static AttributeSupplier.Builder castHusk() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    /** Whether its plate has been knocked off. The renderer hides the plate then. */
    public boolean dented() {
        return posed();
    }

    /** It walks and fights with its plate off. */
    @Override
    boolean stillWhilePosed() {
        return false;
    }

    /** Whether a Clinker has anything to mend here. */
    boolean needsPlate() {
        return isAlive() && (posed() || getHealth() < getMaxHealth());
    }

    /** A Clinker settles on it: the plate is whole again, and {@link #REARM} health with it. */
    void rearm() {
        setPosed(false);
        dents = 0;
        heal(REARM);
        playSound(SoundEvents.IRON_GOLEM_REPAIR, 1.0F, 1.2F);
    }

    /** A Mouldmaker stood this one up: it drops nothing. */
    void markRecast() {
        recast = true;
    }

    /** Whether {@code source} is a blow struck in the hand with an edge. */
    static boolean edged(DamageSource source) {
        return source.getDirectEntity() instanceof LivingEntity striker
                && striker.getMainHandItem().is(CastingsFauna.GLANCES_OFF_PLATE);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return CastingsParts.CAST_HUSK;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || posed() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        Vec3 chest = position().add(0.0, getBbHeight() * 0.6, 0.0);
        if (edged(source)) {
            tell();
            playSound(SoundEvents.ANVIL_LAND, 0.5F, 1.7F);
            puff(ParticleTypes.ELECTRIC_SPARK, chest, 8, 0.3);
            return super.hurt(source, amount * GLANCE);
        }
        boolean hit = super.hurt(source, amount);
        if (hit && isAlive() && source.getDirectEntity() != null && ++dents >= DENTS) {
            setPosed(true);
            act();
            playSound(SoundEvents.ANVIL_BREAK, 0.8F, 1.2F);
            puff(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()), chest, 16, 0.3);
        }
        return hit;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide) CastingsFauna.fell(level(), blockPosition());
    }

    @Override
    protected boolean shouldDropLoot() {
        return !recast && super.shouldDropLoot();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Dents", dents);
        tag.putBoolean("Recast", recast);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        dents = tag.getInt("Dents");
        recast = tag.getBoolean("Recast");
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.CHAIN_STEP;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 1.4F;
    }
}
