package com.cybersicilian.exile_tinkers.modifier;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Gloamroot's trait, Taproot (the Mother's drop, Act 5, docs/bosses/31-mother.md § Drops and material; #3161): the
 * dark-red heartwood of her root mass holds what it strikes. A foe it strikes is held to the ground for
 * {@value #HOLD_TICKS} ticks: it cannot jump, fly, climb or be knocked away. It may still walk and strike. Not
 * Ironwood's Deciduous, not the Heavy prefab's Immovable (which holds <i>you</i>), not Gravewax's Hush.
 */
public final class TaprootModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    static final int HOLD_TICKS = 40;
    /** Who is held, and the game time it ends; server only, and gone with the entity. */
    private static final Map<LivingEntity, Long> HELD = new WeakHashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(TaprootModifier::onKnockBack);
        NeoForge.EVENT_BUS.addListener(TaprootModifier::onJump);
        NeoForge.EVENT_BUS.addListener(TaprootModifier::onTick);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target != null && !target.level().isClientSide && damageDealt > 0.0F) hold(target);
    }

    /** {@code target} is held to the ground for {@link #HOLD_TICKS} ticks from now. */
    static void hold(LivingEntity target) {
        HELD.put(target, target.level().getGameTime() + HOLD_TICKS);
    }

    static boolean held(LivingEntity target) {
        if (HELD.isEmpty() || target.level().isClientSide) return false;
        Long until = HELD.get(target);
        if (until == null) return false;
        if (until > target.level().getGameTime()) return true;
        HELD.remove(target);
        return false;
    }

    /** It can't be knocked away. */
    static void onKnockBack(LivingKnockBackEvent event) {
        if (held(event.getEntity())) event.setCanceled(true);
    }

    /** It can't jump: the leap is taken back as it starts. */
    static void onJump(LivingEvent.LivingJumpEvent event) {
        LivingEntity jumper = event.getEntity();
        if (!held(jumper)) return;
        Vec3 v = jumper.getDeltaMovement();
        jumper.setDeltaMovement(v.x, Math.min(v.y, 0.0), v.z);
        jumper.hurtMarked = true;
    }

    /** It can't fly or climb: whatever lifts it is taken away each tick, and a flier is drawn down. */
    static void onTick(EntityTickEvent.Pre event) {
        if (HELD.isEmpty() || !(event.getEntity() instanceof LivingEntity living) || !held(living)) return;
        if (living instanceof Player player) {
            if (player.isFallFlying()) player.stopFallFlying();
            if (player.getAbilities().flying && !player.isCreative() && !player.isSpectator()) {
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }
        if (living.onGround()) return;
        Vec3 v = living.getDeltaMovement();
        double down = living.isNoGravity() ? -0.08 : 0.0; // a flier has no weight of its own to bring it down
        if (v.y > 0.0 || down < 0.0) {
            living.setDeltaMovement(v.x, Math.min(v.y, 0.0) + down, v.z);
            living.hurtMarked = true;
        }
    }
}
