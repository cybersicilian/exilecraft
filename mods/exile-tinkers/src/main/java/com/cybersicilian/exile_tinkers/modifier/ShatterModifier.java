package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Froststeel's trait (#616): it breaks what is frozen. A hit on a target with frost on it (powder snow, Tinkers'
 * Freezing, a frost spell or a cold biome's freeze) does half again its damage. It freezes nothing itself, so it sits
 * beside Tinkers' Freezing (which does) instead of repeating it: the two make a pair, one sets the frost and froststeel
 * shatters it.
 */
public final class ShatterModifier extends NoLevelsModifier implements MeleeDamageModifierHook {
    static final float BONUS = 1.5F;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE);
    }

    static float shattered(float damage, int ticksFrozen) {
        return ticksFrozen > 0 ? damage * BONUS : damage;
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage,
            float damage) {
        LivingEntity target = context.getLivingTarget();
        return target == null ? damage : shattered(damage, target.getTicksFrozen());
    }
}
