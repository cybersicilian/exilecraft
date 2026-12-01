package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A coin fired from a Coin Cannon or a coin turret. It hits by its metal ({@link CoinCannonItem#damage}) and is spent either way:
 * a fired coin is gone, so the cannon is a money sink.
 */
public class CoinShot extends ThrowableItemProjectile {
    public CoinShot(EntityType<? extends CoinShot> type, Level level) {
        super(type, level);
    }

    public CoinShot(Level level, LivingEntity shooter, ItemStack coin) {
        super(CommonsRegistries.COIN_SHOT.get(), shooter, level);
        setItem(coin.copyWithCount(1));
    }

    /** A coin a turret fires (#505): no shooter, so its kills belong to no one. */
    public CoinShot(Level level, double x, double y, double z, ItemStack coin) {
        super(CommonsRegistries.COIN_SHOT.get(), x, y, z, level);
        setItem(coin.copyWithCount(1));
    }

    @Override
    protected Item getDefaultItem() {
        return CommonsRegistries.GARNET_BEAD.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.01; // flatter than a thrown snowball: a cannon, not a toss
    }

    Coins.Kind kind() {
        return getItem().getItem() instanceof CoinItem coin ? coin.kind : Coins.Kind.GARNET;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        hit.getEntity().hurt(damageSources().thrown(this, getOwner()), CoinCannonItem.damage(kind()));
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, getItem()), getX(), getY(), getZ(), 6,
                    0.1, 0.1, 0.1, 0.08);
            discard();
        }
    }
}
