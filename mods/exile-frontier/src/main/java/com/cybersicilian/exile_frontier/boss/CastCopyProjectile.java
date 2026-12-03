package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A hot casting the Foundry Keeper pours from its mold of your own weapon and throws back at you. It shows the
 * item it copied, so you see your gear coming at you; it shatters on anything it hits.
 */
public class CastCopyProjectile extends ThrowableItemProjectile {
    static final float DAMAGE = 7.0F;

    public CastCopyProjectile(EntityType<? extends CastCopyProjectile> type, Level level) {
        super(type, level);
    }

    public CastCopyProjectile(Level level, LivingEntity owner) {
        super(FrontierRegistries.CAST_COPY.get(), owner, level);
    }

    @Override
    protected Item getDefaultItem() {
        return FrontierRegistries.SCORCHSTEEL_INGOT.get();
    }

    /** A cast passes through the Keeper that threw it, part hitboxes and all: it leaves from inside its tongs. */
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
            hit.getEntity().igniteForSeconds(3.0F);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.LAVA, getX(), getY(), getZ(), 6, 0.2, 0.2, 0.2, 0.0);
            discard();
        }
    }
}
