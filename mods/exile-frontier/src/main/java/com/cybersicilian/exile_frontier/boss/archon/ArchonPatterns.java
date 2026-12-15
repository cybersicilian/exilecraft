package com.cybersicilian.exile_frontier.boss.archon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Count's patterns (docs/bosses/22-archon.md § The Count; #3112). At the Take each player in the room leaves a
 * pattern ({@link ArchonPattern}) holding where they stand, their facing, health, burning and Rime; at zero each
 * unbroken pattern puts its player back there as they were (damage since undone, healing since lost) with a 6-tick
 * streak, and shatters. Breaking your pattern first (one hit) keeps you where and how you are. Dying shatters it, and
 * death is never undone. In phase 2 he takes his own as well, put back to the health he had then unless it takes 6 hits
 * (3 solo, 8 for eight) first.
 *
 * <p>Hollow: once a Count, 40 ticks after a player's pattern is broken, a hiss at their feet marks a fresh Take where
 * they then stand, if 40 or more ticks remain before zero. Breaking late still works; breaking early no longer does.
 *
 * <p>With Exile Core's part health in play ({@code ExileBody}) a pattern holds each of its owner's six parts, and
 * the put-back sets every part to what it was: a limb broken since is whole again, one mended since is hurt again.
 * Without it the hearts alone are held. The Seal Arc leaves its gap round every unbroken pattern ({@link #spots}).
 */
final class ArchonPatterns {
    /** What a pattern holds of its owner. */
    private record Held(ArchonPattern pattern, Vec3 at, float yaw, float pitch, float health, int fire, int frozen,
                        @Nullable com.cybersicilian.exile.rules.body.BodyHealth body) {
    }

    static final int STREAK = 6, HIS_HITS = 6, HIS_HITS_SOLO = 3, HIS_HITS_CROWD = 8;
    /** A put-back onto his body moves you to the nearest clear floor, at most this far. */
    static final double CLEAR = 1.5;

    private final ArchonEntity archon;
    private final Map<UUID, Held> held = new HashMap<>();
    private @Nullable Held his;
    /** Hollow's retake: the game tick each broken pattern's owner is taken again, and who has been this Count. */
    private final Map<UUID, Long> retakeAt = new HashMap<>();
    private final java.util.Set<UUID> retaken = new java.util.HashSet<>();
    static final int RETAKE = 40;

    ArchonPatterns(ArchonEntity archon) {
        this.archon = archon;
    }

    /** The Take: a pattern of each player in the room (and, {@code self}, of him). */
    void take(ServerLevel level, boolean self) {
        clear();
        List<Player> players = archon.players();
        for (Player p : players) takeOf(level, p);
        if (self) {
            int hits = players.size() <= 1 ? HIS_HITS_SOLO : players.size() >= 8 ? HIS_HITS_CROWD : HIS_HITS;
            his = new Held(ArchonPattern.of(level, archon, hits), archon.position(), archon.getYRot(), archon.getXRot(),
                    archon.getHealth(), 0, 0, null);
        }
    }

    private void takeOf(ServerLevel level, Player p) {
        // The six parts as they are now, copied: the store's own object goes on changing under the fight.
        com.cybersicilian.exile.rules.body.BodyHealth body = p instanceof ServerPlayer sp
                ? com.cybersicilian.exile_core.body.ExileBody.health(sp) : null;
        if (body != null) body = body.copy();
        ArchonPattern pattern = ArchonPattern.of(level, p, 1);
        pattern.limbs(body, p.getHealth() / Math.max(1.0F, p.getMaxHealth()));
        held.put(p.getUUID(), new Held(pattern, p.position(), p.getYRot(), p.getXRot(), p.getHealth(),
                p.getRemainingFireTicks(), p.getTicksFrozen(), body));
        level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 1.0, p.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
    }

    /** Each tick: a dead owner's pattern shatters with them; in a Hollow world a broken one is taken again, once. */
    void tick(ServerLevel level) {
        long now = level.getGameTime();
        boolean hollow = com.cybersicilian.exile_frontier.boss.Resonance.hollow(level.getServer());
        held.entrySet().removeIf(e -> {
            Player p = level.getPlayerByUUID(e.getKey());
            if (p != null && p.isAlive()) {
                boolean broken = e.getValue().pattern().broken();
                if (broken && hollow && retaken.add(e.getKey())) retakeAt.put(e.getKey(), now + RETAKE);
                return broken;
            }
            e.getValue().pattern().shatter();
            return true;
        });
        if (his != null && his.pattern().broken()) his = null;
        retakeAt.entrySet().removeIf(e -> {
            if (e.getValue() > now) return false;
            Player p = level.getPlayerByUUID(e.getKey());
            if (p != null && p.isAlive() && archon.toZero() >= RETAKE && archon.players().contains(p)) {
                level.playSound(null, p.blockPosition(), com.cybersicilian.exile_frontier.registry.FrontierRegistries.CRYOPOD_HISS.get(),
                        SoundSource.HOSTILE, 1.0F, 1.4F);
                takeOf(level, p);
            }
            return true;
        });
    }

    /** Where each unbroken player's pattern stands: where Ring Down draws its circles in a Count's last 100 ticks. */
    List<Vec3> spots() {
        List<Vec3> out = new ArrayList<>();
        for (Held h : held.values()) {
            if (!h.pattern().broken()) out.add(h.at());
        }
        return out;
    }

    /** A player's own mark, where their unbroken pattern will put them back; null with none. */
    @Nullable Vec3 markOf(UUID player) {
        Held h = held.get(player);
        return h == null || h.pattern().broken() ? null : h.at();
    }

    /** Zero: every unbroken pattern puts its owner back, and shatters. */
    void putBack(ServerLevel level) {
        for (Map.Entry<UUID, Held> e : held.entrySet()) {
            Held h = e.getValue();
            Player p = level.getPlayerByUUID(e.getKey());
            if (h.pattern().broken() || p == null || !p.isAlive()) continue;
            Vec3 to = clearOf(h.at());
            streak(level, p.position(), to);
            if (p instanceof ServerPlayer sp) sp.teleportTo(level, to.x, to.y, to.z, h.yaw(), h.pitch());
            else p.teleportTo(to.x, to.y, to.z);
            // Part by part where the body keeps parts (the hearts then follow them); the hearts alone where it doesn't.
            if (!(p instanceof ServerPlayer body && com.cybersicilian.exile_core.body.ExileBody.restore(body, h.body()))) {
                p.setHealth(Math.min(h.health(), p.getMaxHealth()));
            }
            archon.seals().forget(p.getUUID()); // a put-back may carry you over a seal
            p.setRemainingFireTicks(h.fire());
            p.setTicksFrozen(h.frozen());
            p.fallDistance = 0.0F;
            archon.attacks().putBack(p); // 20 ticks in which nothing of his lands
            h.pattern().shatter();
        }
        held.clear();
        if (his != null && !his.pattern().broken()) {
            streak(level, archon.position(), his.at());
            archon.teleportTo(his.at().x, his.at().y, his.at().z);
            archon.setYRot(his.yaw());
            archon.setHealth(Math.min(his.health(), archon.getMaxHealth()));
            his.pattern().shatter();
        }
        his = null;
    }

    /** Off his body: the nearest spot within {@link #CLEAR} that is not inside him, else where it was. */
    private Vec3 clearOf(Vec3 at) {
        AABB body = archon.getBoundingBox();
        if (!body.contains(at.add(0.0, 0.1, 0.0))) return at;
        Vec3 away = new Vec3(at.x - archon.getX(), 0.0, at.z - archon.getZ());
        if (away.lengthSqr() < 1.0E-4) away = new Vec3(1.0, 0.0, 0.0);
        away = away.normalize();
        for (double d = 0.25; d <= CLEAR; d += 0.25) {
            Vec3 p = at.add(away.scale(d));
            if (!body.contains(p.add(0.0, 0.1, 0.0))) return p;
        }
        return at.add(away.scale(CLEAR));
    }

    /** The 6-tick blue-white streak, drawn at once along its line. */
    private static void streak(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        int n = Math.max(2, (int) (d.length() * 2.0));
        for (int i = 0; i <= n; i++) {
            Vec3 p = from.add(d.scale((double) i / n));
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 1.0, p.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    /** All patterns gone without putting anyone back (a reset, his death, the memorable moment's shatter). */
    void clear() {
        for (Held h : new ArrayList<>(held.values())) h.pattern().shatter();
        held.clear();
        if (his != null) his.pattern().shatter();
        his = null;
        retakeAt.clear();
        retaken.clear();
    }

    /** A player's pattern and Hollow retake as they stand at {@code now}, for a GameTest's failure message. */
    String stateOf(UUID player, long now) {
        Held h = held.get(player);
        Long at = retakeAt.get(player);
        return (h == null ? "no pattern held" : h.pattern().broken() ? "pattern held, broken" : "pattern held, whole, at " + h.at())
                + ", retaken this Count " + retaken.contains(player)
                + ", retake " + (at == null ? "not due" : "due in " + (at - now) + " ticks");
    }

    boolean holds(UUID player) {
        Held h = held.get(player);
        return h != null && !h.pattern().broken();
    }

    boolean holdsHim() {
        return his != null && !his.pattern().broken();
    }
}
