package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.phys.Vec3;

/**
 * The arrow turret's launcher: it fires the arrow it draws as a dispenser would ({@link ProjectileItem}), so tipped and
 * spectral arrows keep their effects and any mod's dispensable arrow works, at a full bow draw. Its arrows can be picked
 * up again, and they belong to no one: a turret's kills train nothing.
 */
public final class ArrowLauncher implements Launcher {
    @Override
    public Turrets.Profile profile() { return Turrets.ARROW; }

    @Override
    public boolean accepts(ItemStack stack) {
        return stack.is(StorageRegistry.ammoTag("arrows")) && stack.getItem() instanceof ProjectileItem;
    }

    @Override
    public Vec3 muzzle(ServerLevel level, BlockPos pos) { return Vec3.atCenterOf(pos).add(0, 0.7, 0); }

    @Override
    public boolean fire(ServerLevel level, BlockPos pos, Vec3 muzzle, LivingEntity target, Turrets.Aim aim, ItemStack round) {
        if (!(round.getItem() instanceof ProjectileItem item)) return false;
        Projectile shot = item.asProjectile(level, muzzle, round, Direction.UP);
        if (shot instanceof AbstractArrow arrow) {
            arrow.pickup = AbstractArrow.Pickup.ALLOWED;
            if (level.getBlockEntity(pos) instanceof TurretBlockEntity be && be.fort().online()
                    && be.fort().plan().job()==FortPlan.Job.BOLT) {
                arrow.setBaseDamage(arrow.getBaseDamage()+4);
                arrow.setCritArrow(true);
            }
        }
        Vec3 dir = Vec3.directionFromRotation(aim.xRot(), aim.yaw());
        shot.shoot(dir.x, dir.y, dir.z, (float) profile().speed(), 1.0f);
        level.addFreshEntity(shot);
        level.playSound(null, pos, SoundEvents.CROSSBOW_SHOOT, SoundSource.BLOCKS, 0.8f, 1.1f);
        return true;
    }
}
