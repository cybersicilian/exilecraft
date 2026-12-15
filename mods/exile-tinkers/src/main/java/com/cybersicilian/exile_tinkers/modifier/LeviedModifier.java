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
 * Levied, the Dread Queen's Dissonant-only drop (#3113; docs/bosses/29-dread-queen.md § Resonance modes): her fight
 * is won by who rides what, and this keeps the lesson. A melee hit on a foe that is mounted (riding a horse, a boat,
 * another mob) deals a fifth more. Set from its own modifier crystal, one level, on any melee weapon.
 */
public final class LeviedModifier extends NoLevelsModifier implements MeleeDamageModifierHook {
    static final float BONUS = 1.2F;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE);
    }

    /** Mounted: it rides something. */
    static boolean mounted(LivingEntity target) {
        return target.getVehicle() != null;
    }

    static float struck(float damage, boolean mounted) {
        return mounted ? damage * BONUS : damage;
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context,
            float baseDamage, float damage) {
        LivingEntity target = context.getLivingTarget();
        return target == null ? damage : struck(damage, mounted(target));
    }
}
