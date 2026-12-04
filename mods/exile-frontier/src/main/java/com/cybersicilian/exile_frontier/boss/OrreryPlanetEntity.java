package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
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

/**
 * A planet of the Gale Orrery, set spinning in its second phase. It orbits the Orrery, and every few seconds swings
 * out of orbit through its target and back. While any planet orbits, the Orrery takes a fifth of the damage, so
 * they have to be knocked out first.
 */
public class OrreryPlanetEntity extends Monster {
    private static final int LIFETIME = 3600;
    private static final double ORBIT_RADIUS = 4.5;
    private static final int SWING_EVERY = 140;
    private static final int SWING_TICKS = 40;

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

    public void setOrbit(GaleOrreryEntity orrery, double offset) {
        this.orreryId = orrery.getId();
        this.orbitOffset = offset;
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
        boolean swinging = target != null && target.isAlive() && (tickCount % SWING_EVERY) < SWING_TICKS;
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

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false; // it has a lifetime and leaves with the storm
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }
}
