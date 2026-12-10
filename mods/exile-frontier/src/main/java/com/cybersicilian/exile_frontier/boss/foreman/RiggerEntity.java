package com.cybersicilian.exile_frontier.boss.foreman;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A rigger (docs/bosses/14-crane-foreman.md § Adds, #3000): a knee-high brass automaton with a spanner and a coil of
 * hose, its own model ({@code geo/entity/rigger.geo.json}). In phase two, while a knot holds, the Foreman sends up to
 * {@link #CAP} of them; each runs to the knot, climbs the nearest leg and, after {@link #SPLICE} ticks there, splices
 * the bared hoses, and the knot wrenches free {@link #EARLY} ticks early (once per knot). One hit knocks one off.
 * They are also the yard's hangar muster in the Act 9 plot (the town-raid side is the realm thread's).
 */
public class RiggerEntity extends PathfinderMob implements GeoEntity {
    static final int CAP = 3, SPLICE = 30, EARLY = 30;
    /** How near the knot a rigger must be to splice it. */
    static final double REACH = 3.0;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.rigger.idle"),
            WALK = RawAnimation.begin().thenLoop("animation.rigger.walk"),
            CLIMB = RawAnimation.begin().thenLoop("animation.rigger.climb");

    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(RiggerEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID foreman;
    private int splicing;

    public RiggerEntity(EntityType<? extends RiggerEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1.0).add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    /** Sends a rigger out from {@code from} to work for {@code crane}. */
    static RiggerEntity send(ServerLevel level, CraneForemanEntity crane, Vec3 from) {
        RiggerEntity r = new RiggerEntity(ForemanRegistry.RIGGER.get(), level);
        r.moveTo(from.x, from.y, from.z, crane.getYRot(), 0.0F);
        r.foreman = crane.getUUID();
        r.setPersistenceRequired();
        level.addFreshEntity(r);
        return r;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    private @Nullable CraneForemanEntity crane() {
        return foreman != null && level() instanceof ServerLevel level
                && level.getEntity(foreman) instanceof CraneForemanEntity c && c.isAlive() ? c : null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CLIMBING, false);
    }

    /** True while it climbs a leg to splice (both sides: synced, for its climb clip). */
    boolean splicing() {
        return entityData.get(CLIMBING);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        CraneForemanEntity crane = crane();
        if (crane == null) {
            discard(); // its foreman gone, it winds down
            return;
        }
        Vec3 knot = crane.knotAt();
        entityData.set(CLIMBING, false);
        if (knot == null) {
            splicing = 0;
            if (distanceToSqr(crane) > 36.0) getNavigation().moveTo(crane, 1.0);
            else getNavigation().stop();
            return;
        }
        if (position().distanceTo(knot.multiply(1, 0, 1).add(0, getY(), 0)) > REACH) {
            splicing = 0;
            getNavigation().moveTo(knot.x, knot.y, knot.z, 1.2);
            return;
        }
        getNavigation().stop();
        entityData.set(CLIMBING, true);
        if (++splicing >= SPLICE) {
            crane.splice(this);
            splicing = 0;
        }
    }

    /** One hit knocks it off: it falls apart where it stood. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() != null && level() instanceof ServerLevel level) {
            level.sendParticles(ForemanRig.fx(ForemanRig.P_SPARK), getX(), getY() + 0.5, getZ(), 10, 0.2, 0.2, 0.2, 0.2);
        }
        return super.hurt(source, Math.max(amount, getMaxHealth()));
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (foreman != null) tag.putUUID("Foreman", foreman);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        foreman = tag.hasUUID("Foreman") ? tag.getUUID("Foreman") : null;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4, state -> state.setAndContinue(
                splicing() ? CLIMB : state.isMoving() ? WALK : IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
