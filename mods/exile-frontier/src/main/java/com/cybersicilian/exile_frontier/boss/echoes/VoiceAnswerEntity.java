package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * One of the First Voice's answers (docs/bosses/21-echoes.md § The First Voice; #3111): the same figure (model and
 * clips {@code first_voice}), doing what the Voice does a few ticks later. It can be struck, and a blow on it rings hollow
 * ({@code answer_tink}) and does nothing: only the Voice takes damage. Placed every tick by {@link VoiceFight}; never
 * saved. Folded, it is untargetable and drawn as light. In Dissonant's Two Voices one answer is {@link #real}: the second
 * Voice, whose blows land on the first's health.
 */
public class VoiceAnswerEntity extends Entity implements GeoEntity {
    private static final EntityDataAccessor<Boolean> FOLDED = SynchedEntityData.defineId(VoiceAnswerEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @org.jetbrains.annotations.Nullable EchoEntity owner;
    private boolean real;

    public VoiceAnswerEntity(EntityType<? extends VoiceAnswerEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    void stand(Vec3 at, float yaw) {
        setDeltaMovement(at.subtract(position()));
        setPos(at.x, at.y, at.z);
        setYRot(yaw);
    }

    void act(String clip) {
        triggerAnim("action", clip);
    }

    void fold(boolean folded) {
        entityData.set(FOLDED, folded);
    }

    boolean folded() {
        return entityData.get(FOLDED);
    }

    /** The Voice it answers, so a blow on it can be told to the fight. */
    void owner(EchoEntity voice) {
        this.owner = voice;
    }

    /** Dissonant's Two Voices: this figure is the second real one, and a blow on it lands on the Voice. */
    void real(boolean real) {
        this.real = real;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel level) || folded()) return false;
        if (real && owner != null && owner.isAlive()) return owner.hurt(source, amount);
        BossSound.play(level, position(), "boss.first_voice.answer_tink", 1.0F, 1.6F);
        level.sendParticles(EchoesRig.fx(EchoesRig.P_RING), getX(), getY() + 2.0, getZ(), 6, 0.3, 0.5, 0.3, 0.02);
        if (owner != null && source.getEntity() instanceof net.minecraft.world.entity.player.Player) owner.answerStruck(level);
        return false;
    }

    @Override
    public boolean isPickable() {
        return !folded();
    }

    @Override
    public boolean isAttackable() {
        return !folded();
    }

    @Override
    public boolean canBeHitByProjectile() {
        return !folded();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FOLDED, false);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation idle = RawAnimation.begin().thenLoop("animation.first_voice." + EchoesRig.IDLE);
        controllers.add(new AnimationController<>(this, "move", 5, state -> state.setAndContinue(idle)));
        AnimationController<VoiceAnswerEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        for (String clip : EchoesRig.Echo.VOICE.clips) {
            action.triggerableAnim(clip, RawAnimation.begin().thenPlay("animation.first_voice." + clip));
        }
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
