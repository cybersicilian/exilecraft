package com.cybersicilian.exile_tinkers.modifier;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

/**
 * Anchorline, the Ender Dragon's Dissonant-only drop (#3455; docs/bosses/11-ender-dragon.md § Dissonant): the Seal's
 * harpoon line, on your own shot. A shot that strikes a target off the ground hooks a short chain to it, which hauls
 * it {@value #PULL} blocks a tick toward the ground for {@value #HAUL_TICKS} ticks, or until it lands. Its one role
 * is to ground a flier: phantoms, blazes, ghasts, the Orrery's planets. Taproot holds what already stands; this
 * brings down what does not. Set from its own modifier crystal, one level, on a bow, crossbow or thrown blade.
 */
public final class AnchorlineModifier extends NoLevelsModifier implements ProjectileHitModifierHook {
    static final int HAUL_TICKS = 20;
    static final double PULL = 0.5;
    /** Who is on a line, and the game time it lets go; server only, and gone with the entity. */
    private static final Map<LivingEntity, Long> HOOKED = new WeakHashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(AnchorlineModifier::onTick);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.PROJECTILE_HIT);
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier,
            Projectile projectile, EntityHitResult hit, LivingEntity attacker, LivingEntity target) {
        if (target != null && !target.level().isClientSide && aloft(target)) hook(target);
        return false;
    }

    /** Off the ground: flying, falling, leaping or thrown, but not swimming or riding. */
    static boolean aloft(LivingEntity target) {
        return !target.onGround() && !target.isInWater() && !target.isPassenger();
    }

    static void hook(LivingEntity target) {
        HOOKED.put(target, target.level().getGameTime() + HAUL_TICKS);
        if (target.level() instanceof ServerLevel level) {
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 0.7F);
        }
    }

    /** A hooked flier's speed for this tick: its own across the ground, the line's toward it. */
    static Vec3 hauled(Vec3 speed) {
        return new Vec3(speed.x, Math.min(speed.y, -PULL), speed.z);
    }

    static void onTick(EntityTickEvent.Pre event) {
        if (HOOKED.isEmpty() || !(event.getEntity() instanceof LivingEntity living) || living.level().isClientSide) return;
        Long until = HOOKED.get(living);
        if (until == null) return;
        if (until <= living.level().getGameTime() || living.onGround() || !living.isAlive()) {
            HOOKED.remove(living);
            return;
        }
        living.setDeltaMovement(hauled(living.getDeltaMovement()));
        living.hurtMarked = true;
        if (living.level() instanceof ServerLevel level && living.tickCount % 2 == 0) {
            level.sendParticles(ParticleTypes.CRIT, living.getX(), living.getY() - 0.3, living.getZ(), 2, 0.1, 0.3, 0.1, 0.0);
        }
    }
}
