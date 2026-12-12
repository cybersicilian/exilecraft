package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

/**
 * Phalanx Cast: the Hoplite Spearhead's verb on spears, javelins and ranged weapons. Strikes knock a blocking shield
 * wide and drive a bronze spike through heavy armour (bonus piercing impact against armoured foes).
 */
public final class PhalanxCastModifier extends NoLevelsModifier implements MeleeHitModifierHook, ProjectileHitModifierHook {
    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
        hookBuilder.addHook(this, ModifierHooks.PROJECTILE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        if (context.isFullyCharged() && context.getLivingTarget() != null) {
            breach(context.getAttacker(), context.getLivingTarget());
        }
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier,
                                         Projectile projectile, EntityHitResult hit, LivingEntity attacker, LivingEntity target) {
        if (attacker != null && target != null) {
            breach(attacker, target);
        }
        return false;
    }

    public static void breach(LivingEntity attacker, LivingEntity target) {
        if (target instanceof Player p && p.isBlocking()) {
            p.disableShield();
            target.playSound(SoundEvents.SHIELD_BREAK, 0.9F, 1.0F);
        }
        double armor = target.getAttributeValue(Attributes.ARMOR);
        if (armor >= 4.0) {
            float bonus = Math.min(5.0F, (float) (armor * 0.25));
            target.invulnerableTime = 0;
            target.hurt(target.damageSources().mobAttack(attacker), bonus);
        }
    }
}
