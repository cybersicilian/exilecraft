package com.cybersicilian.exile_tinkers.modifier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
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
 * Tithing, the Wither's Dissonant-only drop (#3455; docs/bosses/10-wither.md § Resonance modes): the brand that comes
 * due, in your hand. A hit marks its target for {@value #MARK_TICKS} ticks; every hit you land on it meanwhile is
 * counted, and when the mark runs out it pays a quarter of the count again, at once. One mark a wielder on a target,
 * and the payment never starts another. Afterring repeats each blow a moment later; this one waits and pays the
 * whole reckoning, so it rewards staying on one foe.
 */
public final class TithingModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    static final int MARK_TICKS = 160;
    static final float SHARE = 0.25F;

    /** One standing mark; server thread only. */
    private static final class Mark {
        final LivingEntity target;
        final UUID by;
        final long due;
        float dealt;

        Mark(LivingEntity target, UUID by, long due, float dealt) {
            this.target = target;
            this.by = by;
            this.due = due;
            this.dealt = dealt;
        }
    }

    private static final List<Mark> MARKS = new ArrayList<>();
    /** Set while a mark pays, so the payment is never counted toward a mark of its own. */
    private static boolean paying;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(TithingModifier::onServerTick);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (paying || target == null || damageDealt <= 0 || target.level().isClientSide) return;
        count(target, context.getAttacker().getUUID(), damageDealt, target.level().getGameTime());
    }

    /** Counts {@code dealt} toward {@code by}'s mark on {@code target}, setting the mark when there is none. */
    static void count(LivingEntity target, UUID by, float dealt, long now) {
        for (Mark m : MARKS) {
            if (m.target == target && m.by.equals(by)) {
                m.dealt += dealt;
                return;
            }
        }
        MARKS.add(new Mark(target, by, now + MARK_TICKS, dealt));
    }

    /** What a mark that counted {@code dealt} pays when it comes due. */
    static float owed(float dealt) {
        return dealt * SHARE;
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (MARKS.isEmpty()) return;
        List<Mark> due = new ArrayList<>();
        for (Iterator<Mark> it = MARKS.iterator(); it.hasNext(); ) {
            Mark m = it.next();
            if (m.target.isRemoved() || !m.target.isAlive()) {
                it.remove();
            } else if (m.target.level().getGameTime() >= m.due) {
                it.remove();
                due.add(m);
            }
        }
        due.forEach(TithingModifier::pay); // after the loop: a payment can kill
    }

    /** The mark comes due: its share lands, credited to whoever set it. */
    private static void pay(Mark m) {
        if (!(m.target.level() instanceof ServerLevel level)) return;
        Entity by = level.getEntity(m.by);
        DamageSource source = by instanceof Player p ? level.damageSources().playerAttack(p)
                : by instanceof LivingEntity l ? level.damageSources().mobAttack(l) : level.damageSources().magic();
        paying = true;
        try {
            m.target.invulnerableTime = 0;
            m.target.hurt(source, owed(m.dealt));
        } finally {
            paying = false;
        }
        level.sendParticles(ParticleTypes.SOUL, m.target.getX(), m.target.getY(0.6), m.target.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
        level.playSound(null, m.target.getX(), m.target.getY(), m.target.getZ(), SoundEvents.WITHER_SKELETON_HURT,
                SoundSource.PLAYERS, 0.6F, 0.6F);
    }
}
