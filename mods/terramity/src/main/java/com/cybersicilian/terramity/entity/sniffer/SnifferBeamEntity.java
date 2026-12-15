package com.cybersicilian.terramity.entity.sniffer;

import com.cybersicilian.terramity.entity.PortEntities;
import com.cybersicilian.terramity.registry.PortDamage;
import com.cybersicilian.terramity.registry.PortParticles;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The sniffers' beams (specs/sniffers.md §4): the Super's Kamehameha, the Ultra's Galick Gun and Final Kamehameha,
 * one entity with three rows of numbers. Glued to its owner's muzzle (three blocks ahead of the eyes, a hitbox-width
 * up) and aimed where the owner looks, it runs up to 151 blocks to the first solid block. Every 3 ticks is a pulse:
 * every {@code step} blocks along it, everything living within {@code reach} takes {@code damage} with its hurt
 * immunity cleared, and where it ends it blasts (if mobGriefing) and smokes. It shuts when its pulses run out or its
 * owner dies.
 * <p>
 * Fixed from upstream: only the living are hit (not items or boats), the muzzle is the exact clip point (not its
 * block corner), the end blast sits where the beam meets the block (upstream's sat inside the wall, two blocks past
 * its last sample and two or three above the line), and the Final Kamehameha plays its start and end clips
 * (upstream's instanceof sent it neither).
 */
public class SnifferBeamEntity extends Entity implements GeoEntity {
    /**
     * @param step   a damage sample every this many blocks
     * @param reach  half-size of the box each sample hits
     * @param width  the model's X/Y scale
     */
    public enum Kind {
        kamehameha(4, 2, 8F, PortParticles.Kind.kamehameha_particle, 4, 2F, PortParticles.Kind.blue_energy_smoke, 4F, "kamehameha"),
        galick_gun(6, 3, 25F, PortParticles.Kind.galick_gun_particle, 7, 2F, PortParticles.Kind.purple_energy_smoke, 6F, "galick_gun"),
        final_kamehameha(4, 4, 32F, PortParticles.Kind.kamehameha_particle, 4, 5F, PortParticles.Kind.blue_energy_smoke, 12F, "kamehameha");

        final int step;
        final double reach;
        final float damage, blast;
        final PortParticles.Kind particle, smoke;
        final int particles;
        public final float width;
        public final String texture;

        Kind(int step, double reach, float damage, PortParticles.Kind particle, int particles, float blast,
             PortParticles.Kind smoke, float width, String texture) {
            this.step = step;
            this.reach = reach;
            this.damage = damage;
            this.particle = particle;
            this.particles = particles;
            this.blast = blast;
            this.smoke = smoke;
            this.width = width;
            this.texture = texture;
        }
    }

    static final int MAX_LENGTH = 151;
    private static final EntityDataAccessor<Integer> LENGTH = SynchedEntityData.defineId(SnifferBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> YAW = SynchedEntityData.defineId(SnifferBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PITCH = SynchedEntityData.defineId(SnifferBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> ENDING = SynchedEntityData.defineId(SnifferBeamEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Kind kind;
    @Nullable
    private UUID owner;
    private int life;
    private int maxLife;
    private boolean turnedOff;

    public SnifferBeamEntity(EntityType<? extends SnifferBeamEntity> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        this.noPhysics = true;
        this.noCulling = true;
        setNoGravity(true);
        setSilent(true);
        setInvulnerable(true);
    }

    /** Fires a beam from {@code boss}'s muzzle that lasts {@code pulses} pulses (upstream's maxLifeTime). */
    static void fire(LivingEntity boss, Kind kind, int pulses) {
        var type = switch (kind) {
            case kamehameha -> PortEntities.SNIFFER_KAMEHAMEHA.get();
            case galick_gun -> PortEntities.GALICK_GUN.get();
            case final_kamehameha -> PortEntities.FINAL_KAMEHAMEHA.get();
        };
        SnifferBeamEntity beam = type.create(boss.level());
        if (beam == null) return;
        beam.owner = boss.getUUID();
        beam.maxLife = pulses;
        beam.glue(boss);
        boss.level().addFreshEntity(beam);
    }

    public Kind kind() {
        return kind;
    }

    /** Length in blocks, for the renderer. */
    public float length() {
        return entityData.get(LENGTH) / 10F;
    }

    public float yaw() {
        return entityData.get(YAW);
    }

    public float pitch() {
        return entityData.get(PITCH);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LENGTH, 0).define(YAW, 0F).define(PITCH, 0F).define(ENDING, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        LivingEntity boss = owner == null ? null : server.getEntity(owner) instanceof LivingEntity l ? l : null;
        if (boss != null && (boss instanceof SnifferBoss s ? s.holdsBeam() : boss.isAlive())) glue(boss);
        else if (!turnedOff) {
            turnedOff = true;
            maxLife = life - 1;
        }
        Vec3 from = position();
        Vec3 dir = Vec3.directionFromRotation(pitch(), yaw());
        int length = 1;
        while (length < MAX_LENGTH && open(BlockPos.containing(from.add(dir.scale(length))))) length++;
        entityData.set(LENGTH, (length + 1) * 10);
        if (tickCount % 3 != 0) return;
        life++;
        if (life < maxLife) {
            if (life > 1) pulse(server, boss, from, dir, length);
        } else {
            entityData.set(ENDING, true);
            if (life > maxLife + 2) discard();
        }
    }

    /** Air and fluids let the beam through; an unloaded chunk stops it (a beam never loads the world). */
    private boolean open(BlockPos pos) {
        if (!level().isLoaded(pos)) return false;
        BlockState state = level().getBlockState(pos);
        return state.isAir() || state.getBlock() instanceof LiquidBlock;
    }

    /**
     * Sits at the owner's muzzle and aims at its target (upstream's boss snapped its gaze to the target every tick and
     * the beam took the gaze); without a target it keeps the owner's own look.
     */
    private void glue(LivingEntity boss) {
        Vec3 aim = boss instanceof SnifferBoss s ? s.aim() : null;
        Vec3 eye = boss.getEyePosition();
        Vec3 look = aim == null ? boss.getViewVector(1F) : aim.subtract(eye).normalize();
        Vec3 muzzle = level().clip(new ClipContext(eye, eye.add(look.scale(3)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, boss)).getLocation();
        Vec3 v = boss.getDeltaMovement();
        setPos(muzzle.x + v.x, boss.getY() + v.y + boss.getBbWidth(), muzzle.z + v.z);
        Vec3 dir = aim == null ? look : aim.subtract(position());
        double flat = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        entityData.set(YAW, (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90F);
        entityData.set(PITCH, (float) -(Mth.atan2(dir.y, flat) * Mth.RAD_TO_DEG));
    }

    private void pulse(ServerLevel server, @Nullable LivingEntity boss, Vec3 from, Vec3 dir, int length) {
        Vec3 to = from.add(dir.scale(length + 1));
        List<LivingEntity> near = server.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(kind.reach),
                e -> e != boss && e.isAlive());
        DamageSource hit = PortDamage.of(server, PortDamage.ENERGY, this, boss);
        for (int c = 1; c <= length + 1; c++) {
            Vec3 at = from.add(dir.scale(c));
            if (c % kind.step == 0 && !near.isEmpty()) {
                AABB box = new AABB(at, at).inflate(kind.reach);
                for (LivingEntity e : near) {
                    if (e.isAlive() && e.getBoundingBox().intersects(box)) {
                        e.invulnerableTime = 0;
                        e.hurt(hit, kind.damage);
                    }
                }
            }
            server.sendParticles(kind.particle.type(), at.x, at.y, at.z, kind.particles, 0, 0, 0, 0.175);
        }
        Vec3 end = from.add(dir.scale(length));
        if (server.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            server.explode(boss != null ? boss : this, null, sparing(boss), end.x, end.y, end.z, kind.blast, false,
                    Level.ExplosionInteraction.MOB);
        }
        server.sendParticles(kind.smoke.type(), end.x, end.y, end.z, 3, 1, 1, 1, 0.175);
    }

    /** The blast at the beam's end hurts everything but the boss that fired it. */
    static ExplosionDamageCalculator sparing(@Nullable Entity boss) {
        return new ExplosionDamageCalculator() {
            @Override
            public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
                return entity != boss && super.shouldDamageEntity(explosion, entity);
            }
        };
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256 * 256;
    }

    /** A beam is never saved: its fight is not saved either. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    // ---- GeckoLib: the start clip into the loop, the end clip once the pulses run out

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation firing = RawAnimation.begin().thenPlay("ray_start").thenLoop("ray_loop");
        RawAnimation ending = RawAnimation.begin().thenPlayAndHold("ray_end");
        controllers.add(new AnimationController<>(this, "ray", 0,
                state -> state.setAndContinue(entityData.get(ENDING) ? ending : firing)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
