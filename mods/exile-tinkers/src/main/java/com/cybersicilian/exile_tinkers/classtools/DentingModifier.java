package com.cybersicilian.exile_tinkers.classtools;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * The mace's born trait (#542): a full hit dents the foe's armour, so later hits land harder. Each dent is a level of
 * {@link ClassTools#DENTED} (less armour), up to {@link #MAX_DENTS}; a dent hammers out after {@link #DENT_TICKS}
 * unless struck again. A verb only a mace has: it does nothing to a foe with no armour to dent.
 */
public final class DentingModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    static final int MAX_DENTS = 4;
    static final int DENT_TICKS = 200;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    /** The dent level a hit leaves on a foe that had {@code before} (-1 for none). */
    static int next(int before) {
        return Math.min(MAX_DENTS - 1, before + 1);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target == null || !target.isAlive() || target.level().isClientSide || !context.isFullyCharged()
                || target.getArmorValue() <= 0) {
            return;
        }
        MobEffectInstance had = target.getEffect(ClassTools.dented());
        target.addEffect(new MobEffectInstance(ClassTools.dented(), DENT_TICKS, next(had == null ? -1 : had.getAmplifier())),
                context.getAttacker());
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ANVIL_LAND,
                SoundSource.PLAYERS, 0.35F, 1.6F);
    }
}
