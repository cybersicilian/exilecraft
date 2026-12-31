package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.RescuePolicy;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Warding's bonds with an ally (#2421). To ward an ally ({@link SentinelPerks#ally}), choose the ward with an empty hand.
 * <ul>
 *   <li><b>Lifeline</b>: the touch links you to that ally (one at a time): harm that takes them below half health is
 *       split, half of it to you, while you're within 32 blocks.</li>
 *   <li><b>Aegis Ward</b>: once a fight, the touch turns aside the ally's next blow within a minute.</li>
 *   <li><b>Spell Ward</b>: once a fight, the touch turns aside the next spell to hit the ally within a minute.</li>
 *   <li><b>Rekindle</b>: once a fight, an ally within 16 blocks who would die gets up again on a quarter of their
 *       health.</li>
 *   <li><b>Tourniquet</b>: crouch and use an empty hand at nothing to stop your own bleeding.</li>
 * </ul>
 */
public final class WardBonds {
    public static final String LIFELINE = "warding.lifeline", AEGIS = "warding.aegis_ward", SPELL_WARD = "warding.spell_ward",
            REKINDLE = "warding.rekindle", TOURNIQUET = "warding.tourniquet";
    static final double LINK_REACH = 32, REKINDLE_REACH = 16;
    static final int WARD = 1200, TOURNIQUET_EVERY = 200;
    private static final String AEGIS_UNTIL = "exile_aegis_until", SPELL_UNTIL = "exile_spell_ward_until";

    /** Lifeline: each warder's linked ally. */
    private static final Map<UUID, UUID> LINKS = new ConcurrentHashMap<>();
    /** Lifeline's own share, so it isn't split again. */
    private static boolean sharing;

    private WardBonds() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> {
            LINKS.remove(e.getEntity().getUUID());
            LINKS.values().removeIf(e.getEntity().getUUID()::equals);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, WardBonds::onIncoming);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, WardBonds::onDeath);
    }

    static boolean link(PerkAction c) {
        var id = c.target.getUUID();
        if (LINKS.remove(c.p.getUUID(),id)) return c.say("× " + PerkAction.label(c.target));
        LINKS.put(c.p.getUUID(),id);
        return c.say("↔ " + PerkAction.label(c.target));
    }

    static boolean ward(PerkAction c, boolean spell) {
        String key = spell ? SPELL_UNTIL : AEGIS_UNTIL;
        if (c.target.getPersistentData().getLong(key) > c.now || !FightUses.spend(c.p, spell ? SPELL_WARD : AEGIS))
            return false;
        c.target.getPersistentData().putLong(key, c.now + WARD);
        c.l.sendParticles(ParticleTypes.ENCHANT, c.target.getX(), c.target.getY(0.6), c.target.getZ(), 16, 0.4, 0.5, 0.4, 0.4);
        return true;
    }

    private static boolean spend(ServerPlayer p, String key) {
        CompoundTag d = p.getPersistentData();
        if (!d.contains(key)) return false;
        boolean holds = p.level().getGameTime() < d.getLong(key);
        d.remove(key);
        return holds;
    }

    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !(e.getEntity() instanceof ServerPlayer p)) return;
        boolean spell = e.getSource().is(SkillEffects.SPELLS) || e.getSource().is(Tags.DamageTypes.IS_MAGIC);
        if ((spell && spend(p, SPELL_UNTIL)) || spend(p, AEGIS_UNTIL)) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1F, 1.2F);
            e.setCanceled(true);
            return;
        }
        if (sharing || LINKS.isEmpty()) return;
        float half = p.getMaxHealth() / 2, above = Math.max(0, p.getHealth() - half), past = e.getAmount() - above;
        if (past <= 0) return;
        for (Map.Entry<UUID, UUID> link : LINKS.entrySet()) {
            if (!link.getValue().equals(p.getUUID()) || !(p.level().getPlayerByUUID(link.getKey()) instanceof ServerPlayer warder)
                    || warder == p || !warder.isAlive() || !SentinelPerks.ally(warder,p) || warder.distanceToSqr(p) > LINK_REACH * LINK_REACH || !ExileSkills.has(warder, LIFELINE)) continue;
            float share = past / 2;
            e.setAmount(e.getAmount() - share);
            sharing = true;
            try {
                warder.hurt(warder.damageSources().magic(), share);
            } finally {
                sharing = false;
            }
            return;
        }
    }

    /** Rekindle. */
    private static void onDeath(LivingDeathEvent e) {
        if (!RescuePolicy.rescuable(e) || !(e.getEntity() instanceof ServerPlayer ally)) return;
        List<ServerPlayer> near = new ArrayList<>(ally.level().getEntitiesOfClass(ServerPlayer.class, ally.getBoundingBox().inflate(REKINDLE_REACH),
                w -> w != ally && w.isAlive() && w.distanceToSqr(ally) <= REKINDLE_REACH * REKINDLE_REACH && SentinelPerks.ally(w, ally) && NicheActs.real(w) && ExileSkills.has(w, REKINDLE)));
        for (ServerPlayer warder : near) {
            if (!FightUses.spend(warder, REKINDLE)) continue;
            e.setCanceled(true);
            com.cybersicilian.exile_core.body.ExileBody.keepAlive(ally, ally.getMaxHealth() / 4);
            ally.serverLevel().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, ally.getX(), ally.getY(0.6), ally.getZ(), 30, 0.4, 0.6, 0.4, 0.3);
            ally.level().playSound(null, ally.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1F, 1.4F);
            return;
        }
    }

    /** Tourniquet, from the empty-handed crouch-use relay ({@code StrikeVerbs}): every bleeding effect ends. */
    public static void tourniquet(ServerPlayer p) {
        if (!p.isAlive() || !ExileSkills.has(p, TOURNIQUET) || !NicheActs.real(p)) return;
        if (!bleeding(p) || !NicheActs.rationed(p, "tourniquet", TOURNIQUET_EVERY)) return;
        staunch(p);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1F, 0.8F);
    }

    private static boolean bleed(MobEffectInstance fx) {
        return fx.getEffect().unwrapKey().map(k -> k.location().getPath().endsWith("bleeding")).orElse(false);
    }

    static boolean bleeding(ServerPlayer p) {
        return WarriorPerks.bleeding(p) || p.getActiveEffects().stream().anyMatch(WardBonds::bleed);
    }

    static boolean staunch(ServerPlayer p) {
        boolean stopped = WarriorPerks.bleeding(p);
        WarriorPerks.staunch(p);
        for (MobEffectInstance fx : List.copyOf(p.getActiveEffects()))
            if (bleed(fx)) stopped |= p.removeEffect(fx.getEffect());
        return stopped;
    }
}
