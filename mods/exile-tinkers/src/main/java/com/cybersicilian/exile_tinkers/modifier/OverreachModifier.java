package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Overreach, the Sapper Leviathan's Dissonant-only drop (#2999; docs/bosses/13-sapper-leviathan.md § Resonance modes):
 * the worm's lesson in your hand. A hit on a target within {@value #WINDOW} ticks of its own attack landing or missing
 * deals {@value #BONUS_PERCENT}% more: strike what has just reached for you. An attack counts when the target's blow
 * reaches anything (landed, blocked or shrugged off), or while its arm is still in its swing.
 */
public final class OverreachModifier extends NoLevelsModifier implements MeleeDamageModifierHook {
    static final int WINDOW = 20, BONUS_PERCENT = 30;
    private static final String ATTACKED_AT = "exile_tinkers:attacked_at";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(OverreachModifier::onIncomingDamage);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE);
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage,
            float damage) {
        LivingEntity target = context.getLivingTarget();
        return target != null && overreached(target) ? damage * (1.0F + BONUS_PERCENT / 100.0F) : damage;
    }

    /** Whether {@code target} attacked within the last {@link #WINDOW} ticks: its blow reached something, or it swings. */
    static boolean overreached(LivingEntity target) {
        if (target.swinging) return true;
        if (!target.getPersistentData().contains(ATTACKED_AT)) return false;
        long since = target.level().getGameTime() - target.getPersistentData().getLong(ATTACKED_AT);
        return since >= 0 && since <= WINDOW;
    }

    /** Notes on every attacker the moment its blow reaches a victim, whatever becomes of the blow. */
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker && !attacker.level().isClientSide) {
            attacked(attacker);
        }
    }

    static void attacked(LivingEntity attacker) {
        attacker.getPersistentData().putLong(ATTACKED_AT, attacker.level().getGameTime());
    }
}
