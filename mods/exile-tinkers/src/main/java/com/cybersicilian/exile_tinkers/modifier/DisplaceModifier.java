package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

/**
 * Displace, Enderite's verb (Act 8, #1073): space folds around the blow. A lunge (a fully charged hit made while
 * sprinting) ends with the wielder standing behind the target, facing its back; an arrow turns the hit's knockback
 * around, so the target is pulled toward the shooter instead of pushed away (farther targets are pulled harder, and
 * knockback resistance still holds them). The lunge needs open ground behind the target; against a wall it is an
 * ordinary hit.
 */
public final class DisplaceModifier extends NoLevelsModifier implements MeleeHitModifierHook, ProjectileHitModifierHook {
    private static final String LUNGE = "exile_tinkers:displace_lunge";
    private static final String PULL = "exile_tinkers:displace_pull";
    /** Space left between the target's back and the wielder. */
    static final double GAP = 0.3;
    static final float MIN_PULL = 0.4F;
    static final float MAX_PULL = 1.6F;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT, ModifierHooks.PROJECTILE_HIT);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DisplaceModifier::onKnockBack);
    }

    @Override
    public float beforeMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage,
            float baseKnockback, float knockback) {
        // Read before the hit: a sprint hit ends the sprint.
        context.getAttacker().getPersistentData().putBoolean(LUNGE, context.isFullyCharged() && context.getAttacker().isSprinting());
        return knockback;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity attacker = context.getAttacker();
        if (attacker.getPersistentData().getBoolean(LUNGE)) {
            attacker.getPersistentData().remove(LUNGE);
            lungeBehind(attacker, context.getTarget());
        }
    }

    @Override
    public void failedMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageAttempted) {
        context.getAttacker().getPersistentData().remove(LUNGE);
    }

    /** The spot just past the target on the line from the attacker, at the attacker's feet height. */
    static Vec3 behind(Entity attacker, Entity target) {
        Vec3 dir = new Vec3(target.getX() - attacker.getX(), 0, target.getZ() - attacker.getZ());
        dir = dir.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, attacker.getYRot()) : dir.normalize();
        double reach = (target.getBbWidth() + attacker.getBbWidth()) / 2 + GAP;
        return new Vec3(target.getX() + dir.x * reach, attacker.getY(), target.getZ() + dir.z * reach);
    }

    /** Moves the attacker behind the target, facing it, if there is room. Returns whether it moved. */
    static boolean lungeBehind(LivingEntity attacker, Entity target) {
        if (!(attacker.level() instanceof ServerLevel level)) {
            return false;
        }
        Vec3 to = behind(attacker, target);
        if (!level.noCollision(attacker, attacker.getBoundingBox().move(to.subtract(attacker.position())))) {
            return false;
        }
        float yaw = (float) (Mth.atan2(target.getZ() - to.z, target.getX() - to.x) * Mth.RAD_TO_DEG) - 90.0F;
        level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.3F);
        if (attacker instanceof ServerPlayer player) {
            player.teleportTo(level, to.x, to.y, to.z, yaw, attacker.getXRot());
        } else {
            attacker.moveTo(to.x, to.y, to.z, yaw, attacker.getXRot());
        }
        attacker.setYHeadRot(yaw);
        attacker.resetFallDistance();
        return true;
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier,
            Projectile projectile, EntityHitResult hit, LivingEntity attacker, LivingEntity target) {
        if (attacker != null && target != null) {
            markPull(target, attacker);
        }
        return false;
    }

    static void markPull(LivingEntity target, Entity shooter) {
        CompoundTag pull = new CompoundTag();
        pull.putDouble("x", shooter.getX());
        pull.putDouble("z", shooter.getZ());
        pull.putLong("at", target.level().getGameTime());
        target.getPersistentData().put(PULL, pull);
    }

    /** Pull strength for a target this far away: a near target is tugged, a far one hauled. */
    static float pullStrength(double distance) {
        return Mth.clamp((float) distance * 0.12F, MIN_PULL, MAX_PULL);
    }

    /** The arrow's knockback, turned toward the shooter. Knockback moves a target against its ratio. */
    static void onKnockBack(LivingKnockBackEvent event) {
        LivingEntity target = event.getEntity();
        CompoundTag data = target.getPersistentData();
        if (!data.contains(PULL)) {
            return;
        }
        CompoundTag pull = data.getCompound(PULL);
        data.remove(PULL);
        if (target.level().getGameTime() - pull.getLong("at") > 1) {
            return;
        }
        double dx = target.getX() - pull.getDouble("x");
        double dz = target.getZ() - pull.getDouble("z");
        event.setRatioX(dx);
        event.setRatioZ(dz);
        event.setStrength(pullStrength(Math.sqrt(dx * dx + dz * dz)));
    }
}
