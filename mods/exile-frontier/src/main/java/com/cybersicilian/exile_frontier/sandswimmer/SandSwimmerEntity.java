package com.cybersicilian.exile_frontier.sandswimmer;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedMob;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A sand-swimmer (#2183, {@code Psammonectes insidians}): under loose sand it is unseen and out of reach, and swims to
 * footfall ({@link SandSwim}). Up, its maw ({@link SandSwimmers#MAW}) is open to blows. Stone underfoot, a thumper or a
 * struck drum makes it breach where it can't follow, and it lies stranded a while before it can sink again.
 */
public class SandSwimmerEntity extends PartedMob implements GeoEntity {
    static final byte TELL = 71, ACT = 72;
    private static final EntityDataAccessor<Boolean> BURIED = SynchedEntityData.defineId(SandSwimmerEntity.class,
            EntityDataSerializers.BOOLEAN);
    private static final String CLIP = "animation." + SandSwimmers.MODEL + ".";
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** No initializer: made on first use, after construction. */
    private SandSwim swim;

    public SandSwimmerEntity(EntityType<? extends SandSwimmerEntity> type, Level level) {
        super(type, level);
        setBuried(true);
    }

    /** Acts 3-4: about 12% of an on-band player a breach (1.5 times its bite). */
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.MOVEMENT_SPEED, 0.16)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    SandSwim swim() {
        if (swim == null) swim = new SandSwim(this);
        return swim;
    }

    public boolean buried() {
        return entityData.get(BURIED);
    }

    void setBuried(boolean buried) {
        entityData.set(BURIED, buried);
        setInvisible(buried);
        setSilent(buried);
        setNoGravity(buried);
    }

    void tell() {
        level().broadcastEntityEvent(this, TELL);
    }

    void act() {
        level().broadcastEntityEvent(this, ACT);
    }

    /** A blow of {@code weight} times its attack damage on {@code victim}, as its own bite. */
    boolean strike(LivingEntity victim, float weight) {
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return SandSwimmers.PARTS;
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
                return swim().fighting() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return swim().fighting() && super.canContinueToUse();
            }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (level() instanceof ServerLevel level) swim().tick(level);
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
        if (!buried()) swim().restoreSurface();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return buried() ? null : SoundEvents.HUSK_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.HUSK_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.HUSK_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }

    // ---- model: the shared one's clips ----

    @Override
    public void handleEntityEvent(byte id) {
        if (id == TELL) triggerAnim("action", "tell");
        else if (id == ACT) triggerAnim("action", "act");
        else super.handleEntityEvent(id);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation idle = RawAnimation.begin().thenLoop(CLIP + "idle"), walk = RawAnimation.begin().thenLoop(CLIP + "walk");
        controllers.add(new AnimationController<>(this, "move", 3, state -> state.setAndContinue(state.isMoving() ? walk : idle)));
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("tell", RawAnimation.begin().thenPlay(CLIP + "tremble"))
                .triggerableAnim("act", RawAnimation.begin().thenPlay(CLIP + "burst")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
