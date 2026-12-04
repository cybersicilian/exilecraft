package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A glob of molten slag the Slag Regent lobs once its crust is off. It splashes fire in a small plus where it
 * lands; the Regent puts that fire out again after a few seconds ({@link SlagRegentEntity#rememberFire}). Its own
 * model ({@link BossShot}): a molten core in a cracked slag crust that rolls round it, a white-hot drip trailing.
 */
public class MoltenGlobProjectile extends BossShot {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    static final float DAMAGE = 8.0F;

    public MoltenGlobProjectile(EntityType<? extends MoltenGlobProjectile> type, Level level) {
        super(type, level);
    }

    public MoltenGlobProjectile(Level level, LivingEntity owner) {
        super(FrontierRegistries.MOLTEN_GLOB.get(), owner, level);
    }

    /** Globs pass through the boss that threw them, part hitboxes and all. */
    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        return super.canHitEntity(target) && (owner == null || !target.is(owner));
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (hit.getEntity() != getOwner()) {
            hit.getEntity().hurt(damageSources().thrown(this, getOwner()), DAMAGE);
            hit.getEntity().igniteForSeconds(4.0F);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel server) {
            BlockPos at = hit instanceof BlockHitResult block
                    ? block.getBlockPos().relative(block.getDirection())
                    : BlockPos.containing(hit.getLocation());
            if (getOwner() instanceof SlagRegentEntity regent) {
                splash(server, regent, at);
            }
            server.sendParticles(FX.get("spatter"), getX(), getY(), getZ(), 8, 0.3, 0.2, 0.3, 0.0);
            server.playSound(null, at, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 1.5F, 0.7F);
            discard();
        }
    }

    /** Short-lived fire in a plus around where it landed; only where fire could stand anyway. */
    private static void splash(ServerLevel server, SlagRegentEntity regent, BlockPos at) {
        BlockPos[] spots = {at, at.north(), at.south(), at.east(), at.west()};
        for (BlockPos p : spots) {
            if (server.getBlockState(p).isAir() && BaseFireBlock.canBePlacedAt(server, p, Direction.UP)) {
                server.setBlockAndUpdate(p, BaseFireBlock.getState(server, p));
                regent.rememberFire(p);
            }
        }
    }
}
