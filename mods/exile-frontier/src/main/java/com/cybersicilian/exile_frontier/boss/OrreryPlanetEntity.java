package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A planet of the Gale Orrery, set spinning in its second phase. It orbits the Orrery, and every few seconds swings
 * out of orbit through its target and back. While any planet orbits, the Orrery takes a fifth of the damage, so
 * they have to be knocked out first.
 *
 * <p>It is the planet that rode the Orrery's arm ({@code geo/entity/orrery_planet.geo.json}): {@link #LOOK} 0 the green
 * one, 1 the blue one with its moon. It spins on its tilted axis as it goes; for {@link #AIM_TICKS} before each swing
 * it rises and shudders ({@link #AIM_CUE}, the "aim" clip), so the swing is never a surprise. It cracks as it is hurt;
 * knocked out, it tumbles and drops, and bursts apart (Ian, 2026-12-03: the planets "should be destructible").
 */
public class OrreryPlanetEntity extends Monster implements GeoEntity {
    private static final int LIFETIME = 3600;
    private static final double ORBIT_RADIUS = 4.5;
    private static final int SWING_EVERY = 140;
    private static final int SWING_TICKS = 40;
    /** The aim clip's length: the tell before each swing. */
    private static final int AIM_TICKS = 25;
    public static final byte AIM_CUE = 70;
    private static final EntityDataAccessor<Integer> LOOK =
            SynchedEntityData.defineId(OrreryPlanetEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.orrery_planet.idle");
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    /** The Orrery it circles, by entity id; looked up again by distance after a reload. */
    private int orreryId = -1;
    private double orbitOffset;
    private int lostTicks;
    private int attackCooldown;

    public OrreryPlanetEntity(EntityType<? extends OrreryPlanetEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    public void setOrbit(GaleOrreryEntity orrery, double offset, int look) {
        this.orreryId = orrery.getId();
        this.orbitOffset = offset;
        entityData.set(LOOK, look);
    }

    /** Which planet it is: 0 the green, 1 the blue with its moon. */
    public int look() {
        return entityData.get(LOOK);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, 0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Look", look());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(LOOK, tag.getInt("Look"));
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == AIM_CUE) {
            triggerAnim("action", "aim");
            return;
        }
        if (id == EntityEvent.DEATH) {
            triggerAnim("action", "knockout");
        }
        super.handleEntityEvent(id);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4, state -> state.setAndContinue(IDLE)));
        // No transition, so the aim starts on its cue rather than a blend later (#1993).
        controllers.add(BossFx.on(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("aim", RawAnimation.begin().thenPlay("animation.orrery_planet.aim"))
                .triggerableAnim("knockout",
                        RawAnimation.begin().thenPlayAndHold("animation.orrery_planet.knockout"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void tick() {
        noPhysics = true;
        super.tick();
    }

    private GaleOrreryEntity orrery() {
        Entity e = orreryId >= 0 ? level().getEntity(orreryId) : null;
        if (e instanceof GaleOrreryEntity o && o.isAlive()) {
            return o;
        }
        if (tickCount % 20 == 0) {
            for (GaleOrreryEntity o : level().getEntitiesOfClass(GaleOrreryEntity.class, getBoundingBox().inflate(64.0))) {
                orreryId = o.getId();
                return o;
            }
        }
        return null;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount > LIFETIME || !Sky.thunderingAt(level(), blockPosition())) {
            discard();
            return;
        }
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        GaleOrreryEntity orrery = orrery();
        if (orrery == null) {
            // Its Orrery is gone; it drifts a while and then falls apart.
            setDeltaMovement(getDeltaMovement().scale(0.8));
            if (++lostTicks > 100) {
                discard();
            }
            return;
        }
        lostTicks = 0;

        LivingEntity target = getTarget();
        boolean hunting = target != null && target.isAlive();
        if (hunting && tickCount % SWING_EVERY == SWING_EVERY - AIM_TICKS) {
            level().broadcastEntityEvent(this, AIM_CUE);
        }
        boolean swinging = hunting && (tickCount % SWING_EVERY) < SWING_TICKS && tickCount >= SWING_EVERY;
        Vec3 goal;
        double pull;
        if (swinging) {
            goal = target.getEyePosition();
            pull = 0.09;
        } else {
            double a = tickCount * Math.PI / 30.0 + orbitOffset; // once around every 60 ticks
            goal = orrery.position().add(Math.cos(a) * ORBIT_RADIUS, 1.0 + Math.sin(a * 2.0) * 0.5,
                    Math.sin(a) * ORBIT_RADIUS);
            pull = 0.12;
        }
        Vec3 toGoal = goal.subtract(position());
        setDeltaMovement(getDeltaMovement().scale(0.75)
                .add(toGoal.normalize().scale(Math.min(pull, toGoal.length() * 0.1))));
        if (swinging && toGoal.length() < 1.6 && attackCooldown == 0) {
            doHurtTarget(target);
            attackCooldown = 20;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_LIGHTNING)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            // Knocked out of orbit.
            server.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 20, 0.5, 0.5, 0.5, 0.1);
        }
    }

    /** As its knockout tumble ends it bursts apart in its own metal, cobalt enamel or verdigris copper. */
    @Override
    protected void tickDeath() {
        if (deathTime == 18 && level() instanceof ServerLevel server) {
            BlockState shard = (look() == 1 ? Blocks.LAPIS_BLOCK : Blocks.OXIDIZED_COPPER).defaultBlockState();
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, shard), getX(), getY() + 0.45, getZ(),
                    50, 0.35, 0.35, 0.35, 0.15);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_DESTROY, SoundSource.HOSTILE, 1.5F, 1.3F);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.5F, 0.8F);
        }
        super.tickDeath();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false; // it has a lifetime and leaves with the storm
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }
}
