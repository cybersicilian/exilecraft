package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossShot;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A crystal shard of the Gleam Consort's crown ({@code gleam_shard}; docs/bosses/12-gleam-consort.md § Attacks), thrown
 * in its fans and blink bursts: its own model ({@link BossShot}), not an amethyst shard flying. It flies straight at
 * {@link #SPEED} blocks a tick (no gravity) for {@link #RANGE} blocks. A fan's shards share one {@link #volley}, and a
 * player takes at most one shard of a volley (the plan's "at most one shard per fan per player", kept by the
 * Consort's {@link ConsortAttacks#struck}). It glints as it goes.
 */
public class GleamShard extends BossShot {
    static final double SPEED = 0.9, RANGE = 20.0;
    /** Its blow if its Consort is gone (unloaded): about the fan's share of an on-band player's health. */
    private static final float ORPHAN_DAMAGE = 8.0F;

    /** Degrees either side a shard leaves a gleamlet it entered (one in, three out, the same volley). */
    static final double REFRACT = 15.0;

    private @Nullable UUID volley;
    private boolean refracted;
    private float weight = ConsortAttacks.SHARD;

    public GleamShard(EntityType<? extends GleamShard> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    private GleamShard(Level level, GleamConsortEntity owner) {
        super(FrontierRegistries.GLEAM_SHARD.get(), owner, level);
        setNoGravity(true);
    }

    /** Throws one shard from {@code from} along {@code dir} as part of {@code volley}. */
    static GleamShard loose(ServerLevel level, GleamConsortEntity owner, Vec3 from, Vec3 dir, UUID volley, float weight) {
        GleamShard shard = new GleamShard(level, owner);
        shard.volley = volley;
        shard.weight = weight;
        shard.setPos(from.x, from.y, from.z);
        shard.setDeltaMovement(dir.normalize().scale(SPEED));
        level.addFreshEntity(shard);
        return shard;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) {
            if (tickCount > RANGE / SPEED) {
                server.sendParticles(ConsortRig.fx(ConsortRig.P_GLINT), getX(), getY(), getZ(), 3, 0.1, 0.1, 0.1, 0.02);
                discard();
            } else {
                if (tickCount % 3 == 0) {
                    server.sendParticles(ConsortRig.fx(ConsortRig.P_GLINT), getX(), getY(), getZ(), 1, 0.0, 0.0, 0.0, 0.0);
                }
                refract(server);
            }
        }
    }

    /** Through a gleamlet's prism: it leaves as three, at ±{@link #REFRACT}, still one volley. Once a shard. */
    private void refract(ServerLevel server) {
        if (refracted || !(getOwner() instanceof GleamConsortEntity consort) || volley == null) return;
        for (GleamletEntity g : server.getEntitiesOfClass(GleamletEntity.class, getBoundingBox().inflate(0.7),
                g -> g.isAlive() && g.serves(consort))) {
            refracted = true;
            Vec3 dir = getDeltaMovement();
            for (int side = -1; side <= 1; side += 2) {
                GleamShard twin = loose(server, consort, position(), dir.yRot((float) Math.toRadians(REFRACT * side)), volley, weight);
                twin.refracted = true;
                twin.tickCount = tickCount;
            }
            g.light(10);
            server.sendParticles(ConsortRig.fx(ConsortRig.P_GLINT), g.getX(), g.getY() + 0.5, g.getZ(), 6, 0.2, 0.2, 0.2, 0.05);
            return;
        }
    }

    /** Passes its Consort, its parts and its gleamlets. */
    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        return super.canHitEntity(target) && target instanceof Player && (owner == null || !target.is(owner));
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel server)) return;
        if (hit instanceof EntityHitResult e && e.getEntity() instanceof Player p) {
            if (getOwner() instanceof GleamConsortEntity consort) {
                if (consort.attacks().struck(p, volley)) consort.strike(p, GleamConsortEntity.Blow.SHARD, weight, 0.0);
            } else {
                p.hurt(BossDamage.shot(this, getOwner(), "gleam_consort_shard"), ORPHAN_DAMAGE);
            }
        }
        Vec3 at = hit.getLocation();
        server.sendParticles(ConsortRig.fx(ConsortRig.P_GLINT), at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0.08);
        discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Weight", weight);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        weight = tag.contains("Weight") ? tag.getFloat("Weight") : ConsortAttacks.SHARD;
    }
}
