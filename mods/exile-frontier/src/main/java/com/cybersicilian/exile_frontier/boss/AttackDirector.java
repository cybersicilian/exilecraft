package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile_core.combat.PartyScaling;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.music.ExileMusic;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
 * are in {@code #exile_core:scales_itself}, so Core does not also scale them on hit. And it keeps every tell audible:
 * while one winds up, the music of the players near is held {@link ExileMusic#TELL_DB} down until it lands (#1256).
 *
 * <p>A boss too big to do one thing at a time asks as <b>actors</b> instead ({@link #admit(String, UUID, long, int)};
 * Kaplan's Axe, Hand and Clamp, #1942): each actor has one tell slot of its own, so as many tells fly as it has
 * actors, and across them no player takes more than {@link #LANDINGS} landings in any {@link #LANDING_WINDOW} ticks.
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
    /** An actor's tell: kept {@link #LANDING_WINDOW} ticks past its landing, for the landing cap. */
    private record ActorTell(String actor, @Nullable UUID target, long landsAt) {
    }

    /** Across a boss's actors, the most landings one player takes in any {@link #LANDING_WINDOW} ticks. */
    public static final int LANDINGS = 2;
    public static final int LANDING_WINDOW = 30;
    private final List<ActorTell> actorTells = new ArrayList<>();
    /** The game tick the players near have their music ducked to. */
    private long duckedTo = Long.MIN_VALUE;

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
     * As {@link #admit(UUID, long, int)} for one of a boss's actors: {@code actor} may have one tell in flight, whatever
     * the others are doing, and the tell is refused if {@code target} is in grace, if it would land within
     * {@link #SPACING} ticks of another actor's landing on them, or if it would be their third landing in
     * {@link #LANDING_WINDOW} ticks.
     */
    public boolean admit(String actor, @Nullable UUID target, long now, int tellTicks) {
        actorTells.removeIf(t -> t.landsAt() + LANDING_WINDOW <= now);
        long lands = now + tellTicks;
        List<Long> theirs = new ArrayList<>();
        for (ActorTell t : actorTells) {
            if (t.landsAt() > now && t.actor().equals(actor)) return false; // its one slot is taken
            if (target != null && target.equals(t.target())) {
                if (Math.abs(t.landsAt() - lands) < SPACING) return false;
                theirs.add(t.landsAt());
            }
        }
        if (target != null) {
            if (graceUntil.getOrDefault(target, Long.MIN_VALUE) > now) return false;
            theirs.add(lands);
            theirs.sort(null);
            for (int i = 0; i + LANDINGS < theirs.size(); i++) {
                if (theirs.get(i + LANDINGS) - theirs.get(i) < LANDING_WINDOW) return false;
            }
        }
        actorTells.add(new ActorTell(actor, target, lands));
        return true;
    }

    /** Whether {@code actor} has a tell shown and not yet landed. */
    public boolean inFlight(String actor, long now) {
        for (ActorTell t : actorTells) {
            if (t.landsAt() > now && t.actor().equals(actor)) return true;
        }
        return false;
    }

    /** Actors' landings on {@code player} admitted for game ticks {@code from} (inclusive) to {@code to} (exclusive). */
    public int landings(UUID player, long from, long to) {
        int n = 0;
        for (ActorTell t : actorTells) {
            if (player.equals(t.target()) && t.landsAt() >= from && t.landsAt() < to) n++;
        }
        return n;
    }

    /** Gives {@code actor}'s slot back before its tell lands (the blow was called off). */
    public void release(String actor, long now) {
        actorTells.removeIf(t -> t.landsAt() > now && t.actor().equals(actor));
    }

    /**
     * One tick of a hit-stop ({@link BossImpact#hitStop}): the boss's wind-ups wait a tick, so every tell in flight lands
     * a tick later. Its spacing then holds across the stop, rather than a tell counted as landed while its blow is still
     * held (#2162).
     */
    void hold() {
        tells.replaceAll(t -> new Tell(t.target(), t.landsAt() + 1));
        actorTells.replaceAll(t -> new ActorTell(t.actor(), t.target(), t.landsAt() + 1));
    }

    /** Tells shown and not yet landed. */
    public int inFlight(long now) {
        prune(now);
        return tells.size();
    }

    /** Forgets every tell (a reset, a phase change that clears the floor). */
    public void clear() {
        tells.clear();
        actorTells.clear();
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
        duck(boss, now);
        if (now % 20 != 0) return;
        graceUntil.values().removeIf(until -> until <= now);
        int players = boss.level().getEntitiesOfClass(Player.class, boss.getBoundingBox().inflate(PartyScaling.RADIUS),
                p -> p.isAlive() && !p.isSpectator()).size();
        if (players > 0) PartyScaling.scale(boss, Scaling.partyHealthFactor(players, PlayerData.CFG));
    }

    /** Ducks the music of the players near under the tells in flight, until the last of them lands. */
    private void duck(FrontierBoss boss, long now) {
        long last = Long.MIN_VALUE;
        for (Tell t : tells) last = Math.max(last, t.landsAt());
        for (ActorTell t : actorTells) last = Math.max(last, t.landsAt());
        if (last <= duckedTo || last <= now || !(boss.level() instanceof ServerLevel level)) return;
        duckedTo = last;
        String key = "exile_frontier:tell/" + boss.getStringUUID();
        double r = FrontierBoss.PRESENT * FrontierBoss.PRESENT;
        for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(boss) < r)) {
            ExileMusic.duck(p, key, ExileMusic.TELL_DB, (int) (last - now));
        }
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
