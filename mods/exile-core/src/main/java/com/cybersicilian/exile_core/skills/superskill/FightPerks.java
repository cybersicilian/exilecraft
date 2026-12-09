package com.cybersicilian.exile_core.skills.superskill;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.bestiary.SketchingKitItem;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.SkillEffects;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Combat's perks (several kinds of weapon on one foe), Magic's (spells taken and given) and Scholar's (a foe sighted
 * through a spyglass). Read as a hit comes in: First Aid New takes a player's damage over from there.
 */
public final class FightPerks {
    static final int STAGGER = 30, STAGGER_SLOW = 3, STOLEN = 600, SIGHT_EVERY = 10;
    static final double ROUT = 8, SIGHT = 64;
    static final float BACKLASH = 0.25F;

    /** One foe as each player has fought and studied it. */
    private static final class Foe {
        final Map<UUID, List<String>> weapons = new HashMap<>();
        final Set<UUID> sighters = new HashSet<>(), missed = new HashSet<>(), pierced = new HashSet<>();
    }

    private static final Map<LivingEntity, Foe> FOES = new WeakHashMap<>();

    private static Foe foe(LivingEntity e) { return FOES.computeIfAbsent(e, k -> new Foe()); }

    // ---- a blow landing -----------------------------------------------------------------------------------------

    /** Known Quantity: the first blow a sighted foe aims at you misses. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onAimed(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !(e.getSource().getEntity() instanceof LivingEntity from)) return;
        Foe foe = FOES.get(from);
        if (foe != null && knows(p, from, foe, "scholar.known_quantity") && foe.missed.add(p.getUUID())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHit(LivingIncomingDamageEvent e) {
        LivingEntity hit = e.getEntity();
        DamageSource source = e.getSource();
        if (e.getAmount() <= 0 || hit.level().isClientSide() || source.getEntity() == hit) return;
        boolean spell = source.is(SkillEffects.SPELLS);
        if (spell && source.getEntity() instanceof LivingEntity caster && SuperPerks.has(hit, "magic.backlash")) {
            caster.hurt(hit.damageSources().thorns(hit), e.getAmount() * BACKLASH);
        }
        if (!(source.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || p.isAlliedTo(hit)
                || hit instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())) return;
        if (spell && SuperPerks.has(p, "magic.unbind")) unbind(p, hit);
        if (hit instanceof Player) return;
        String kind = kind(source, p, spell);
        Foe foe = foe(hit);
        boolean pierce = knows(p, hit, foe, "scholar.weak_point") && foe.pierced.add(p.getUUID());
        if (kind != null) {
            List<String> kinds = foe.weapons.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
            boolean fresh = !kinds.contains(kind) && kinds.add(kind);
            if (fresh && kinds.size() == 2 && SuperPerks.has(p, "combat.change_of_hands")) stagger(hit);
            pierce |= kinds.indexOf(kind) >= 2 && SuperPerks.has(p, "combat.master_at_arms");
        }
        if (pierce) e.addReductionModifier(DamageContainer.Reduction.ARMOR, (c, reduction) -> 0);
    }

    /** What kind of weapon a hit is: a spell, a blade, a blunt weapon, a polearm, or the skill any other shot trains. */
    @Nullable
    private static String kind(DamageSource source, ServerPlayer p, boolean spell) {
        if (spell) return "spell";
        Skill s = CombatEvents.skillFor(source, p);
        String kind = s == null ? null : s == Skill.WARRIOR ? CombatEvents.meleeKind(p.getMainHandItem()) : s.id();
        return kind != null || !SuperPerks.has(p, "combat.scrapper") ? kind : scrap(source, p);
    }

    /** Scrapper: a bare fist, a tool swung in anger, or a thrown thing each count as a kind of weapon. */
    @Nullable
    static String scrap(DamageSource source, ServerPlayer p) {
        if (source.getDirectEntity() == p) return p.getMainHandItem().isEmpty() ? "fist" : "tool";
        return source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.ThrowableItemProjectile ? "thrown" : null;
    }

    private static void stagger(LivingEntity hit) {
        hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STAGGER, STAGGER_SLOW, false, false));
        hit.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STAGGER, 0, false, false));
    }

    /** Unbind strips the first good effect that medicine could lift; Steal Blessing keeps it. */
    private static void unbind(ServerPlayer p, LivingEntity hit) {
        for (MobEffectInstance i : List.copyOf(hit.getActiveEffects())) {
            if (!i.getEffect().value().isBeneficial() || !SuperPerks.passing(i)) continue;
            if (!hit.removeEffect(i.getEffect())) continue;
            if (SuperPerks.has(p, "magic.steal_blessing")) {
                int ticks = i.isInfiniteDuration() ? STOLEN : Math.min(STOLEN, i.getDuration());
                p.addEffect(new MobEffectInstance(i.getEffect(), ticks, i.getAmplifier()));
            }
            return;
        }
    }

    @SubscribeEvent
    public void onKill(LivingDeathEvent e) {
        if (!SuperPerks.has(e.getSource().getEntity(), "combat.rout")) return;
        ServerPlayer p = (ServerPlayer) e.getSource().getEntity();
        Foe foe = FOES.get(e.getEntity());
        if (foe != null && foe.weapons.getOrDefault(p.getUUID(), List.of()).size() >= 2) Truce.call(p, ROUT);
    }

    // ---- the spyglass -------------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onSpyglass(LivingEntityUseItemEvent.Tick e) {
        if (e.getDuration() % SIGHT_EVERY != 0 || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !e.getItem().canPerformAction(ItemAbilities.SPYGLASS_SCOPE)) return;
        sight(p, SketchingKitItem.sighted(p, SIGHT, o -> o instanceof Mob));
    }

    static void sight(ServerPlayer p, @Nullable LivingEntity seen) {
        if (seen != null && (SuperPerks.has(p, "scholar.known_quantity") || SuperPerks.has(p, "scholar.weak_point"))) {
            foe(seen).sighters.add(p.getUUID());
        }
    }

    /** Whether {@code p} knows this foe by their own spyglass and perk, or by a Word of Warning from someone near. */
    private static boolean knows(ServerPlayer p, LivingEntity it, Foe foe, String perk) {
        if (foe.sighters.isEmpty()) return false;
        if (foe.sighters.contains(p.getUUID()) && SuperPerks.has(p, perk)) return true;
        for (UUID id : foe.sighters) {
            Player s = it.level().getPlayerByUUID(id);
            if (s != null && s.closerThan(p, SuperPerks.COMPANY) && SuperPerks.has(s, "scholar.word_of_warning") && SuperPerks.has(s, perk)) return true;
        }
        return false;
    }
}
