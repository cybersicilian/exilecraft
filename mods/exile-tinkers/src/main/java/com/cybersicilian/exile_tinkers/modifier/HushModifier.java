package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Gravewax's trait, Hush (the Dread Lich's drop, Act 6, docs/bosses/28-dread-lich.md § Gravewax; #3201): the wax of
 * the Sexton's candles, which are never put out. A foe it strikes cannot heal for {@value #HUSH_TICKS} ticks:
 * regeneration, potions, lifesteal and its own mending all stop. Not Necrotic (heals the wielder) or Withering (a
 * wither effect); nothing else in the roster stops a foe's healing. The boss's lesson as a trait: shut the lid on what
 * would come back.
 */
public final class HushModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    static final int HUSH_TICKS = 80;
    private static final String UNTIL = "exile_tinkers:hush_until";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(HushModifier::onHeal);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target != null && !target.level().isClientSide && damageDealt > 0.0F) hush(target);
    }

    /** {@code target} cannot heal for {@link #HUSH_TICKS} ticks from now. */
    static void hush(LivingEntity target) {
        target.getPersistentData().putLong(UNTIL, target.level().getGameTime() + HUSH_TICKS);
    }

    static boolean hushed(LivingEntity target) {
        return target.getPersistentData().getLong(UNTIL) > target.level().getGameTime();
    }

    static void onHeal(LivingHealEvent event) {
        LivingEntity target = event.getEntity();
        if (!target.level().isClientSide && hushed(target)) event.setCanceled(true);
    }
}
