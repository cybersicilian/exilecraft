package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * The Gaff, the Crucible Wyrm's Dissonant-only drop (#3459; docs/bosses/17-crucible-wyrm.md § Resonance modes): the
 * hook that keeps the fish on the line. A melee hit on a target that is moving away from the wielder pulls it about
 * {@value #PULL} blocks back toward them, once every {@value #EVERY} ticks a target. Its one role is to stop a
 * retreat: Enderite's Displace moves the wielder and Undertow drags along a lunge; this answers only a foe that is
 * leaving, and does nothing to one that stands or comes on. Knockback resistance scales it, so a boss stays put. Set
 * from its own modifier crystal, one level, on a melee weapon. Not compiled.
 */
public final class GaffModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    static final int EVERY = 40;
    static final double PULL = 1.5;
    /** Speed away (blocks a tick, along the line from the wielder) from which a target counts as leaving. */
    static final double LEAVING = 0.03;
    /** Speed that carries a walker about {@link #PULL} blocks over ground before friction stops it. */
    static final double SPEED = 0.68;
    private static final String NEXT = "exile_tinkers:gaff_next";

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    /**
     * How fast a target moving at ({@code vx}, {@code vz}) is leaving a wielder who stands ({@code dx}, {@code dz})
     * from it (the wielder minus the target): positive when the gap grows.
     */
    static double leaving(double dx, double dz, double vx, double vz) {
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 1.0E-6) return 0.0;
        return -(vx * dx + vz * dz) / d;
    }

    static boolean leaves(double dx, double dz, double vx, double vz) {
        return leaving(dx, dz, vx, vz) > LEAVING;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        LivingEntity wielder = context.getAttacker();
        if (target == null || !target.isAlive() || context.isExtraAttack() || !(target.level() instanceof ServerLevel level)) return;
        double dx = wielder.getX() - target.getX(), dz = wielder.getZ() - target.getZ();
        // What it was doing before the blow's own knockback: where it stood a tick ago against where it stands.
        double vx = target.getX() - target.xo, vz = target.getZ() - target.zo;
        if (!leaves(dx, dz, vx, vz)) return;
        long now = level.getGameTime();
        if (target.getPersistentData().getLong(NEXT) > now) return;
        double give = Math.max(0.0, 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (give <= 0.0) return;
        target.getPersistentData().putLong(NEXT, now + EVERY);
        Vec3 toward = new Vec3(dx, 0.0, dz).normalize().scale(SPEED * give);
        target.setDeltaMovement(toward.x, Math.max(target.getDeltaMovement().y, 0.1), toward.z);
        target.hurtMarked = true;
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(), 6, 0.2, 0.2, 0.2, 0.05);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE,
                SoundSource.PLAYERS, 1.0F, 0.7F);
    }
}
