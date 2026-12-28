package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.Reactions;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.Stain;
import com.cybersicilian.exile_core.hints.GameplayDiscovery;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * Stains on creatures in the world (docs/progression/spellcraft.md, Stains and liquids): which a creature wears, putting
 * them on and washing them off, and what a spell hit does with them through {@link Reactions}. Chilled and Burning are
 * vanilla's freeze and fire meters; the other six are {@link StainEffects}. Spell adapters call
 * {@link #spellHit}; weather and water call {@link #apply}.
 */
public final class Stains {
    private Stains() {}

    /** How long a stain clings once put on, unless refreshed. */
    static final int TICKS = 200;

    /** The stains this creature wears now. */
    public static Set<Stain> on(LivingEntity e) {
        EnumSet<Stain> out = EnumSet.noneOf(Stain.class);
        for (Stain s : Stain.values()) {
            boolean has = switch (s) {
                case CHILLED -> e.getTicksFrozen() > 0;
                case BURNING -> e.isOnFire();
                default -> StainEffects.of(s).map(e::hasEffect).orElse(false);
            };
            if (has) out.add(s);
        }
        return out;
    }

    public static void put(LivingEntity e, Stain s) {
        switch (s) {
            case CHILLED -> e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze(), e.getTicksFrozen() + 40));
            case BURNING -> e.igniteForSeconds(4);
            default -> StainEffects.of(s).ifPresent(h -> e.addEffect(new MobEffectInstance(h, TICKS)));
        }
    }

    public static void remove(LivingEntity e, Stain s) {
        switch (s) {
            case CHILLED -> e.setTicksFrozen(0);
            case BURNING -> e.clearFire();
            default -> StainEffects.of(s).ifPresent(e::removeEffect);
        }
    }

    /** A spell of {@code school} hits {@code target} for {@code damage}: the damage after reactions. */
    public static float spellHit(LivingEntity target, School school, float damage) {
        return spellHit(target, school, damage, null);
    }

    /** Keep the caster through reaction resolution so only a real chain hit earns discovery. */
    public static float spellHit(LivingEntity target, School school, float damage, @Nullable LivingEntity caster) {
        ServerPlayer source = school == School.LIGHTNING && caster instanceof ServerPlayer player ? player : null;
        return react(target, new Reactions.Hit.Words(school), damage, source);
    }

    /** A liquid, the weather or a coating puts {@code stain} on {@code target}, with whatever reactions follow. */
    public static void apply(LivingEntity target, Stain stain) {
        react(target, new Reactions.Hit.Applied(stain), 0, null);
    }

    private static float react(LivingEntity target, Reactions.Hit hit, float damage, @Nullable ServerPlayer lightningCaster) {
        Set<Stain> before = on(target);
        boolean undead = target.getType().is(EntityTypeTags.UNDEAD);
        Reactions.Outcome o = Reactions.resolve(StainReactions.INSTANCE.table(), before, hit, damage, undead);
        for (Stain s : before) if (!o.stains().contains(s)) remove(target, s);
        for (Stain s : o.stains()) if (!before.contains(s) || hitLeaves(hit, s)) put(target, s);
        ServerPlayer wetStrike = before.contains(Stain.WET) ? lightningCaster : null;
        for (Reactions.Effect fx : o.effects()) carryOut(target, fx, o.damage(), wetStrike);
        return o.damage();
    }

    /** A stain the hit itself leaves is refreshed even when it was already there. */
    private static boolean hitLeaves(Reactions.Hit hit, Stain s) {
        return Reactions.leaves(hit).filter(s::equals).isPresent();
    }

    private static void carryOut(LivingEntity target, Reactions.Effect fx, float damage, @Nullable ServerPlayer wetStrike) {
        if (!(target.level() instanceof ServerLevel level)) return;
        switch (fx) {
            case CHAIN -> near(target, 4).stream().findFirst().ifPresent(n -> {
                if (n.hurt(level.damageSources().lightningBolt(), Math.max(1, damage / 2))) {
                    GameplayDiscovery.STORM.record(wetStrike);
                }
            });
            case STUN -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 9));
            case STEAM -> {
                target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30));
                level.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getEyeY(), target.getZ(), 8, .3, .3, .3, .02);
            }
            case BURST -> {
                level.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY(.5), target.getZ(), 24, .8, .5, .8, .05);
                for (LivingEntity n : near(target, 2.5)) {
                    n.hurt(level.damageSources().onFire(), 2);
                    n.igniteForSeconds(3);
                }
            }
            case SPREAD -> near(target, 2).forEach(n -> n.igniteForSeconds(4));
            case DEEP_CHILL -> target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze(),
                    target.getTicksFrozen() + target.getTicksRequiredToFreeze() / 2));
            // Read where their verbs live (blood costs, holy heals); the stain itself is the marker.
            case CHEAP_BLOOD, NO_HOLY_HEAL -> {}
        }
    }

    /** Other living creatures within {@code r} of {@code e}, nearest first. */
    private static List<LivingEntity> near(LivingEntity e, double r) {
        List<LivingEntity> out = e.level().getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(r),
                n -> n != e && n.isAlive());
        out.sort((a, b) -> Double.compare(a.distanceToSqr(e), b.distanceToSqr(e)));
        return out;
    }
}
