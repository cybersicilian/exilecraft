package com.cybersicilian.exile_tinkers.modifier;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Wrecking, the heavyweight's verb (Alex's Caves' Boundroid drop, Act 3, #347): weight behind the blow. A fully charged
 * hit shoves harder, and a target that slams into a wall within the next three quarters of a second takes the impact
 * as damage (vanilla's fly-into-wall). Lead's mass holds you in place and gravitite's Uplift throws up; this one turns
 * the room into the weapon. Knockback resistance still holds a target, so a boss that won't budge never hits the wall.
 */
public final class WreckingModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    /** Knockback added to a fully charged hit. */
    static final float SHOVE = 0.6F;
    /** Damage a wrecked target takes when it meets a wall. */
    static final float IMPACT = 5.0F;
    /** Ticks after the hit in which a wall still counts. */
    static final int WINDOW = 15;
    /** Targets in flight, with the game time their window closes; server thread only. */
    private static final Map<LivingEntity, Long> FLYING = new WeakHashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(WreckingModifier::onServerTick);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public float beforeMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage,
            float baseKnockback, float knockback) {
        return context.isFullyCharged() && !context.isExtraAttack() ? knockback + SHOVE : knockback;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target != null && target.isAlive() && context.isFullyCharged() && !context.isExtraAttack()
                && !target.level().isClientSide) {
            launch(target);
        }
    }

    /** Opens the wall window for a target just sent flying. */
    static void launch(LivingEntity target) {
        FLYING.put(target, target.level().getGameTime() + WINDOW);
    }

    static boolean inFlight(LivingEntity target) {
        return FLYING.containsKey(target);
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (FLYING.isEmpty()) {
            return;
        }
        for (Iterator<Map.Entry<LivingEntity, Long>> it = FLYING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Long> e = it.next();
            LivingEntity target = e.getKey();
            if (target == null || !target.isAlive() || target.level().getGameTime() > e.getValue()) {
                it.remove();
            } else if (target.horizontalCollision) {
                it.remove();
                target.invulnerableTime = 0;
                target.hurt(target.damageSources().flyIntoWall(), IMPACT);
                target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 0.7F);
            }
        }
    }
}
