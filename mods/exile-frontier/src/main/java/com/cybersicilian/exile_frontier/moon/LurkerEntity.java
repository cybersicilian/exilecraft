package com.cybersicilian.exile_frontier.moon;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;

/**
 * A Mare Lurker (#2654, {@code Fossorimare insidians}, bruiser, docs/progression/balance/roster.json): it lies under
 * the Moon's dark plains, unseen and out of reach, and bursts up under whoever stands still too long
 * ({@link LurkerAmbush}). Up, it fights where it stands and its maw ({@link MoonParts#MAW}) is open to blows; then it
 * sinks again. Buried, nothing can touch it.
 */
public class LurkerEntity extends MoonBeast {
    private static final EntityDataAccessor<Boolean> BURIED = SynchedEntityData.defineId(LurkerEntity.class,
            EntityDataSerializers.BOOLEAN);
    /** No initializer: it is made on first use, after construction. */
    private LurkerAmbush ambush;

    public LurkerEntity(EntityType<? extends LurkerEntity> type, Level level) {
        super(type, level, "mare_lurker", "tremble", "burst");
        setBuried(true);
    }

    /** 20% of an on-band Act 9 player a burst (1.5 times its bite), and it bites hard while up. */
    public static AttributeSupplier.Builder mareLurker() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 140.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.12)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    LurkerAmbush ambush() {
        if (ambush == null) ambush = new LurkerAmbush(this);
        return ambush;
    }

    public boolean buried() {
        return entityData.get(BURIED);
    }

    void setBuried(boolean buried) {
        entityData.set(BURIED, buried);
        setInvisible(buried);
        setSilent(buried);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return MoonParts.LURKER;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BURIED, true);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            public boolean canUse() {
                return !buried() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !buried() && super.canContinueToUse();
            }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (level() instanceof ServerLevel level) ambush().tick(level);
    }

    // ---- buried: out of reach ----

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !buried() && super.hurt(source, amount);
    }

    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        return !buried() && super.hurtPart(part, source, amount);
    }

    @Override
    public boolean isPickable() {
        return !buried() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return !buried() && super.isPushable();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return buried() && super.removeWhenFarAway(distance);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Buried", buried());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setBuried(!tag.contains("Buried") || tag.getBoolean("Buried"));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return buried() ? null : SoundEvents.RAVAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }
}
