package com.cybersicilian.terramity.entity.spire;

import com.cybersicilian.terramity.entity.PortEntities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The sentry's soul laser: a weightless bolt at velocity 4 (about 20 a hit) that clears its victim's hurt immunity,
 * so a sentry's stream stacks; gone after 6 seconds or on striking a block. Drawn as a glowing streak (client).
 */
public class SoulLaserEntity extends AbstractArrow {
    static final int LIFE = 120;

    public SoulLaserEntity(EntityType<? extends SoulLaserEntity> type, Level level) {
        super(type, level);
        this.pickup = Pickup.DISALLOWED;
        setNoGravity(true);
    }

    static void fire(LivingEntity owner, Vec3 from, Vec3 dir) {
        SoulLaserEntity laser = new SoulLaserEntity(PortEntities.SOUL_LASER.get(), owner.level());
        laser.setOwner(owner);
        laser.setPos(from);
        laser.setBaseDamage(5);
        laser.setSilent(true);
        laser.shoot(dir.x, dir.y, dir.z, 4F, 0F);
        owner.level().addFreshEntity(laser);
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof net.minecraft.server.level.ServerLevel server) {
            if (inGround || tickCount > LIFE) discard();
            else server.sendParticles(com.cybersicilian.terramity.registry.PortParticles.Kind.soul_laser.type(),
                    getX(), getY(), getZ(), 1, 0, 0, 0, 0);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        hit.getEntity().invulnerableTime = 0;
        super.onHitEntity(hit);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.ARROW);
    }
}
