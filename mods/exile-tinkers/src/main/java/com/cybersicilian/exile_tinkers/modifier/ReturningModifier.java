package com.cybersicilian.exile_tinkers.modifier;

import java.util.Comparator;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

/**
 * Returning, the Prism Choir's Dissonant-only drop (docs/bosses/19-prism-choir.md § Resonance modes; #3454): the
 * Choir's verb, handed to the bow. A projectile that hits a block goes once more, toward the nearest enemy within
 * {@value #REACH} blocks it has a clear line to, at {@value #SHARE} of its damage. One return a shot; with no enemy in
 * reach it lands as any other. It turns a miss into an angle, as a mirror does: not Burrowing (through the block) and
 * not a homing shot (it never bends in flight).
 */
public final class ReturningModifier extends NoLevelsModifier implements ProjectileHitModifierHook {
    static final double REACH = 8.0;
    static final double SHARE = 0.7;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.PROJECTILE_HIT);
    }

    @Override
    public boolean onProjectileHitsBlock(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier,
            Projectile projectile, BlockHitResult hit, @Nullable LivingEntity attacker) {
        if (projectile.level().isClientSide || persistentData.getBoolean(modifier.getId())) return false;
        // It leaves from just off the face it struck, so the block it hit is not in its own way.
        Vec3 from = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.3));
        LivingEntity target = nearest(projectile, from, attacker);
        if (target == null) return false;
        persistentData.putBoolean(modifier.getId(), true);
        Vec3 to = target.position().add(0.0, target.getBbHeight() * 0.6, 0.0);
        double speed = Math.max(1.0, projectile.getDeltaMovement().length());
        projectile.setPos(from);
        projectile.setDeltaMovement(to.subtract(from).normalize().scale(speed));
        projectile.hasImpulse = true;
        if (projectile instanceof AbstractArrow arrow) arrow.setBaseDamage(arrow.getBaseDamage() * SHARE);
        return true; // the impact is cancelled: it flies on to its second mark
    }

    /** The nearest living enemy within {@link #REACH} of {@code from} that the shot has a clear line to. */
    private static @Nullable LivingEntity nearest(Projectile projectile, Vec3 from, @Nullable LivingEntity attacker) {
        return projectile.level().getEntitiesOfClass(LivingEntity.class,
                        new net.minecraft.world.phys.AABB(from, from).inflate(REACH),
                        e -> e instanceof Enemy && e.isAlive() && e != attacker && e.distanceToSqr(from) <= REACH * REACH
                                && clear(projectile, from, e))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(from))).orElse(null);
    }

    private static boolean clear(Projectile projectile, Vec3 from, LivingEntity target) {
        Vec3 to = target.position().add(0.0, target.getBbHeight() * 0.6, 0.0);
        return projectile.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, projectile))
                .getType() == HitResult.Type.MISS;
    }
}
