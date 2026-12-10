package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.common.Tags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * The Ooze Regent's Dissonant drop (#2732; docs/bosses/02-ooze-regent.md § Resonance modes), set from Clotted Gel in a
 * melee weapon. Its one role is pinning: every hit coats the target in gel, and the fifth hit within
 * {@link #WINDOW} ticks roots a mob for {@link #ROOT} ticks (a boss is slowed 30% for {@link #BOSS_SLOW} ticks
 * instead), once per target every {@link #COOLDOWN} ticks. The count lives on the target, so a group's hits add up.
 */
public final class GummedModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    static final int HITS = 5, WINDOW = 80, ROOT = 20, BOSS_SLOW = 40, COOLDOWN = 200;
    private static final String KEY = "exile_tinkers.gummed";

    /** What a coat did: nothing yet, a mob rooted, or a boss slowed. */
    enum Coat { COATED, ROOTED, SLOWED, RESTING }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target == null || damageDealt <= 0 || !(target.level() instanceof ServerLevel level)) return;
        Coat coat = coat(target, level.getGameTime());
        level.sendParticles(ParticleTypes.ITEM_SLIME, target.getX(), target.getY(0.5), target.getZ(), 6,
                target.getBbWidth() / 2, target.getBbHeight() / 3, target.getBbWidth() / 2, 0.05);
        if (coat == Coat.ROOTED || coat == Coat.SLOWED) {
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SLIME_BLOCK_PLACE,
                    SoundSource.PLAYERS, 1.0F, 0.6F);
        }
    }

    /**
     * What the fifth hit gives: a boss Slowness II (30%) for {@link #BOSS_SLOW} ticks, a mob a high amplifier that
     * stops its walk outright for {@link #ROOT}. A target that refuses effects (the vanilla Wither and Dragon) shrugs
     * it off.
     */
    static MobEffectInstance pin(boolean boss) {
        return boss ? new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BOSS_SLOW, 1)
                : new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ROOT, 9, false, true);
    }

    /** One gel-coated hit on {@code target} at {@code now}: counts it, and pins it on the fifth. */
    static Coat coat(LivingEntity target, long now) {
        CompoundTag data = target.getPersistentData().getCompound(KEY);
        if (now < data.getLong("Rest")) return Coat.RESTING;
        int hits = now - data.getLong("From") > WINDOW ? 0 : data.getInt("Hits");
        if (hits == 0) data.putLong("From", now);
        hits++;
        Coat coat = Coat.COATED;
        if (hits >= HITS) {
            boolean boss = target.getType().is(Tags.EntityTypes.BOSSES);
            target.addEffect(pin(boss));
            if (!boss && target instanceof Mob mob) mob.getNavigation().stop();
            data.putLong("Rest", now + COOLDOWN);
            hits = 0;
            coat = boss ? Coat.SLOWED : Coat.ROOTED;
        }
        data.putInt("Hits", hits);
        target.getPersistentData().put(KEY, data);
        return coat;
    }
}
