package com.cybersicilian.exile_core.skills.passive;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.passive.Passive.Kind;
import com.cybersicilian.exile_core.skills.passive.Passive.Scope;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The {@code damage}, {@code harm}, {@code heal} and {@code unseen} passives, read on the hit, the heal or the look that
 * they change. Damage and harm multiply into the amount alongside Exile Core's other bonuses
 * ({@link com.cybersicilian.exile_core.skills.SkillEffects}); a sum of harm taken off never passes
 * {@link Passives#MOST}.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class PassiveHits {
    private PassiveHits() {}

    @SubscribeEvent
    public static void onHit(LivingIncomingDamageEvent e) {
        LivingEntity victim = e.getEntity();
        if (victim.level().isClientSide()) return;
        DamageSource src = e.getSource();
        LivingEntity attacker = src.getEntity() instanceof LivingEntity l ? l : null;
        float amount = e.getAmount();
        if (attacker != null && attacker != victim) {
            if (attacker instanceof Player hitter) {
                if (NicheActs.real(hitter)) {
                    amount *= (float) (1 + Passives.own((ServerPlayer) hitter, Kind.DAMAGE, pv -> dealt(pv, src, victim), new Cue.Hit(src, victim)));
                }
                amount *= (float) (1 + Passives.aura(hitter, Kind.DAMAGE, pv -> dealt(pv, src, victim)));
            } else {
                amount *= (float) (1 + Passives.mobOwn(attacker, Kind.DAMAGE, pv -> dealt(pv, src, victim), new Cue.Hit(src, victim)));
            }
        }
        if (NicheActs.real(victim)) {
            amount *= (float) Passives.less(Passives.own((ServerPlayer) victim, Kind.HARM,
                    pv -> pv.scope() == Scope.SELF && taken(pv, src, attacker), new Cue.Hit(src, attacker)));
        } else if (!(victim instanceof Player)) {
            amount *= (float) Passives.less(Passives.mobOwn(victim, Kind.HARM,
                    pv -> pv.scope() == Scope.SELF && taken(pv, src, attacker), new Cue.Hit(src, attacker)));
        }
        if (victim instanceof Player) amount *= (float) Passives.less(Passives.aura(victim, Kind.HARM, pv -> taken(pv, src, attacker)));
        if (victim instanceof OwnableEntity pet && pet.getOwner() instanceof ServerPlayer owner && NicheActs.real(owner)) {
            amount *= (float) Passives.less(Passives.own(owner, Kind.HARM,
                    pv -> pv.scope() == Scope.PETS && taken(pv, src, attacker), new Cue.Hit(src, attacker)));
        }
        e.setAmount(amount);
    }

    @SubscribeEvent
    public static void onHeal(LivingHealEvent e) {
        LivingEntity entity = e.getEntity();
        if (entity.level().isClientSide() || e.getAmount() <= 0) return;
        double bonus = NicheActs.real(entity)
                ? Passives.own((ServerPlayer) entity, Kind.HEAL, pv -> true, Cue.Hit.NONE)
                : !(entity instanceof Player) ? Passives.mobOwn(entity, Kind.HEAL, pv -> true, Cue.Hit.NONE) : 0.0;
        if (bonus > 0) e.setAmount((float) (e.getAmount() * (1 + bonus)));
    }

    /** How far a mob notices you from: vanilla's visibility share, which a mob's targeting reads. */
    @SubscribeEvent
    public static void onLooked(LivingEvent.LivingVisibilityEvent e) {
        if (!NicheActs.real(e.getEntity()) || e.getLookingEntity() == null) return;
        Entity looker = e.getLookingEntity();
        double unseen = Passives.own((ServerPlayer) e.getEntity(), Kind.UNSEEN, pv -> is(pv, looker),
                new Cue.Hit(null, looker instanceof LivingEntity l ? l : null));
        if (unseen > 0) e.modifyVisibility(Passives.less(unseen));
    }

    /** A damage row fits a hit by its damage type and what it lands on. */
    private static boolean dealt(Passive pv, DamageSource src, LivingEntity victim) {
        return (pv.damage() == null || pv.damage().test(src.typeHolder())) && is(pv, victim);
    }

    /** A harm row fits a hit by its damage type and who dealt it. */
    private static boolean taken(Passive pv, DamageSource src, @Nullable LivingEntity attacker) {
        return (pv.damage() == null || pv.damage().test(src.typeHolder()))
                && (pv.entities() == null || attacker != null && is(pv, attacker));
    }

    static boolean is(Passive pv, Entity e) {
        return pv.entities() == null || pv.entities().test(BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(e.getType()));
    }
}
