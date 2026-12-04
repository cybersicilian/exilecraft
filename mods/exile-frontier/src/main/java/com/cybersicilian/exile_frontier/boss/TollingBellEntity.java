package com.cybersicilian.exile_frontier.boss;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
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
 * A bell off the Tolling Ring, drawn by its GeckoLib model ({@code tolling_bell}): a slow sway, and a lunge (draw back,
 * ring forward) with its mouth lit. Two kinds:
 *
 * <ul>
 *   <li>A <b>loose bell</b>, broken off at a phase change: it flies at you through walls and rings on contact.
 *   <li>A bell <b>out on a sortie</b> (#2038), still the Ring's: it flies the line its hum drew, striking whoever it
 *       passes, rests where it lands (hits on it are hits on that bell of the Ring), then flies home to its hook. Cut
 *       its hoop segment while it's out and it can't go home: it drops and lies silent. A sortie isn't saved: a Ring
 *       loaded again has every bell on its hook.
 * </ul>
 */
public class TollingBellEntity extends Monster implements GeoEntity {
    private static final int LIFETIME = 2400;
    /** Entity event for a melee hit (vanilla's own number for it); starts the lunge. */
    private static final byte ATTACK_EVENT = 4;
    /** A sortie's share of a struck player's health. */
    private static final float STRIKE = 0.2F;
    /** How long a grounded bell lies before it's gone. */
    private static final int SILENT_TICKS = 100;
    /** Client: it lies grounded, still. */
    private static final EntityDataAccessor<Boolean> GROUNDED = SynchedEntityData.defineId(TollingBellEntity.class,
            EntityDataSerializers.BOOLEAN);
    private int attackCooldown;

    private enum Stage { LOOSE, FLYING, RESTING, HOMING, GROUNDED }

    private Stage stage = Stage.LOOSE;
    private @Nullable TollingRingEntity ring;
    private int hook = -1;
    private Vec3 from = Vec3.ZERO;
    private Vec3 to = Vec3.ZERO;
    private int stageTicks;
    private final Set<UUID> struck = new HashSet<>();

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.tolling_bell.idle");
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    /** Client: when its last lunge began. */
    private int lungeAt = -100;

    public TollingBellEntity(EntityType<? extends TollingBellEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GROUNDED, false);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    /** Server: sends this bell, the Ring's bell {@code hook}, along the line from its hook to {@code to}. */
    void sortie(TollingRingEntity ring, int hook, Vec3 from, Vec3 to) {
        this.ring = ring;
        this.hook = hook;
        this.from = from;
        this.to = to;
        stage = Stage.FLYING;
        stageTicks = 0;
        moveTo(from.x, from.y, from.z, ring.getYRot(), 0.0F);
    }

    /** Server: its chain has snapped (the Breaking came while it was out), so it's a loose bell from here. */
    void untether() {
        stage = Stage.LOOSE;
        ring = null;
        hook = -1;
    }

    /** Server: its hoop segment is gone, so it can't go home: it drops where it is and lies silent. */
    void ground() {
        stage = Stage.GROUNDED;
        stageTicks = 0;
        ring = null;
        hook = -1;
        setNoGravity(false);
        entityData.set(GROUNDED, true);
        playSound(SoundEvents.ANVIL_LAND, 1.0F, 0.5F);
    }

    /** A loose bell, hunting: the Ring's shield holds while any rings. */
    public boolean ringing() {
        return stage == Stage.LOOSE;
    }

    /** Out on a sortie and resting where it landed: the window to hit it. */
    public boolean resting() {
        return stage == Stage.RESTING;
    }

    /** Dropped silent, its hoop cut while it was out. */
    public boolean grounded() {
        return entityData.get(GROUNDED);
    }

    /** Which of the Ring's bells this is while out on a sortie, else -1. */
    public int hook() {
        return hook;
    }

    @Override
    public void tick() {
        noPhysics = !grounded();
        super.tick();
    }

    /** Client: it is lunging, so its mouth lights. */
    public boolean lunging() {
        return tickCount - lungeAt < 12;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        level().broadcastEntityEvent(this, ATTACK_EVENT);
        return super.doHurtTarget(target);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == ATTACK_EVENT) {
            lungeAt = tickCount;
            triggerAnim("action", "lunge");
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** Out on a sortie, a blow lands on the Ring as a blow on this bell; grounded, it's dead metal. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return switch (stage) {
            case LOOSE -> super.hurt(source, amount);
            case GROUNDED -> false;
            default -> ring != null && !level().isClientSide && ring.hurtAway(hook, source, amount);
        };
    }

    @Override
    public boolean shouldBeSaved() {
        return stage == Stage.LOOSE && super.shouldBeSaved();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (stage != Stage.LOOSE) {
            sortieStep();
            return;
        }
        if (tickCount > LIFETIME || level().isDay()) {
            discard();
            return;
        }
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            setDeltaMovement(getDeltaMovement().scale(0.8));
            return;
        }
        Vec3 toTarget = target.getEyePosition().subtract(position());
        setDeltaMovement(getDeltaMovement().scale(0.8).add(toTarget.normalize().scale(0.06)));
        if (toTarget.length() < 1.6 && attackCooldown == 0) {
            doHurtTarget(target);
            attackCooldown = 20;
        }
    }

    /** A sortie: the flight along its line, the rest where it lands, the way home; or lying silent. */
    private void sortieStep() {
        stageTicks++;
        if (stage == Stage.GROUNDED) {
            if (stageTicks > SILENT_TICKS) discard();
            return;
        }
        if (ring == null || !ring.isAlive()) {
            ground();
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        switch (stage) {
            case FLYING -> {
                if (stageTicks == 1) level().broadcastEntityEvent(this, ATTACK_EVENT);
                Vec3 at = from.lerp(to, Math.min(1.0, stageTicks / (double) TollingRingSorties.FLIGHT_TICKS));
                setPos(at.x, at.y, at.z);
                strike();
                if (stageTicks >= TollingRingSorties.FLIGHT_TICKS) {
                    stage = Stage.RESTING;
                    stageTicks = 0;
                    playSound(SoundEvents.BELL_BLOCK, 2.0F, 0.6F);
                }
            }
            case RESTING -> {
                if (stageTicks >= TollingRingSorties.REST_TICKS) {
                    stage = Stage.HOMING;
                    stageTicks = 0;
                }
            }
            case HOMING -> {
                Vec3 hookAt = ring.hookAt(hook);
                Vec3 home = hookAt == null ? ring.position() : hookAt.subtract(0.0, getBbHeight() / 2.0, 0.0);
                Vec3 way = home.subtract(position());
                if (way.length() < 1.0 || stageTicks > 40) {
                    ring.rehang(hook);
                    discard();
                    return;
                }
                Vec3 at = position().add(way.normalize().scale(Math.min(way.length(), 1.4)));
                setPos(at.x, at.y, at.z);
            }
            default -> {
            }
        }
    }

    /** In flight: whoever it passes takes the strike, once a sortie. */
    private void strike() {
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.6),
                p -> !p.isCreative() && !p.isSpectator())) {
            if (struck.add(p.getUUID())) {
                p.hurt(damageSources().mobAttack(this), p.getMaxHealth() * STRIKE);
            }
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4,
                state -> grounded() ? PlayState.STOP : state.setAndContinue(IDLE)));
        // No transition, in step with the server; BossGeoRenderer's CutBlend smooths a cut (#2004).
        controllers.add(BossFx.on(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("lunge", RawAnimation.begin().thenPlay("animation.tolling_bell.lunge"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
