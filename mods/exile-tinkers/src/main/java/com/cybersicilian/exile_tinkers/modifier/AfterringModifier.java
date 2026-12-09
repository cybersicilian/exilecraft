package com.cybersicilian.exile_tinkers.modifier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
 * Afterring, the Tolling Ring's Dissonant-only drop (#1019; docs/bosses/01-tolling-ring.md, DESIGN-CALLS bosses 11): the
 * bell's echo toll in your hand. A hit rings again on the same target {@value #DELAY} ticks later for a quarter of the
 * damage it dealt. Bellbronze's Tolling marks the enemies round the target; this repeats the blow on the one target.
 */
public final class AfterringModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    static final int DELAY = 16;
    static final float SHARE = 0.25F;

    /** One echo waiting to land; server thread only. */
    private record Echo(LivingEntity target, UUID by, float damage, long due) {}

    private static final List<Echo> PENDING = new ArrayList<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(AfterringModifier::onServerTick);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target == null || damageDealt <= 0 || context.isExtraAttack() || target.level().isClientSide) return;
        PENDING.add(new Echo(target, context.getAttacker().getUUID(), damageDealt * SHARE,
                target.level().getGameTime() + DELAY));
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        List<Echo> due = new ArrayList<>();
        for (Iterator<Echo> it = PENDING.iterator(); it.hasNext(); ) {
            Echo e = it.next();
            if (e.target.isRemoved() || !e.target.isAlive()) {
                it.remove();
            } else if (e.target.level().getGameTime() >= e.due) {
                it.remove();
                due.add(e);
            }
        }
        due.forEach(AfterringModifier::ring); // after the loop: a ring can kill, and a kill can start another hit
    }

    /** The echo lands: the share of the first hit, credited to whoever struck it. */
    private static void ring(Echo e) {
        if (!(e.target.level() instanceof ServerLevel level)) return;
        Entity by = level.getEntity(e.by);
        DamageSource source = by instanceof Player p ? level.damageSources().playerAttack(p)
                : by instanceof LivingEntity l ? level.damageSources().mobAttack(l) : level.damageSources().magic();
        e.target.invulnerableTime = 0;
        e.target.hurt(source, e.damage);
        level.playSound(null, e.target.getX(), e.target.getY(), e.target.getZ(), SoundEvents.BELL_BLOCK,
                SoundSource.PLAYERS, 0.4F, 1.9F);
    }
}
