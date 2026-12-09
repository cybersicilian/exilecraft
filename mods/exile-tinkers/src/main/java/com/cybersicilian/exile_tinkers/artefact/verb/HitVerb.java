package com.cybersicilian.exile_tinkers.artefact.verb;

import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * A melee Artefact verb: it answers a landed blow of the Artefact itself, on the server, against a living foe still
 * standing or just felled. Sweeps and other extra attacks and thrown hits don't count, so a verb answers one blow once.
 */
abstract class HitVerb extends NoLevelsModifier implements MeleeHitModifierHook {
    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public final void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target == null || context.getLevel().isClientSide || context.isExtraAttack() || context.isProjectile()
                || damageDealt <= 0) {
            return;
        }
        hit(tool, context, context.getAttacker(), target, damageDealt);
    }

    /** {@code attacker}'s blow with {@code tool} landed on {@code target} for {@code dealt}. */
    abstract void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt);
}
