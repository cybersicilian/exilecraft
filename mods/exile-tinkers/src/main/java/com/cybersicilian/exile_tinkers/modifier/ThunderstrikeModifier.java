package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * The Axe of Lightning's verb, carried on as a Tinkers modifier (gear.md, #643/#765): a fully charged melee hit calls a
 * lightning bolt down on the target, then the wielder waits out a cooldown. The bolt is a real one (fire, charged
 * creepers, witches from villagers), except that it never strikes the wielder who called it.
 */
public final class ThunderstrikeModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    /** Ten seconds between bolts, per wielder. */
    static final int COOLDOWN_TICKS = 200;
    private static final String LAST_STRIKE = "exile_tinkers:thunderstrike_at";

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity attacker = context.getAttacker();
        Entity target = context.getTarget();
        if (!context.isFullyCharged() || !(attacker.level() instanceof ServerLevel level) || !ready(attacker, level)) {
            return;
        }
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) {
            return;
        }
        bolt.moveTo(target.getX(), target.getY(), target.getZ());
        if (attacker instanceof ServerPlayer player) {
            bolt.setCause(player);
        }
        bolt.getPersistentData().putUUID(LAST_STRIKE, attacker.getUUID());
        level.addFreshEntity(bolt);
        attacker.getPersistentData().putLong(LAST_STRIKE, level.getGameTime());
    }

    private static boolean ready(LivingEntity attacker, ServerLevel level) {
        return !attacker.getPersistentData().contains(LAST_STRIKE)
                || level.getGameTime() - attacker.getPersistentData().getLong(LAST_STRIKE) >= COOLDOWN_TICKS;
    }

    /** The wielder stands at arm's length from the target, inside the bolt's reach: their own bolt spares them. */
    public static void spareWielder(EntityStruckByLightningEvent event) {
        LightningBolt bolt = event.getLightning();
        if (bolt.getPersistentData().hasUUID(LAST_STRIKE)
                && bolt.getPersistentData().getUUID(LAST_STRIKE).equals(event.getEntity().getUUID())) {
            event.setCanceled(true);
        }
    }
}
