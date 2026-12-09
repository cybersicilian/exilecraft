package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Smother, the Slag Regent's Dissonant-only drop (#1019; docs/bosses/07-slag-regent.md, DESIGN-CALLS bosses 11): it
 * turns an enemy's fire into your damage. A hit on a burning target deals {@value #PER_SECOND} more for each second of
 * fire it had left (at most {@value #MAX_SECONDS} seconds counted) and puts the fire out. Only fire it already had is
 * smothered: a fire the same hit lights (Tinkers' Fiery) is left burning.
 */
public final class SmotherModifier extends NoLevelsModifier implements MeleeDamageModifierHook, MeleeHitModifierHook {
    static final float PER_SECOND = 1.5F;
    static final int MAX_SECONDS = 10;
    /** Set on the target in the damage step when it was burning, so the hit step puts out only that fire. */
    private static final String SMOTHERED_AT = "exile_tinkers:smothered_at";

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MELEE_HIT);
    }

    /** The bonus for {@code fireTicks} of fire left. */
    static float bonus(int fireTicks) {
        return fireTicks <= 0 ? 0 : PER_SECOND * Math.min(fireTicks, MAX_SECONDS * 20) / 20.0F;
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage,
            float damage) {
        LivingEntity target = context.getLivingTarget();
        if (target == null || target.getRemainingFireTicks() <= 0) return damage;
        if (!target.level().isClientSide) target.getPersistentData().putLong(SMOTHERED_AT, target.level().getGameTime());
        return damage + bonus(target.getRemainingFireTicks());
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target == null || !(target.level() instanceof ServerLevel level)) return;
        var data = target.getPersistentData();
        if (!data.contains(SMOTHERED_AT)) return;
        boolean now = data.getLong(SMOTHERED_AT) == level.getGameTime();
        data.remove(SMOTHERED_AT);
        if (!now) return;
        target.clearFire();
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.FIRE_EXTINGUISH,
                SoundSource.PLAYERS, 0.8F, 0.9F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, target.getX(), target.getY(0.5), target.getZ(), 8,
                target.getBbWidth() / 2, target.getBbHeight() / 3, target.getBbWidth() / 2, 0.02);
    }
}
