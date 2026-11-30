package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Gravitite's trait (#633): a full-strength hit throws the target straight up, about three blocks, the inverse of the
 * Gale Orrery's Galebrass Ballast. What comes down takes its own fall. Knockback resistance scales it (a boss with
 * full resistance stays put), and weak or partly charged swings don't lift, so it can't be spammed. Distinct from
 * lead's mass (a horizontal shove) and from vehicle lift (levitite, Act 8).
 */
public final class UpliftModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    /** Upward speed given on a full hit, before knockback resistance: about three blocks of rise. */
    static final double LIFT = 0.8;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    /** Upward speed for a target with this knockback resistance (0 to 1). */
    static double lift(double knockbackResistance) {
        return LIFT * Math.max(0.0, 1.0 - knockbackResistance);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target == null || !target.isAlive() || !context.isFullyCharged() || context.isExtraAttack()
                || target.level().isClientSide) {
            return;
        }
        double up = lift(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (up <= 0) {
            return;
        }
        target.push(0, up, 0);
        target.hurtMarked = true;
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(),
                SoundSource.PLAYERS, 0.7F, 1.3F);
    }
}
