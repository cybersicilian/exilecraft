package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.ooze.OozeInside.Face;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A gel cork (docs/bosses/02-ooze-regent.md § Adds): a squat dome of the Regent's gel round a knot of its clot, popped
 * off its top tier ({@link OozeCorks}). It tumbles through a 20-tick arc, lands, then hops to the nearest open face
 * that has no cork and <b>seats</b> on it, flattened over the opening: while it sits there nobody can walk in through
 * that face ({@link OozeInside}). Two sword hits or one full-drawn arrow kill it. It bites whoever touches it for 5%
 * of an on-band player's health, once every {@link #BITE_COOLDOWN} ticks. When the face shuts it drops off and looks
 * for the next. If its Regent dies it turns harmless; if its Regent is gone (a reset, unloaded) it dissolves.
 */
public class GelCorkEntity extends Monster implements GeoEntity {
    /** Ticks between bites, and between its hops. */
    static final int BITE_COOLDOWN = 40, HOP_EVERY = 12;
    /** Its bite: 5% of an on-band player, a fifth of the Regent's 25% Settle. */
    static final float BITE = 0.2F;
    /** How near a face's spot it must hop to seat there. */
    static final double SEAT_REACH = 0.8;
    /** Ticks it outlives a Regent it can't find. */
    private static final int LOST = 40;

    private static final EntityDataAccessor<Byte> SEAT = SynchedEntityData.defineId(GelCorkEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(GelCorkEntity.class, EntityDataSerializers.BYTE);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.gel_cork.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.gel_cork.walk");
    private static final RawAnimation SEATED = RawAnimation.begin().thenPlayAndHold("animation.gel_cork.seat");
    private static final byte NONE = -1, EV_POP = 70, EV_BITE = 71;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID regentId;
    private int biteIn, hopIn, lost, tumbling;
    private boolean passive;

    public GelCorkEntity(EntityType<? extends GelCorkEntity> type, Level level) {
        super(type, level);
    }

    /** Health: two on-band sword hits at Act 1, or one full-drawn arrow. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SEAT, NONE);
        builder.define(VARIANT, (byte) 0);
    }

    /** Popped off {@code regent}'s top: it belongs to that Regent and wears its skin. */
    void bind(OozeRegentEntity regent) {
        regentId = regent.getUUID();
        entityData.set(VARIANT, (byte) regent.variant().ordinal());
        tumbling = OozeCorks.ARC;
    }

    /** Plays its tumble off the top on every client (once it is in the world). */
    void popped() {
        level().broadcastEntityEvent(this, EV_POP);
    }

    boolean servedBy(OozeRegentEntity regent) {
        return regent.getUUID().equals(regentId);
    }

    /** The face it sits on, or null. */
    @Nullable Face seat() {
        byte s = entityData.get(SEAT);
        return s < 0 ? null : Face.values()[s];
    }

    /** GameTests: seats it on {@code face} at once, as if it had hopped there. */
    void seatForTest(Face face) {
        tumbling = 0;
        setSeat(face);
    }

    private void setSeat(@Nullable Face face) {
        entityData.set(SEAT, face == null ? NONE : (byte) face.ordinal());
    }

    public OozeRegentEntity.Variant variant() {
        return OozeRegentEntity.Variant.of(entityData.get(VARIANT));
    }

    /** Its Regent fell: it stops biting and seating, and only wanders (a jar may take it, as decor). */
    void pacify() {
        passive = true;
        setSeat(null);
        setTarget(null);
        setPersistenceRequired();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        OozeRegentEntity regent = regentId == null ? null
                : level.getEntity(regentId) instanceof OozeRegentEntity r && r.isAlive() ? r : null;
        if (regent == null && !passive) {
            if (++lost > LOST) dissolve(level);
            return;
        }
        lost = 0;
        if (passive) return;
        if (biteIn > 0) biteIn--;
        if (tumbling > 0 && !onGround()) {
            tumbling--;
            return;
        }
        tumbling = 0;
        bite(level, regent);
        Face seat = seat();
        if (seat != null) {
            if (!regent.inside().isOpen(seat)) {
                setSeat(null); // the face shut under it: it drops off
                hopIn = HOP_EVERY;
                return;
            }
            Vec3 at = regent.inside().faceAt(seat);
            setPos(at.x, getY(), at.z);
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        Face want = regent.corks().freeFace(position());
        if (want == null) return;
        Vec3 at = regent.inside().faceAt(want);
        Vec3 off = new Vec3(at.x - getX(), 0.0, at.z - getZ());
        if (off.length() <= SEAT_REACH && onGround()) {
            setSeat(want);
            OozeRig.sound(level, at, "cork_seat", 1.0F, 1.0F);
            return;
        }
        if (onGround() && --hopIn <= 0) {
            hopIn = HOP_EVERY;
            Vec3 step = off.length() > 1.6 ? off.normalize().scale(0.35) : off.scale(0.2);
            setDeltaMovement(step.x, 0.4, step.z);
            setYRot((float) (Math.atan2(off.z, off.x) * 180.0 / Math.PI) - 90.0F);
            hasImpulse = true;
        }
    }

    /** Whoever touches it is bitten, once every {@link #BITE_COOLDOWN} ticks. */
    private void bite(ServerLevel level, OozeRegentEntity regent) {
        if (biteIn > 0) return;
        Player touching = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.2),
                        p -> p.isAlive() && !p.isSpectator() && !p.isCreative())
                .stream().min(Comparator.comparingDouble(p -> p.distanceToSqr(this))).orElse(null);
        if (touching == null) return;
        biteIn = BITE_COOLDOWN;
        level.broadcastEntityEvent(this, EV_BITE);
        touching.hurt(BossDamage.shot(this, regent, "ooze_regent_cork"), regent.blow(BITE));
    }

    /** It melts back into gel (its Regent is gone). */
    void dissolve(ServerLevel level) {
        level.sendParticles(OozeRig.fx(OozeRig.P_DRIP), getX(), getY() + 0.3, getZ(), 8, 0.3, 0.2, 0.3, 0.02);
        discard();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return seat() == null;
    }

    @Override
    protected void playHurtSound(DamageSource source) {
        OozeRig.sound(level(), position(), "cork_squish", 0.8F, 1.2F);
    }

    /** None of vanilla's: its death clip bursts it with its own ({@code cork_death}, #3024). */
    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return null;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !passive;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EV_POP) triggerAnim("action", "pop");
        else if (id == EV_BITE) triggerAnim("action", "bite");
        else {
            if (id == net.minecraft.world.entity.EntityEvent.DEATH) triggerAnim("action", "death");
            super.handleEntityEvent(id);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (regentId != null) tag.putUUID("Regent", regentId);
        tag.putBoolean("Passive", passive);
        tag.putByte("Variant", entityData.get(VARIANT));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        regentId = tag.hasUUID("Regent") ? tag.getUUID("Regent") : null;
        passive = tag.getBoolean("Passive");
        entityData.set(VARIANT, tag.getByte("Variant"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4, state -> state.setAndContinue(
                seat() != null ? SEATED : state.isMoving() ? WALK : IDLE)));
        AnimationController<GelCorkEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        action.triggerableAnim("pop", RawAnimation.begin().thenPlay("animation.gel_cork.pop"));
        action.triggerableAnim("bite", RawAnimation.begin().thenPlay("animation.gel_cork.bite"));
        action.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold("animation.gel_cork.death"));
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
