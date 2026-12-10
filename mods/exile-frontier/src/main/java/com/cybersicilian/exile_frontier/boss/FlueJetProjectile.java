package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * A jet of fire the Slag Regent's organ of flue stacks lobs in its Flue Barrage ({@link RegentOrgan}). Its own model
 * ({@link BossShot}, {@code boss_drafts/flue_jet_rig.py}): a white-hot head trailing a flickering body of flame.
 *
 * <p>It flies a scripted arc ({@link Leap}) from a stack's mouth to the ring the Regent marked on the floor, timed on
 * the world clock so it comes down on the tick the ring fills, on the server and on every client alike. Anything solid
 * on the way stops it, so cover is cover. Where it stops it bursts: everyone within {@link #RADIUS} is burned for a
 * moment, and the Regent's slag spills on the spot along the way it came ({@link RegentSlag}, #2086: never vanilla
 * fire), burning whoever stands in it until it cools.
 */
public class FlueJetProjectile extends BossShot {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    private static final EntityDataAccessor<Vector3f> FROM =
            SynchedEntityData.defineId(FlueJetProjectile.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> TO =
            SynchedEntityData.defineId(FlueJetProjectile.class, EntityDataSerializers.VECTOR3);
    /** The game tick it left the mouth, and how long it flies. */
    private static final EntityDataAccessor<Long> LAUNCHED =
            SynchedEntityData.defineId(FlueJetProjectile.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> TICKS =
            SynchedEntityData.defineId(FlueJetProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RISE =
            SynchedEntityData.defineId(FlueJetProjectile.class, EntityDataSerializers.FLOAT);
    /** Everyone this near where it bursts, seen from above, is burned: its ring's radius. */
    static final double RADIUS = 2.0;
    /** How far under the marked floor its arc ends, so its last step meets the floor rather than stopping on it. */
    static final double SINK = 0.3;
    /** A hit sets its target alight this long: timed to the hit, not a constant (#2086). */
    private static final float BURN_SECONDS = 1.0F;
    /** Past its landing it keeps falling this long (it found no floor) before it bursts where it is. */
    private static final int OVERRUN = 10;
    private float damage;

    public FlueJetProjectile(EntityType<? extends FlueJetProjectile> type, Level level) {
        super(type, level);
    }

    /** A jet leaving {@code mouth} now, coming down on {@code mark} (the floor) {@code ticks} later. */
    FlueJetProjectile(ServerLevel level, SlagRegentEntity regent, Vec3 mouth, Vec3 mark, int ticks, double rise, float damage) {
        super(FrontierRegistries.FLUE_JET.get(), regent, level);
        Vec3 to = mark.subtract(0.0, SINK, 0.0);
        entityData.set(FROM, mouth.toVector3f());
        entityData.set(TO, to.toVector3f());
        entityData.set(LAUNCHED, level.getGameTime());
        entityData.set(TICKS, ticks);
        entityData.set(RISE, (float) rise);
        this.damage = damage;
        moveTo(mouth.x, mouth.y, mouth.z);
        face(new Leap(mouth, to, ticks, rise).at(1).subtract(mouth));
        yRotO = getYRot();
        xRotO = getXRot();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FROM, new Vector3f());
        builder.define(TO, new Vector3f());
        builder.define(LAUNCHED, 0L);
        builder.define(TICKS, 0);
        builder.define(RISE, 0.0F);
    }

    /** Its arc, or null for a jet with none (a bare spawn). */
    private @Nullable Leap arc() {
        int ticks = entityData.get(TICKS);
        if (ticks <= 0) return null;
        return new Leap(new Vec3(entityData.get(FROM)), new Vec3(entityData.get(TO)), ticks, entityData.get(RISE));
    }

    /** Ticks since it left the mouth, on the world clock (the same on the server and on a client). */
    private long flown() {
        return level().getGameTime() - entityData.get(LAUNCHED);
    }

    /** Turned to its heading, as a shot projectile is. */
    private void face(Vec3 heading) {
        setYRot((float) (Mth.atan2(heading.x, heading.z) * Mth.RAD_TO_DEG));
        setXRot((float) (Mth.atan2(heading.y, heading.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    /**
     * Steps it to where its arc has it this tick (past the end, on along its last step), then lets the projectile's own
     * tick move it there, so a block or a body in that step stops it.
     */
    @Override
    public void tick() {
        Leap arc = arc();
        if (arc != null) {
            long t = flown();
            Vec3 next = t <= arc.ticks() ? arc.at(t)
                    : arc.to().add(arc.to().subtract(arc.at(arc.ticks() - 1)).scale(t - arc.ticks()));
            setDeltaMovement(next.subtract(position()));
        }
        super.tick();
        if (level().isClientSide) {
            trail();
        } else if (arc == null || flown() > arc.ticks() + OVERRUN) {
            burst((ServerLevel) level(), position(), null);
        }
    }

    /** Client: flame and embers shed along the step it just took, so it reads as a stream of fire, not a ball. */
    private void trail() {
        Vec3 now = position();
        Vec3 was = new Vec3(xo, yo, zo);
        for (int i = 0; i < 3; i++) {
            Vec3 p = was.lerp(now, i / 3.0);
            level().addParticle(FX.get("slagfire"), p.x + (random.nextDouble() - 0.5) * 0.25,
                    p.y + (random.nextDouble() - 0.5) * 0.25, p.z + (random.nextDouble() - 0.5) * 0.25, 0.0, 0.02, 0.0);
        }
        if (tickCount % 2 == 0) level().addParticle(FX.get("cinder"), now.x, now.y, now.z, 0.0, 0.0, 0.0);
        if (tickCount % 3 == 0) level().addParticle(FX.get("fume"), was.x, was.y, was.z, 0.0, 0.01, 0.0);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0; // it keeps to its arc
    }

    /** Jets pass through the Regent, its part hitboxes and each other. */
    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        return super.canHitEntity(target) && (owner == null || !target.is(owner)) && !(target instanceof BossPartEntity)
                && !(target instanceof FlueJetProjectile);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel server) {
            burst(server, hit.getLocation(), hit instanceof BlockHitResult block ? block.getBlockPos().relative(block.getDirection()) : null);
        }
    }

    /**
     * It bursts at {@code at}: everyone within {@link #RADIUS} of it, a little above or below, is burned and set alight
     * for a moment, and slag spills at {@code fire} (where it struck a block), the floor shakes a little round it.
     */
    private void burst(ServerLevel level, Vec3 at, @Nullable BlockPos fire) {
        if (isRemoved()) return;
        Entity owner = getOwner();
        AABB reach = new AABB(at, at).inflate(RADIUS, 2.5, RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, reach, e -> e != owner && e.isAlive()
                && !(e instanceof BossPartEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                && Mth.square(e.getX() - at.x) + Mth.square(e.getZ() - at.z) <= RADIUS * RADIUS
                && e.getY() <= at.y + 1.5 && e.getY() >= at.y - 2.5)) {
            if (e.hurt(BossDamage.shot(this, owner, "slag_regent_flue_jet"), damage)) e.igniteForSeconds(BURN_SECONDS);
        }
        if (fire != null && owner instanceof SlagRegentEntity regent) {
            Vec3 way = getDeltaMovement();
            for (BlockPos p : RegentSlag.splash(level, fire, Math.abs(way.x) >= Math.abs(way.z) ? RegentSlag.ALONG_X
                    : RegentSlag.ALONG_Z)) {
                regent.rememberFire(p);
            }
        }
        BossImpact.shake(level, at, 9.0, 0.18F, 8);
        level.sendParticles(FX.get("blast"), at.x, at.y + 0.3, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(FX.get("slagfire"), at.x, at.y + 0.2, at.z, 16, 0.6, 0.15, 0.6, 0.04);
        level.sendParticles(FX.get("spatter"), at.x, at.y + 0.2, at.z, 8, 0.5, 0.1, 0.5, 0.0);
        int points = 16;
        for (int i = 0; i < points; i++) { // the ring's edge flares where the burst reached
            double a = i * Mth.TWO_PI / points;
            level.sendParticles(FX.get("slagfire"), at.x + Math.cos(a) * RADIUS, at.y + 0.15, at.z + Math.sin(a) * RADIUS,
                    1, 0.05, 0.05, 0.05, 0.01);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.6F, 0.6F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 1.4F, 0.7F);
        discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        Leap arc = arc();
        if (arc == null) return;
        tag.putDouble("FromX", arc.from().x);
        tag.putDouble("FromY", arc.from().y);
        tag.putDouble("FromZ", arc.from().z);
        tag.putDouble("ToX", arc.to().x);
        tag.putDouble("ToY", arc.to().y);
        tag.putDouble("ToZ", arc.to().z);
        tag.putLong("Launched", entityData.get(LAUNCHED));
        tag.putInt("Ticks", arc.ticks());
        tag.putFloat("Rise", (float) arc.rise());
        tag.putFloat("Damage", damage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(FROM, new Vector3f((float) tag.getDouble("FromX"), (float) tag.getDouble("FromY"), (float) tag.getDouble("FromZ")));
        entityData.set(TO, new Vector3f((float) tag.getDouble("ToX"), (float) tag.getDouble("ToY"), (float) tag.getDouble("ToZ")));
        entityData.set(LAUNCHED, tag.getLong("Launched"));
        entityData.set(TICKS, tag.getInt("Ticks"));
        entityData.set(RISE, tag.getFloat("Rise"));
        damage = tag.getFloat("Damage");
    }
}
