package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Remembered Fall's fight (docs/bosses/21-echoes.md § The Remembered Fall; #3111). Its <b>ghost</b>
 * ({@link FallGhostEntity}) is the planner: it moves and attacks, and the star replays its exact position, heading and
 * clips {@link #LAG} ticks behind. The ghost never hurts. Each strike it makes leaves a gold outline that fills over the
 * 60 ticks, so a full mark is landing now. The verb is the group's: be somewhere else when the ghost's mark fills.
 *
 * <ul>
 *   <li><b>Starfall Dive</b>: the ghost climbs 12 over a player (20) and dives (10); a radius-4 ring; 35%, knockback 3.
 *   From phase 2 the <b>Comet Chain</b>: three dives 20 ticks apart at up to three players.</li>
 *   <li><b>Tail Sweep</b>: coil (20) and spin; radius 8 round it, 0 to 3 up, but the 90° wedge where the tail starts and
 *   ends is safe; 25%.</li>
 *   <li><b>Shell Shards</b> (phases 1 and 2): plates open (15) and six circles of radius 1.5 (eight in phase 2); 15%,
 *   at most two on one player.</li>
 *   <li><b>Burning Trail</b>: the ghost flies a curve 1.5 up for 40 ticks; the star flies it 60 later (30% to those it
 *   meets) and the ribbon burns 40 ticks behind it (5% each 10 ticks).</li>
 * </ul>
 * The ghost acts every 80 ticks in phase 1, every 40 from phase 2. Not yet (#3111's remainder): {@code SafeCell}'s check
 * before a commit, the star lying 30 ticks after a dive, the Fall Remembered, the Last Night, Wedge Slam, Crater Echo
 * and the drifting pieces of the shard.
 */
final class FallFight {
    enum Kind { DIVE, TAIL, SHARD, TRAIL, BURN }

    static final int LAG = 60, CLIMB = 20, DROP = 10, COIL = 20, OPEN = 15, TRAIL_TICKS = 40, BURN_TICKS = 40, BURN_EVERY = 10;
    static final double HOVER = 5.0, CLIMB_UP = 12.0, DIVE_R = 4.0, TAIL_R = 8.0, TAIL_SAFE = 45.0, TAIL_UP = 3.0, SHARD_R = 1.5,
            SHARD_SPREAD = 8.0, TRAIL_UP = 1.5, TRAIL_SPEED = 0.45, BODY_R = 1.5, DRIFT = 0.3;
    static final float DIVE = 0.35F, TAIL = 0.25F, SHARD = 0.15F, TRAIL = 0.30F, BURN = 0.05F;

    /** One tick of the ghost: where it was, its heading, and the clip it began then (if any). */
    private record Frame(Vec3 at, float yaw, @Nullable String clip) {
    }

    /** A mark the ghost left: what lands, where, heading, how wide, and when (the fight's tick). */
    private record Mark(Kind kind, Vec3 at, double heading, double r, int drawn, int lands, Set<UUID> struck) {
    }

    /** A move the ghost is making: what, toward whom, and its own tick. */
    private static final class Move {
        final Kind kind;
        final Vec3 target;
        int t;
        Vec3 start = Vec3.ZERO;
        double bend;

        Move(Kind kind, Vec3 target) {
            this.kind = kind;
            this.target = target;
        }
    }

    private final EchoEntity star;
    private @Nullable FallGhostEntity ghost;
    private final ArrayDeque<Frame> frames = new ArrayDeque<>();
    private final List<Mark> marks = new ArrayList<>();
    private final ArrayDeque<Move> moves = new ArrayDeque<>();
    private final Map<UUID, Integer> shardHits = new HashMap<>();
    private Vec3 ghostAt = Vec3.ZERO;
    private float ghostYaw;
    private @Nullable String clip;
    private int tick, rest = 40;

    FallFight(EchoEntity star) {
        this.star = star;
    }

    void tick(ServerLevel level) {
        tick++;
        if (ghost == null || ghost.isRemoved()) {
            ghost = FrontierRegistries.FALL_GHOST.get().create(level);
            if (ghost == null) return;
            ghostAt = star.position();
            ghost.moveTo(ghostAt);
            level.addFreshEntity(ghost);
        }
        List<Player> players = star.players();
        clip = null;
        steerGhost(level, players);
        ghost.fly(ghostAt, ghostYaw);
        if (clip != null) ghost.act(clip);
        frames.addLast(new Frame(ghostAt, ghostYaw, clip));
        if (frames.size() > LAG) replay(frames.pollFirst());
        tickMarks(level, players);
    }

    /** The star a step behind: the ghost's place and clip of {@link #LAG} ticks ago. */
    private void replay(Frame f) {
        star.setPos(f.at().x, f.at().y, f.at().z);
        star.setYRot(f.yaw());
        star.setYBodyRot(f.yaw());
        if (f.clip() != null) star.act(f.clip());
    }

    // ---- the ghost ----

    private void steerGhost(ServerLevel level, List<Player> players) {
        Move m = moves.peekFirst();
        if (m == null) {
            if (!players.isEmpty() && --rest <= 0) plan(players);
            Player near = players.isEmpty() ? null : nearest(players, ghostAt);
            if (near != null) drift(near.position().add(0.0, HOVER, 0.0));
            return;
        }
        if (m.t == 0) m.start = ghostAt;
        m.t++;
        switch (m.kind) {
            case DIVE -> dive(level, m);
            case TAIL -> tail(m);
            case SHARD -> shards(m, players);
            case TRAIL -> trail(m);
            default -> m.t = Integer.MAX_VALUE;
        }
        if (m.t == Integer.MAX_VALUE) moves.pollFirst();
    }

    private void plan(List<Player> players) {
        int phase = star.phase();
        rest = phase >= 2 ? 40 : 80;
        List<Kind> deck = new ArrayList<>(List.of(Kind.DIVE, Kind.TAIL, Kind.TRAIL));
        if (phase < 3) deck.add(Kind.SHARD);
        Kind kind = deck.get(star.getRandom().nextInt(deck.size()));
        if (kind == Kind.DIVE && phase >= 2) { // the Comet Chain: up to three dives, one a player
            List<Player> shuffled = new ArrayList<>(players);
            java.util.Collections.shuffle(shuffled, new java.util.Random(star.getRandom().nextLong()));
            for (int i = 0; i < Math.min(3, shuffled.size()); i++) moves.add(new Move(Kind.DIVE, shuffled.get(i).position()));
            return;
        }
        Player target = players.get(star.getRandom().nextInt(players.size()));
        moves.add(new Move(kind, target.position()));
    }

    private void drift(Vec3 to) {
        Vec3 d = to.subtract(ghostAt);
        double len = d.length();
        if (len > 1.0E-3) {
            ghostAt = ghostAt.add(d.scale(Math.min(DRIFT, len) / len));
            ghostYaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        }
    }

    /** Climb over the target, then drop onto where it stood: a ring that fills for 60 ticks. */
    private void dive(ServerLevel level, Move m) {
        int climb = star.phase() >= 2 ? CLIMB / 2 : CLIMB;
        Vec3 over = m.target.add(0.0, CLIMB_UP, 0.0);
        if (m.t == 1) clip = "dive_rise";
        if (m.t <= climb) {
            ghostAt = m.start.lerp(over, (double) m.t / climb);
        } else if (m.t <= climb + DROP) {
            if (m.t == climb + 1) clip = "dive";
            ghostAt = over.lerp(m.target, (double) (m.t - climb) / DROP);
        }
        if (m.t == climb + DROP) {
            marks.add(new Mark(Kind.DIVE, m.target, 0.0, DIVE_R, tick, tick + LAG, new HashSet<>()));
            BossSound.play(level, m.target, "boss.remembered_fall.whistle", 0.6F, 1.6F); // the ghost's quiet whistle
            m.t = Integer.MAX_VALUE;
        }
    }

    private void tail(Move m) {
        if (m.t == 1) {
            clip = "tail_coil";
            Vec3 d = m.target.subtract(ghostAt);
            ghostYaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        }
        if (m.t == COIL) {
            clip = "tail_spin";
            double heading = Math.toRadians(ghostYaw + 90.0F);
            marks.add(new Mark(Kind.TAIL, ghostAt, heading, TAIL_R, tick, tick + LAG, new HashSet<>()));
            m.t = Integer.MAX_VALUE;
        }
    }

    private void shards(Move m, List<Player> players) {
        if (m.t == 1) clip = "shell_open";
        if (m.t < OPEN) return;
        int n = star.phase() >= 2 ? 8 : 6;
        for (int i = 0; i < n; i++) {
            Vec3 base = players.isEmpty() ? ghostAt : players.get(i % players.size()).position();
            double a = star.getRandom().nextDouble() * Math.PI * 2.0, r = (i < players.size() ? 0.5 : 1.0)
                    * star.getRandom().nextDouble() * SHARD_SPREAD;
            Vec3 at = new Vec3(base.x + Math.cos(a) * r, Math.floor(base.y), base.z + Math.sin(a) * r);
            marks.add(new Mark(Kind.SHARD, at, 0.0, SHARD_R, tick, tick + LAG, new HashSet<>()));
        }
        shardHits.clear();
        m.t = Integer.MAX_VALUE;
    }

    /** A smooth curve 1.5 up, bending one way, never doubling back; each step leaves the star's path and its burn. */
    private void trail(Move m) {
        if (m.t == 1) {
            clip = "trail";
            m.bend = (star.getRandom().nextBoolean() ? 1 : -1) * Math.toRadians(2.0);
            Vec3 d = m.target.subtract(ghostAt);
            ghostYaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        }
        double heading = Math.toRadians(ghostYaw + 90.0F) + m.bend;
        ghostYaw = (float) Math.toDegrees(heading) - 90.0F;
        Vec3 next = ghostAt.add(Math.cos(heading) * TRAIL_SPEED, 0.0, Math.sin(heading) * TRAIL_SPEED);
        ghostAt = new Vec3(next.x, m.target.y + TRAIL_UP, next.z);
        Set<UUID> body = m.t == 1 ? new HashSet<>() : marks.isEmpty() ? new HashSet<>() : lastTrailStruck();
        marks.add(new Mark(Kind.TRAIL, ghostAt, heading, BODY_R, tick, tick + LAG, body));
        if (m.t >= TRAIL_TICKS) m.t = Integer.MAX_VALUE;
    }

    /** The struck set the current trail shares, so its body hits each player once. */
    private Set<UUID> lastTrailStruck() {
        for (int i = marks.size() - 1; i >= 0; i--) if (marks.get(i).kind() == Kind.TRAIL) return marks.get(i).struck();
        return new HashSet<>();
    }

    // ---- marks ----

    private void tickMarks(ServerLevel level, List<Player> players) {
        for (int k = marks.size() - 1; k >= 0; k--) {
            Mark m = marks.get(k);
            if (tick < m.lands()) {
                if ((tick - m.drawn()) % 4 == 0) draw(level, m);
                continue;
            }
            switch (m.kind()) {
                case DIVE -> {
                    BossSound.play(level, m.at(), "boss.remembered_fall.whistle", 3.0F, 0.8F);
                    level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), m.at().x, m.at().y + 0.5, m.at().z, 60, 2.0, 0.5, 2.0, 0.2);
                    for (Player p : players) {
                        if (p.position().distanceTo(m.at()) <= m.r() && star.strike(p, "remembered_fall_dive", DIVE)) {
                            Vec3 away = p.position().subtract(m.at());
                            p.knockback(3.0, -away.x, -away.z);
                            p.hurtMarked = true;
                        }
                    }
                    marks.remove(k);
                }
                case TAIL -> {
                    for (Player p : players) if (tailHits(m, p.position())) star.strike(p, "remembered_fall_tail", TAIL);
                    marks.remove(k);
                }
                case SHARD -> {
                    for (Player p : players) {
                        if (flat(p.position(), m.at()) > m.r()) continue;
                        int n = shardHits.getOrDefault(p.getUUID(), 0);
                        if (n < 2 && star.strike(p, "remembered_fall_shard", SHARD)) shardHits.put(p.getUUID(), n + 1);
                    }
                    marks.remove(k);
                }
                case TRAIL -> { // the star passes here now; the ribbon behind it starts to burn
                    for (Player p : players) {
                        if (p.position().add(0.0, 1.0, 0.0).distanceTo(m.at()) <= m.r() && m.struck().add(p.getUUID())) {
                            star.strike(p, "remembered_fall_trail", TRAIL);
                        }
                    }
                    marks.set(k, new Mark(Kind.BURN, m.at(), 0.0, BODY_R, tick, tick + BURN_TICKS, new HashSet<>()));
                }
                case BURN -> marks.remove(k);
            }
        }
        for (Mark m : marks) { // the ribbon burning behind the star
            if (m.kind() != Kind.BURN) continue;
            if ((tick - m.drawn()) % 3 == 0) {
                level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), m.at().x, m.at().y - TRAIL_UP + 0.2, m.at().z, 1, 0.6, 0.1, 0.6, 0.0);
            }
            if ((tick - m.drawn()) % BURN_EVERY != 0) continue;
            for (Player p : players) {
                if (flat(p.position(), m.at()) <= 1.5 && Math.abs(p.getY() - (m.at().y - TRAIL_UP)) <= 2.0) {
                    star.strike(p, "remembered_fall_burn", BURN);
                }
            }
        }
    }

    private static boolean tailHits(Mark m, Vec3 p) {
        Vec3 off = new Vec3(p.x - m.at().x, 0.0, p.z - m.at().z);
        double d = off.length();
        double up = p.y - m.at().y;
        if (d > m.r() || up > TAIL_UP || up < -1.0) return false;
        if (d < 1.0E-3) return true;
        double a = Math.toDegrees(Math.atan2(off.z, off.x) - m.heading());
        a = Mth.wrapDegrees(a + 180.0); // the tail starts and ends behind the heading
        return Math.abs(a) > TAIL_SAFE;
    }

    /** The gold outline, filling from the edge in as it nears landing. */
    private void draw(ServerLevel level, Mark m) {
        double fill = (double) (tick - m.drawn()) / Math.max(1, m.lands() - m.drawn());
        double inner = m.r() * (1.0 - fill);
        int n = Mth.ceil(m.r() * 6.0);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2.0 * i / n;
            if (m.kind() == Kind.TAIL && Math.abs(Mth.wrapDegrees(Math.toDegrees(a - m.heading()) + 180.0)) <= TAIL_SAFE) continue;
            for (double r : new double[]{m.r(), Math.max(0.2, inner)}) {
                level.sendParticles(EchoesRig.fx(EchoesRig.P_MOTE), m.at().x + Math.cos(a) * r, m.at().y + 0.1,
                        m.at().z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    private static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private static @Nullable Player nearest(List<Player> players, Vec3 to) {
        Player best = null;
        double bestD = Double.MAX_VALUE;
        for (Player p : players) {
            double d = p.distanceToSqr(to);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    /** The ghost gone with the star (death, a reset, an unload). */
    void clear() {
        if (ghost != null) ghost.discard();
        ghost = null;
        frames.clear();
        marks.clear();
        moves.clear();
    }
}
