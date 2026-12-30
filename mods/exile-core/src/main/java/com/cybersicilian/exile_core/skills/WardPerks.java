package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Warding's perks that hold a body together (#2421), on blows about to land on a player:
 * <ul>
 *   <li><b>Second Breath</b>: from above half health, no single blow kills you; it leaves you on one.</li>
 *   <li><b>Sanctuary</b>: once a fight, when a blow would take you or an ally within 6 blocks below one heart, for ten
 *       seconds no ally within 6 blocks of you drops below one heart.</li>
 *   <li><b>Last Stand</b>: once a fight, when your torso is all but gone (a tenth left), nothing harms you for three
 *       seconds.</li>
 * </ul>
 * Blows are cut before First Aid shares them out over the body.
 */
public final class WardPerks {
    public static final String SECOND_BREATH = "warding.second_breath", SANCTUARY = "warding.sanctuary", LAST_STAND = "warding.last_stand";
    static final float ONE_HEART = 2F, TORSO_GONE = 0.1F;
    static final double SANCTUARY_REACH = 6;
    static final int SANCTUARY_TICKS = 200, LAST_STAND_TICKS = 60;

    /** Game time each warder's Sanctuary, and each player's Last Stand, lasts until. */
    private static final Map<UUID, Long> SANCTUARY_UNTIL = new ConcurrentHashMap<>(), STANDING_UNTIL = new ConcurrentHashMap<>();

    private WardPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, WardPerks::onIncoming);
        ServerPerkTicks.add(event -> {
            var player = (ServerPlayer)event.getEntity();
            if (player.isAlive() && NicheActs.real(player) && ExileSkills.has(player,LAST_STAND))
                stand(player, player.level().getGameTime());
        });
    }

    // First Aid applies injury independently of vanilla hearts. Trigger on entering the critical band once.
    private static final java.util.Set<ServerPlayer> CRITICAL = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private static boolean stand(ServerPlayer p, long now) {
        BodyHealth body = ExileBody.health(p);
        if (body == null || body.fraction(BodyPart.TORSO) > TORSO_GONE) {
            CRITICAL.remove(p);
            return false;
        }
        if (!CRITICAL.add(p) || !FightUses.spend(p,LAST_STAND)) return false;
        STANDING_UNTIL.put(p.getUUID(), now + LAST_STAND_TICKS);
        p.level().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.5F, 1.4F);
        return true;
    }

    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        long now = p.level().getGameTime();
        if (now < STANDING_UNTIL.getOrDefault(p.getUUID(), 0L)) {
            e.setCanceled(true);
            return;
        }
        if (ExileSkills.has(p, LAST_STAND) && stand(p, now)) {
            e.setCanceled(true);
            return;
        }
        float health = p.getHealth();
        if (health > p.getMaxHealth() / 2 && e.getAmount() >= health && ExileSkills.has(p, SECOND_BREATH)) e.setAmount(health - 1);
        if (health - e.getAmount() >= ONE_HEART) return;
        for (ServerPlayer warder : p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(SANCTUARY_REACH),
                w -> w.isAlive() && w.distanceToSqr(p) <= SANCTUARY_REACH * SANCTUARY_REACH && (w == p || SentinelPerks.ally(w, p)) && NicheActs.real(w) && ExileSkills.has(w, SANCTUARY))) {
            boolean open = now < SANCTUARY_UNTIL.getOrDefault(warder.getUUID(), 0L);
            if (!open && FightUses.spend(warder, SANCTUARY)) {
                SANCTUARY_UNTIL.put(warder.getUUID(), now + SANCTUARY_TICKS);
                warder.level().playSound(null, warder.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7F, 1.6F);
                open = true;
            }
            if (open) {
                e.setAmount(Math.max(0, health - ONE_HEART));
                if (e.getAmount() <= 0) e.setCanceled(true);
                return;
            }
        }
    }
}
