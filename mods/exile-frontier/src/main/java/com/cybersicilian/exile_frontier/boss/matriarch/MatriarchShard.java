package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossShot;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A crystal shard from one of the Splinter Matriarch's spires, flying straight (no drop) at a block a tick. It passes
 * her own body and her web's pegs, and breaks on whatever else it meets, with a glassy chime. Its own model
 * ({@link BossShot}): a splinter of her spire glass, pointed at both ends round a glowing Resonance core, spinning.
 */
public class MatriarchShard extends BossShot {
    /** Her own particles (boss_particles/splinter_matriarch.json). */
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    /** About 12% of an on-band player's health (rung 2, Act 1 gear): two of a volley's five at most should land. */
    static final float DAMAGE = 3.5F;
    /** It falls apart after this long in the air, so a miss into open sky doesn't fly on. */
    private static final int LIFE = 60;
    /** The reform burst's shards (phase three): 15% of an on-band player's health, and gone at {@link #BURST_REACH} blocks. */
    static final float BURST_DAMAGE = 4.3F;
    static final int BURST_REACH = 12;
    private float damage = DAMAGE;
    private int life = LIFE;

    public MatriarchShard(EntityType<? extends MatriarchShard> type, Level level) {
        super(type, level);
    }

    public MatriarchShard(Level level, LivingEntity owner) {
        super(FrontierRegistries.MATRIARCH_SHARD.get(), owner, level);
    }

    /** One of a reform burst's ring: it flies flat, hits harder and falls apart {@link #BURST_REACH} blocks out. */
    MatriarchShard burst(float speed) {
        damage = BURST_DAMAGE;
        life = Math.max(1, Math.round(BURST_REACH / speed));
        return this;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > life) discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        // A part hitbox "is" its boss, so her own body is passed too.
        return super.canHitEntity(target) && (owner == null || !target.is(owner)) && !(target instanceof StrandPegEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        hit.getEntity().hurt(BossDamage.shot(this, getOwner(), "splinter_matriarch_shard"), damage);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(FX.get("shard"),
                    getX(), getY(), getZ(), 8, 0.15, 0.15, 0.15, 0.08);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 0.9F,
                    1.3F + random.nextFloat() * 0.3F);
            discard();
        }
    }
}
