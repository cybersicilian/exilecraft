package com.cybersicilian.exile_core.bossfight;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * One boss's fight ({@link BossFights}): who is in it, how often each of them has died in it, and when one of them was
 * last near the boss. It lives in memory while the boss is loaded and the fight goes on; nothing is saved.
 */
final class BossFight {
    final LivingEntity boss;
    private final Set<UUID> roster = new HashSet<>();
    private final Map<UUID, Integer> deaths = new HashMap<>();
    /** The server tick a fighter of the roster was last within reach of the boss. */
    private long lastNear;
    /** A death left nobody standing: the next check sends the boss away. */
    boolean wiped;

    BossFight(LivingEntity boss, long now) {
        this.boss = boss;
        this.lastNear = now;
    }

    UUID bossId() {
        return boss.getUUID();
    }

    Set<UUID> roster() {
        return roster;
    }

    boolean has(UUID player) {
        return roster.contains(player);
    }

    void enlist(UUID player, long now) {
        roster.add(player);
        lastNear = now;
    }

    /** Counts a death and returns the seconds that player waits to respawn. */
    int died(UUID player) {
        int before = deaths.merge(player, 1, Integer::sum) - 1;
        return BossFights.waitSeconds(before);
    }

    /** Whether the boss is alive and still in its world: not dead, unloaded or removed. */
    boolean present() {
        return boss.isAlive() && boss.level() instanceof ServerLevel level && level.getEntity(boss.getUUID()) == boss;
    }

    /** Enlists every living fighter within {@code reach} of the boss, which keeps the fight from lapsing. */
    void gather(long now, double reach) {
        if (!(boss.level() instanceof ServerLevel level)) return;
        for (ServerPlayer p : level.players()) {
            if (BossFights.standing(p) && p.distanceToSqr(boss) < reach * reach) enlist(p.getUUID(), now);
        }
    }

    /** Ticks since a fighter of the roster was within reach. */
    long away(long now) {
        return now - lastNear;
    }

    /** Whether anyone on the roster but {@code except} is online, alive and fighting. */
    boolean anyoneStanding(MinecraftServer server, @Nullable UUID except) {
        for (UUID id : roster) {
            if (id.equals(except)) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && BossFights.standing(p)) return true;
        }
        return false;
    }
}
