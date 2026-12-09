package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile_core.combat.PartyScaling;
import com.cybersicilian.exile_core.data.PlayerData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The fairness rules a Frontier boss's attacks pass through (#892; {@code docs/bosses/README.md}, "AttackDirector").
 * A boss asks {@link #admit} before it shows a tell, and drops the attack when refused:
 * <ul>
 *   <li>at most {@link #CAP} tells are in flight (shown, not yet landed);</li>
 *   <li>a tell aimed at a player never lands within {@link #SPACING} ticks of another landing on them;</li>
 *   <li>a player who just took a big hit from the boss (a fifth of their max health) has {@link #GRACE} ticks before
 *   a new tell may pick them.</li>
 * </ul>
 * It also scales the boss for its group, x(1 + 0.75(n - 1)) for the players within {@link PartyScaling#RADIUS}
 * blocks, counted every second and never lowered, through Core's {@link PartyScaling#scale}; the bosses that use it
 * are in {@code #exile_core:scales_itself}, so Core does not also scale them on hit.
 */
public final class AttackDirector {
    public static final int CAP = 2;
    static final int SPACING = 10;
    static final int GRACE = 40;
    /** A big hit: this share of the player's max health or more. */
    static final float BIG_HIT = 0.2F;

    /** A shown tell: who it is aimed at (null for the whole arena) and the game tick it lands on. */
    private record Tell(@Nullable UUID target, long landsAt) {
    }

    private final List<Tell> tells = new ArrayList<>();
    private final Map<UUID, Long> graceUntil = new HashMap<>();

    /**
     * Whether a tell shown now, landing in {@code tellTicks}, may go ahead; if so it is counted until it lands.
     * {@code target} is the player it is aimed at, or null for an attack on the whole arena.
     */
    public boolean admit(@Nullable UUID target, long now, int tellTicks) {
        prune(now);
        long lands = now + tellTicks;
        if (tells.size() >= CAP) return false;
        if (target != null) {
            if (graceUntil.getOrDefault(target, Long.MIN_VALUE) > now) return false;
            for (Tell t : tells) {
                if (target.equals(t.target()) && Math.abs(t.landsAt() - lands) < SPACING) return false;
            }
        }
        tells.add(new Tell(target, lands));
        return true;
    }

    /**
     * One tick of a hit-stop ({@link BossImpact#hitStop}): the boss's wind-ups wait a tick, so every tell in flight lands
     * a tick later. Its spacing then holds across the stop, rather than a tell counted as landed while its blow is still
     * held (#2162).
     */
    void hold() {
        tells.replaceAll(t -> new Tell(t.target(), t.landsAt() + 1));
    }

    /** Tells shown and not yet landed. */
    public int inFlight(long now) {
        prune(now);
        return tells.size();
    }

    /** Forgets every tell (a reset, a phase change that clears the floor). */
    public void clear() {
        tells.clear();
    }

    /** Whether new tells may not pick this player yet. */
    public boolean inGrace(UUID player, long now) {
        return graceUntil.getOrDefault(player, Long.MIN_VALUE) > now;
    }

    /** Starts this player's grace as a big hit would: a finisher they were freed from ({@link BossFinisher}). */
    public void grace(UUID player, long now) {
        graceUntil.put(player, now + GRACE);
    }

    /** Records a hit the boss landed; a big one starts that player's grace (also Legends' invasion leaders, #1166). */
    public void hitTaken(Player player, float amount, long now) {
        if (amount >= player.getMaxHealth() * BIG_HIT) graceUntil.put(player.getUUID(), now + GRACE);
    }

    /** Once a second: scale the boss for the players in the fight. */
    void tick(FrontierBoss boss) {
        long now = boss.level().getGameTime();
        prune(now);
        if (now % 20 != 0) return;
        graceUntil.values().removeIf(until -> until <= now);
        int players = boss.level().getEntitiesOfClass(Player.class, boss.getBoundingBox().inflate(PartyScaling.RADIUS),
                p -> p.isAlive() && !p.isSpectator()).size();
        if (players > 0) PartyScaling.scale(boss, Scaling.partyHealthFactor(players, PlayerData.CFG));
    }

    private void prune(long now) {
        tells.removeIf(t -> t.landsAt() <= now);
    }

    /** Feeds per-player grace: a big hit from a Frontier boss (or its projectile) gives that player room. */
    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Player player && event.getSource().getEntity() instanceof FrontierBoss boss) {
            boss.director().hitTaken(player, event.getNewDamage(), boss.level().getGameTime());
        }
    }
}
