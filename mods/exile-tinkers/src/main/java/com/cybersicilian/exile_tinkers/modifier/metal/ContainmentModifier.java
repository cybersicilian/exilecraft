package com.cybersicilian.exile_tinkers.modifier.metal;

import com.cybersicilian.exile.rules.gear.MetalVerbs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Iridium's trait, Containment (Act 9, #3511): iridium alloy is what contains stellar matter (material-roles.md, C9),
 * and an iridium edge closes the same vessel round what it strikes. A struck foe is contained for
 * {@link MetalVerbs#CONTAIN_TICKS} ticks: it cannot teleport (an enderman's blink, a shulker's, a chorus hop) and a
 * blast it sets off goes nowhere (a creeper's burst is swallowed: no damage, no hole). Commands still move it.
 *
 * <p>Not Taproot (holds a foe to the ground: no jump, flight, climb or knockback), Hush (no healing) or Put Back
 * (returns it to where it stood): those hold where a foe is or what it mends; this holds what it would let out. Two
 * Artefact verbs touch the same foes and do other things: Ash-Bound drags a teleporter back to a mark after it has
 * leapt, and Gelcut stops a slime's split. Neither stops the leap or the blast.
 */
public final class ContainmentModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    private static final String UNTIL = "exile_tinkers:contained_until";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ContainmentModifier::onTeleport);
        NeoForge.EVENT_BUS.addListener(ContainmentModifier::onExplosion);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target != null && !target.level().isClientSide && damageDealt > 0.0F) contain(target);
    }

    /** {@code target} is contained for {@link MetalVerbs#CONTAIN_TICKS} ticks from now. */
    static void contain(LivingEntity target) {
        target.getPersistentData().putLong(UNTIL, target.level().getGameTime() + MetalVerbs.CONTAIN_TICKS);
    }

    static boolean contained(Entity entity) {
        return entity instanceof LivingEntity living
                && MetalVerbs.holds(living.level().getGameTime(), living.getPersistentData().getLong(UNTIL));
    }

    static void onTeleport(EntityTeleportEvent event) {
        if (event instanceof EntityTeleportEvent.TeleportCommand
                || event instanceof EntityTeleportEvent.SpreadPlayersCommand) {
            return;
        }
        Entity entity = event.getEntity();
        if (!entity.level().isClientSide && contained(entity)) event.setCanceled(true);
    }

    static void onExplosion(ExplosionEvent.Start event) {
        Entity source = event.getExplosion().getDirectSourceEntity();
        if (source == null || event.getLevel().isClientSide() || !contained(source)) return;
        event.setCanceled(true);
        if (event.getLevel() instanceof ServerLevel level) {
            level.playSound(null, source.getX(), source.getY(), source.getZ(),
                    SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 1.0F, 0.6F);
        }
    }
}
