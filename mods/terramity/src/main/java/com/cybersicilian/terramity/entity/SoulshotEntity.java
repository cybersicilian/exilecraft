package com.cybersicilian.terramity.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Gob's soulshot ({@code terramity:soulshot_projectile_projectile}): a soul-fire bolt that trails flame and bursts
 * where it lands, setting everything within a block alight for 6 s with 5 explosion damage. Never picked up; its
 * upstream pickup item was cut gun ammo. Drawn by its trail alone (the upstream model was a Java model, not kept).
 */
public class SoulshotEntity extends AbstractArrow {
    public SoulshotEntity(EntityType<? extends SoulshotEntity> type, Level level) {
        super(type, level);
        this.pickup = Pickup.DISALLOWED;
    }

    /** Fired by {@code owner} from {@code from}: Gob's at velocity 1 and base damage 15, the effigy's straight up. */
    public static SoulshotEntity fire(LivingEntity owner, Vec3 from, Vec3 look, float velocity, float inaccuracy, double damage) {
        SoulshotEntity shot = new SoulshotEntity(PortEntities.SOULSHOT.get(), owner.level());
        shot.setOwner(owner);
        shot.setPos(from);
        shot.setBaseDamage(damage);
        shot.setSilent(true);
        shot.shoot(look.x, look.y, look.z, velocity, inaccuracy);
        owner.level().addFreshEntity(shot);
        return shot;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) {
            if (inGround) {
                discard();
                return;
            }
            server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 2, 0, 0, 0, 0.033);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        burst(hit.getLocation());
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        burst(Vec3.atLowerCornerOf(hit.getBlockPos()));
    }

    private void burst(Vec3 at) {
        if (!(level() instanceof ServerLevel server) || isRemoved()) return;
        for (Entity e : server.getEntities(this, new AABB(at, at).inflate(1))) {
            if (e instanceof LivingEntity living && e != getOwner()) {
                living.igniteForSeconds(6);
                living.hurt(damageSources().explosion(this, null), 5F);
            }
        }
        server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 100, 0, 0, 0, 0.1);
        server.playSound(null, at.x, at.y, at.z, SoundEvents.SOUL_SOIL_BREAK, SoundSource.HOSTILE, 2F, 1F);
        discard();
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.ARROW);
    }
}
