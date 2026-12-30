package com.cybersicilian.exile_frontier.boss;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A capped hold (docs/bosses/README.md, Shared boss primitives; its first consumer is Kaplan's Grab, #1942): a boss
 * seizes one player and keeps them at a point of its body for at most {@code cap} ticks. The group frees them by
 * damage: once {@link #struck} has counted {@code free} of the boss's health against the holding part, the hold
 * breaks. However it ends, the player gets the director's grace, so no new tell picks them as they land. The boss
 * says where the held player is each tick, what a hit on the holding part is, and what happens at each end (a throw
 * when the cap runs out, a drop when they are freed); this only keeps the count and the player in place.
 *
 * <p>A held player is not shielded: whatever else the fight throws still reaches them, and they can strike from where
 * they are held (Kaplan's mask). Not saved: a reload lets go.
 */
public final class Hold {
    /** How a hold ended. */
    public enum End { NONE, CAP, FREED, LOST }

    private final int cap;
    private final float free;
    private @Nullable UUID held;
    private int ticks;
    private float taken;

    /**
     * @param cap the most ticks it holds
     * @param free the share of the boss's max health that, dealt to the holding part, frees the held player
     */
    public Hold(int cap, float free) {
        this.cap = cap;
        this.free = free;
    }

    public boolean holding() {
        return held != null;
    }

    public boolean holds(Player player) {
        return player.getUUID().equals(held);
    }

    public @Nullable Player held(ServerLevel level) {
        return held == null ? null : level.getPlayerByUUID(held);
    }

    /** Ticks it has held so far. */
    public int ticks() {
        return ticks;
    }

    /** Takes {@code player}: false while it already holds someone, or for a player it can't hold. */
    public boolean seize(Player player) {
        if (held != null || com.cybersicilian.exile_core.skills.SentinelGuard.anchored(player) || !player.isAlive() || player.isSpectator() || player.isCreative()) return false;
        held = player.getUUID();
        ticks = 0;
        taken = 0.0F;
        player.stopRiding();
        return true;
    }

    /**
     * Server, each tick: keeps the held player at {@code at} and counts the cap. {@link End#CAP} on the tick the cap
     * runs out and {@link End#LOST} when they died or left; both let go (the boss then throws, or does nothing).
     */
    public End tick(ServerLevel level, Vec3 at) {
        if (held == null) return End.NONE;
        Player p = level.getPlayerByUUID(held);
        if (p == null || !p.isAlive() || p.isSpectator()) {
            held = null;
            return End.LOST;
        }
        p.teleportTo(at.x, at.y, at.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0.0F;
        p.hurtMarked = true;
        if (++ticks < cap) return End.NONE;
        return End.CAP;
    }

    /**
     * A blow of {@code amount} landed on the holding part of a boss with {@code maxHealth}: true when that frees the
     * held player ({@link End#FREED}; the boss then drops them and calls {@link #release}).
     */
    public boolean struck(float amount, float maxHealth) {
        if (held == null) return false;
        taken += amount;
        return taken >= maxHealth * free;
    }

    /** Lets go: the player it held (null if none, or gone), now in the director's grace. */
    public @Nullable Player release(ServerLevel level, AttackDirector director) {
        if (held == null) return null;
        Player p = level.getPlayerByUUID(held);
        held = null;
        ticks = 0;
        taken = 0.0F;
        if (p != null) director.grace(p.getUUID(), level.getGameTime());
        return p;
    }
}
