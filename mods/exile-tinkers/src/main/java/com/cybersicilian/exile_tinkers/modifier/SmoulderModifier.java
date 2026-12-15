package com.cybersicilian.exile_tinkers.modifier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
 * Smoulder, Kaplan's Dissonant-only drop (#1942, Ian 2026-12-13 on #3485; docs/bosses/23-kaplan.md § Resonance
 * modes; not compiled): the Kiln's fire, which only a hand at it puts out. A hit on a burning target stacks; at
 * {@value #STACKS} stacks its fire can't be put out for {@value #HOLD_TICKS} ticks: water, rain and its own running
 * out are undone each tick, and the burn it would have taken is dealt all the same. The stacks fade
 * {@value #FADE_TICKS} ticks after the last hit. It sets nothing alight itself: bring the fire (Fiery, a lit
 * arrow, a burning floor), and this keeps it.
 */
public final class SmoulderModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    static final int STACKS = 5;
    static final int HOLD_TICKS = 100;
    static final int FADE_TICKS = 100;

    /** One target's stacks and hold; server thread only. */
    private static final class Brand {
        final LivingEntity target;
        int stacks;
        long last;
        /** Game time its fire is held until, or 0. */
        long heldUntil;

        Brand(LivingEntity target) {
            this.target = target;
        }
    }

    private static final List<Brand> BRANDS = new ArrayList<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SmoulderModifier::onServerTick);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target == null || damageDealt <= 0 || target.level().isClientSide || !target.isOnFire()) return;
        if (stack(target, target.level().getGameTime()) && target.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.LAVA, target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.4, 0.3, 0.0);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS,
                    0.7F, 0.6F);
        }
    }

    /** A hit on burning {@code target} at {@code now}: one more stack. True when this hit took hold of its fire. */
    static boolean stack(LivingEntity target, long now) {
        Brand brand = null;
        for (Brand b : BRANDS) {
            if (b.target == target) brand = b;
        }
        if (brand == null) BRANDS.add(brand = new Brand(target));
        if (now < brand.heldUntil) return false; // held already: nothing stacks until it lets go
        if (now - brand.last > FADE_TICKS) brand.stacks = 0;
        brand.last = now;
        if (++brand.stacks < STACKS) return false;
        brand.stacks = 0;
        brand.heldUntil = now + HOLD_TICKS;
        return true;
    }

    /** Stacks on {@code target} at {@code now}, for the tests. */
    static int stacks(LivingEntity target, long now) {
        for (Brand b : BRANDS) {
            if (b.target == target) return now - b.last > FADE_TICKS ? 0 : b.stacks;
        }
        return 0;
    }

    /** Whether {@code target}'s fire is held at {@code now}. */
    static boolean held(LivingEntity target, long now) {
        for (Brand b : BRANDS) {
            if (b.target == target) return now < b.heldUntil;
        }
        return false;
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (BRANDS.isEmpty()) return;
        for (Iterator<Brand> it = BRANDS.iterator(); it.hasNext(); ) {
            Brand b = it.next();
            LivingEntity target = b.target;
            if (target.isRemoved() || !target.isAlive()) {
                it.remove();
                continue;
            }
            long now = target.level().getGameTime();
            if (now >= b.heldUntil) {
                if (now - b.last > FADE_TICKS) it.remove();
                continue;
            }
            if (target.getRemainingFireTicks() > 0) continue; // burning as it should
            int left = (int) (b.heldUntil - now);
            target.setRemainingFireTicks(left); // put out, and lit again
            if (left % 20 == 0) target.hurt(target.damageSources().onFire(), 1.0F); // the burn the water took
        }
    }
}
