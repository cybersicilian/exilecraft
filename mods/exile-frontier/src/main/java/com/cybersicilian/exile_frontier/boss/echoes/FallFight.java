package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.echoes.FallMarks.Kind;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Remembered Fall's fight (docs/bosses/21-echoes.md § The Remembered Fall; #3111). Its <b>ghost</b>
 * ({@link FallGhostEntity}) is the planner: it moves and attacks, and the star replays its exact position, heading and
 * clips {@link #LAG} ticks behind. The ghost never hurts. Each strike it makes leaves a gold mark that fills until the
 * star lands it ({@link FallMarks}). The verb is the group's: be somewhere else when the ghost's mark fills.
 *
 * <ul>
 *   <li><b>Starfall Dive</b>: the ghost climbs 12 over a player (20) and dives (10); the star lies 30 ticks where it
 *   lands. From the break the <b>Comet Chain</b>: three dives 20 ticks apart at up to three players (two, alone).</li>
 *   <li><b>Tail Sweep</b>: coil (20) and spin; <b>Shell Shards</b> (before the Last Night): six circles, eight after
 *   the break, twelve for eight players; <b>Burning Trail</b>: a curve 1.5 up for 40 ticks that never doubles back.</li>
 *   <li><b>Wedge Slam</b> (after the break): the ghost slams one wedge's outer edge (20 + 10); it tilts when the star
 *   does. Never the wedge a crater is filling on.</li>
 *   <li><b>Crater Echo</b> (after the Last Night, every {@link #CRATER_EVERY} ticks, and the ghost's first act then):
 *   it climbs 16 and tumbles onto one piece (30 + 20).</li>
 *   <li><b>The Fall Remembered</b> (phase 2 begins): the ghost climbs 64 over the well (60) and falls for 100; its
 *   crater fills for the lag, the star lands, and the shard breaks ({@link #broke}). Untargetable throughout.</li>
 *   <li><b>The Last Night</b> (phase 3 begins): both climb 20 out of reach and hang there, untargetable; the far
 *   bells sound, the wedges speed up, and the ghost comes down with a Crater Echo.</li>
 * </ul>
 * The ghost acts every 80 ticks, every 40 after the break (100 and 60 against one player), with at most one, two and
 * then three strikes pending. Before it commits it asks {@link SafeCell} that every player has a clear 2 × 2 cell in
 * walking reach, and waits {@link #WAIT} ticks if not. A scene waits for the marks already drawn to land.
 *
 * <p>Dissonant's Second Memory (from the Last Night): the planner leads by another {@link #LAG}, a second ghost follows
 * it at {@link #LAG} and strikes at half strength, and the star strikes in full at twice {@link #LAG}.
 */
final class FallFight {
    enum Act { DIVE, TAIL, SHARD, TRAIL, WEDGE, CRATER, GREAT_FALL, LAST_NIGHT }

    static final int LAG = 60, CLIMB = 20, DROP = 10, LIE = 30, COIL = 20, SPIN = 12, OPEN = 15, TRAIL_TICKS = 40,
            SLAM_FLY = 15, SLAM_TELL = 20, SLAM = 10, CRATER_CLIMB = 30, CRATER_DROP = 20, CRATER_LIE = 20,
            CRATER_EVERY = 400, GREAT_CLIMB = 60, GREAT_DROP = 100, NIGHT_CLIMB = 20, NIGHT_BELLS = 80, NIGHT_HANG = 140,
            WAIT = 20, FIRST = 40;
    static final double HOVER = 5.0, CLIMB_UP = 12.0, CRATER_UP = 16.0, GREAT_UP = 64.0, NIGHT_UP = 20.0,
            SHARD_SPREAD = 8.0, TRAIL_SPEED = 0.45, TRAIL_BEND = 2.0, DRIFT = 0.3, SLAM_R = 20.0;

    /** One tick of the planner: where it was, its heading, and the clip it began then (if any). */
    private record Frame(Vec3 at, float yaw, @Nullable String clip) {
    }

    /** A move the ghost is making: what, toward where, its marks' places, and its own tick. */
    private static final class Move {
        final Act act;
        final Vec3 target;
        final List<Vec3> points;
        final double heading;
        final int piece, lit;
        final boolean lie;
        int t, strike;
        Vec3 start = Vec3.ZERO;

        Move(Act act, Vec3 target, List<Vec3> points, double heading, int piece, int lit, boolean lie) {
            this.act = act;
            this.target = target;
            this.points = points;
            this.heading = heading;
            this.piece = piece;
            this.lit = lit;
            this.lie = lie;
        }

        static Move at(Act act, Vec3 target) {
            return new Move(act, target, List.of(), 0.0, 0, 0, false);
        }
    }

    private final EchoEntity star;
    private final FallMarks marks;
    private @Nullable FallGhostEntity ghost, memory;
    private final List<Frame> frames = new ArrayList<>();
    private final ArrayDeque<Move> moves = new ArrayDeque<>();
    private Vec3 ghostAt = Vec3.ZERO;
    private float ghostYaw;
    private @Nullable String clip;
    private int tick, rest = FIRST, nextCrater, sceneUntil;
    private boolean second;

    FallFight(EchoEntity star) {
        this.star = star;
        this.marks = new FallMarks(star, this);
    }

    int clock() {
        return tick;
    }

    /** How far behind the planner the star is. */
    int lag() {
        return second ? LAG * 2 : LAG;
    }

    /** Whether the Second Memory runs: a ghost between the planner and the star, striking at half. */
    boolean second() {
        return second;
    }

    /** True through the Fall Remembered and the Last Night: nothing lands on it. */
    boolean untargetable() {
        return tick < sceneUntil;
    }

    void tick(ServerLevel level) {
        tick++;
        if (ghost == null || ghost.isRemoved()) {
            ghost = spawn(level, 0);
            if (ghost == null) return;
            ghostAt = star.position();
        }
        if (second && (memory == null || memory.isRemoved())) memory = spawn(level, 2);
        List<Player> players = star.arena().standing();
        clip = null;
        steer(level, players);
        ghost.fly(ghostAt, ghostYaw);
        if (clip != null) ghost.act(clip);
        frames.add(new Frame(ghostAt, ghostYaw, clip));
        if (second && memory != null && frames.size() > LAG) {
            Frame f = frames.get(frames.size() - 1 - LAG);
            memory.fly(f.at(), f.yaw());
            if (f.clip() != null) memory.act(f.clip());
        }
        if (frames.size() > lag()) replay(frames.remove(0));
        marks.tick(level, players);
    }

    private @Nullable FallGhostEntity spawn(ServerLevel level, int look) {
        FallGhostEntity g = FrontierRegistries.FALL_GHOST.get().create(level);
        if (g == null) return null;
        g.moveTo(star.position());
        g.look(look);
        level.addFreshEntity(g);
        return g;
    }

    /** The star a step behind: the planner's place and clip of {@link #lag} ticks ago. */
    private void replay(Frame f) {
        star.setPos(f.at().x, f.at().y, f.at().z);
        star.setYRot(f.yaw());
        star.setYBodyRot(f.yaw());
        star.setYHeadRot(f.yaw());
        if (f.clip() != null) star.act(f.clip());
    }

    // ---- the ghost ----

    private void steer(ServerLevel level, List<Player> players) {
        if (rest > 0) rest--;
        Move m = moves.peekFirst();
        if (m == null) {
            EchoShard shard = star.shard();
            if (shard.stage() < star.phase()) { // a scene is due: it waits for the marks already drawn
                if (marks.pending() == 0) moves.add(Move.at(shard.stage() < 2 ? Act.GREAT_FALL : Act.LAST_NIGHT, shard.well()));
            } else if (!players.isEmpty() && rest <= 0 && !plan(players)) {
                rest = WAIT;
            }
            Player near = nearest(players, ghostAt);
            drift((near != null ? near.position() : shard.well()).add(0.0, HOVER, 0.0));
            return;
        }
        if (m.t == 0) m.start = ghostAt;
        m.t++;
        boolean done = switch (m.act) {
            case DIVE -> dive(level, m);
            case TAIL -> tail(m);
            case SHARD -> shards(m);
            case TRAIL -> trail(level, m);
            case WEDGE -> wedge(m);
            case CRATER -> crater(level, m);
            case GREAT_FALL -> greatFall(level, m);
            case LAST_NIGHT -> lastNight(level, m);
        };
        if (done) moves.pollFirst();
    }

    /** Chooses the ghost's next strike and commits it if every player still has a way out; false to wait. */
    private boolean plan(List<Player> players) {
        EchoShard shard = star.shard();
        int stage = shard.stage();
        if (marks.pending() >= stage) return false;
        boolean solo = players.size() == 1;
        Player target = players.get(star.getRandom().nextInt(players.size()));
        Vec3 aim = EchoArena.leashed(shard.well(), target.position());
        List<Move> planned = new ArrayList<>();
        Act act;
        if (stage >= 3 && tick >= nextCrater) {
            act = Act.CRATER;
        } else {
            List<Act> deck = new ArrayList<>(List.of(Act.DIVE, Act.TAIL, Act.TRAIL));
            if (stage < 3) deck.add(Act.SHARD);
            if (stage >= 2) deck.add(Act.WEDGE);
            act = deck.get(star.getRandom().nextInt(deck.size()));
        }
        int piece = shard.piece(target.position());
        if (act == Act.WEDGE && (piece < 1 || marks.craterOn(piece) || shard.tilted() == piece)) act = Act.TAIL;
        switch (act) {
            case DIVE -> {
                int dives = stage < 2 ? 1 : solo ? 2 : Math.min(3, Math.max(2, players.size()));
                List<Player> order = new ArrayList<>(players);
                order.remove(target);
                java.util.Collections.shuffle(order, new java.util.Random(star.getRandom().nextLong()));
                order.add(0, target);
                for (int i = 0; i < dives; i++) {
                    Vec3 at = EchoArena.leashed(shard.well(), order.get(i % order.size()).position());
                    if (i >= order.size()) { // the same player again: beside the first ring, not on it
                        double a = star.getRandom().nextDouble() * Math.PI * 2.0;
                        at = EchoArena.leashed(shard.well(), at.add(Math.cos(a) * 5.0, 0.0, Math.sin(a) * 5.0));
                    }
                    planned.add(new Move(Act.DIVE, at, List.of(), 0.0, 0, 0, i == dives - 1));
                }
            }
            case TAIL -> planned.add(new Move(Act.TAIL, new Vec3(ghostAt.x, target.getY(), ghostAt.z), List.of(),
                    Math.atan2(target.getZ() - ghostAt.z, target.getX() - ghostAt.x), 0, marks.lit(false, players), false));
            case SHARD -> {
                int n = players.size() >= 8 ? 12 : stage >= 2 ? 8 : 6;
                List<Vec3> points = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    Vec3 base = players.get(i % players.size()).position();
                    double a = star.getRandom().nextDouble() * Math.PI * 2.0;
                    double r = (i < players.size() ? 0.5 : 1.0) * star.getRandom().nextDouble() * SHARD_SPREAD;
                    points.add(new Vec3(base.x + Math.cos(a) * r, Math.floor(base.y), base.z + Math.sin(a) * r));
                }
                planned.add(new Move(Act.SHARD, aim, points, 0.0, 0, 0, false));
            }
            case TRAIL -> {
                List<Vec3> ribbon = ribbon(target.position());
                if (ribbon == null) return false;
                planned.add(new Move(Act.TRAIL, target.position(), ribbon, 0.0, 0, 0, false));
            }
            case WEDGE -> planned.add(new Move(Act.WEDGE, shard.wedgeAt(piece, SLAM_R), List.of(), 0.0, piece, 0, false));
            case CRATER -> planned.add(new Move(Act.CRATER, shard.on(aim) ? aim : shard.rim(aim), List.of(), 0.0, 0,
                    marks.lit(true, players), false));
            default -> {
                return false;
            }
        }
        // The way out: every pending mark and every mark this would draw, against each player's walk.
        List<SafeCell.Hazard> hazards = marks.hazards();
        for (Move m : planned) {
            switch (m.act) {
                case DIVE -> hazards.add(marks.hazard(Kind.DIVE, m.target, 0.0, 0, 0));
                case TAIL -> hazards.add(marks.hazard(Kind.TAIL, m.target, m.heading, 0, m.lit));
                case SHARD -> m.points.forEach(p -> hazards.add(marks.hazard(Kind.SHARD, p, 0.0, 0, 0)));
                case TRAIL -> m.points.forEach(p -> hazards.add(marks.hazard(Kind.TRAIL, p, 0.0, 0, 0)));
                case WEDGE -> hazards.add(marks.hazard(Kind.WEDGE, m.target, 0.0, m.piece, 0));
                case CRATER -> hazards.add(marks.hazard(Kind.CRATER, m.target, 0.0, 0, m.lit));
                default -> {
                }
            }
        }
        SafeCell.Ground ground = (x, z) -> shard.on(new Vec3(x, 0.0, z));
        for (Player p : players) {
            int ticks = Math.min(lag(), marks.soonest(p.getX(), p.getZ(), lag()));
            if (!SafeCell.reachable(p.getX(), p.getZ(), Math.max(ticks, 10), hazards, ground)) return false;
        }
        moves.addAll(planned);
        rest = stage >= 2 ? (solo ? 60 : 40) : (solo ? 100 : 80);
        if (act == Act.CRATER) nextCrater = tick + CRATER_EVERY;
        return true;
    }

    /** A smooth curve from the ghost toward {@code target}, bending one way, inside the leash; null if neither bend fits. */
    private @Nullable List<Vec3> ribbon(Vec3 target) {
        Vec3 well = star.shard().well();
        double base = Math.atan2(target.z - ghostAt.z, target.x - ghostAt.x);
        int first = star.getRandom().nextBoolean() ? 1 : -1;
        for (int sign : new int[]{first, -first}) {
            double heading = base;
            Vec3 at = new Vec3(ghostAt.x, target.y + FallMarks.TRAIL_UP, ghostAt.z);
            List<Vec3> points = new ArrayList<>();
            for (int i = 0; i < TRAIL_TICKS; i++) {
                heading += sign * Math.toRadians(TRAIL_BEND);
                at = at.add(Math.cos(heading) * TRAIL_SPEED, 0.0, Math.sin(heading) * TRAIL_SPEED);
                if (FallMarks.flat(at, well) > EchoArena.LEASH) break;
                points.add(at);
            }
            if (points.size() == TRAIL_TICKS) return points;
        }
        return null;
    }

    private void drift(Vec3 to) {
        Vec3 d = EchoArena.leashed(star.shard().well(), to).subtract(ghostAt);
        double len = d.length();
        if (len > 1.0E-3) {
            ghostAt = ghostAt.add(d.scale(Math.min(DRIFT, len) / len));
            if (d.x * d.x + d.z * d.z > 1.0E-4) ghostYaw = yaw(d.x, d.z);
        }
    }

    private static float yaw(double dx, double dz) {
        return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /** Climb over the target, then drop onto where it stood: a ring that fills for the lag. The last of a chain lies. */
    private boolean dive(ServerLevel level, Move m) {
        int climb = star.shard().stage() >= 2 ? CLIMB / 2 : CLIMB;
        Vec3 over = m.target.add(0.0, CLIMB_UP, 0.0);
        if (m.t == 1) clip = "dive_rise";
        if (m.t <= climb) {
            ghostAt = m.start.lerp(over, (double) m.t / climb);
        } else if (m.t <= climb + DROP) {
            if (m.t == climb + 1) clip = "dive";
            ghostAt = over.lerp(m.target, (double) (m.t - climb) / DROP);
        }
        if (m.t == climb + DROP) {
            marks.add(Kind.DIVE, m.target, 0.0, 0, marks.strike(), 0, new HashSet<>());
            BossSound.play(level, m.target, "boss.remembered_fall.whistle_ghost", 0.8F, 1.6F);
        }
        return m.t >= climb + DROP + (m.lie ? LIE : 0);
    }

    /** It comes down to its target's height as it coils, then spins: the arc, with its dark wedge behind. */
    private boolean tail(Move m) {
        if (m.t == 1) {
            clip = "tail_coil";
            ghostYaw = (float) Math.toDegrees(m.heading) - 90.0F;
        }
        if (m.t <= COIL) ghostAt = m.start.lerp(m.target, (double) m.t / COIL);
        if (m.t == COIL) {
            clip = "tail_spin";
            marks.add(Kind.TAIL, m.target, m.heading, 0, marks.strike(), m.lit, new HashSet<>());
        }
        return m.t >= COIL + SPIN;
    }

    private boolean shards(Move m) {
        if (m.t == 1) clip = "shell_open";
        if (m.t == OPEN) {
            int strike = marks.strike();
            for (Vec3 at : m.points) marks.add(Kind.SHARD, at, 0.0, 0, strike, 0, new HashSet<>());
        }
        return m.t >= OPEN + 10;
    }

    /** It flies the ribbon; each step leaves the star's path, and the burn behind the star. */
    private boolean trail(ServerLevel level, Move m) {
        if (m.t == 1) {
            clip = "trail";
            m.strike = marks.strike();
            BossSound.play(level, ghostAt, "boss.remembered_fall.trail", 0.8F, 1.5F);
        }
        Vec3 at = m.points.get(Math.min(m.t, m.points.size()) - 1);
        double ease = Math.min(1.0, m.t / 8.0); // it comes down onto the ribbon over its first steps
        Vec3 next = new Vec3(at.x, Mth.lerp(ease, m.start.y, at.y), at.z);
        if (FallMarks.flat(next, ghostAt) > 1.0E-3) ghostYaw = yaw(next.x - ghostAt.x, next.z - ghostAt.z);
        ghostAt = next;
        marks.add(Kind.TRAIL, at, 0.0, 0, m.strike, 0, marks.trailStruck(m.strike));
        return m.t >= m.points.size();
    }

    /** It flies to a wedge's outer edge, rides it as it turns, and slams it. */
    private boolean wedge(Move m) {
        Vec3 edge = star.shard().wedgeAt(m.piece, SLAM_R);
        if (m.t <= SLAM_FLY) {
            ghostAt = m.start.lerp(edge, (double) m.t / SLAM_FLY);
            return false;
        }
        ghostAt = edge;
        if (m.t == SLAM_FLY + 1) clip = "wedge_slam";
        if (m.t == SLAM_FLY + SLAM_TELL) marks.add(Kind.WEDGE, edge, 0.0, m.piece, marks.strike(), 0, new HashSet<>());
        return m.t >= SLAM_FLY + SLAM_TELL + SLAM;
    }

    /** The great fall come back small: it climbs 16, tumbles onto one piece, and lies in its crater. */
    private boolean crater(ServerLevel level, Move m) {
        Vec3 over = m.target.add(0.0, CRATER_UP, 0.0);
        if (m.t == 1) {
            clip = "crater_dive";
            BossSound.play(level, m.target, "boss.remembered_fall.crater", 1.0F, 1.5F);
        }
        if (m.t <= CRATER_CLIMB) {
            ghostAt = m.start.lerp(over, (double) m.t / CRATER_CLIMB);
        } else if (m.t <= CRATER_CLIMB + CRATER_DROP) {
            double f = (double) (m.t - CRATER_CLIMB) / CRATER_DROP;
            ghostAt = over.lerp(m.target, f * f);
        }
        if (m.t == CRATER_CLIMB + CRATER_DROP) marks.add(Kind.CRATER, m.target, 0.0, 0, marks.strike(), m.lit, new HashSet<>());
        return m.t >= CRATER_CLIMB + CRATER_DROP + CRATER_LIE;
    }

    /** The Fall Remembered: the whole fall, watched, and then the lag to remember it in. */
    private boolean greatFall(ServerLevel level, Move m) {
        Vec3 well = m.target, top = well.add(0.0, GREAT_UP, 0.0);
        if (m.t == 1) {
            clip = "fall_climb";
            sceneUntil = tick + GREAT_CLIMB + GREAT_DROP + lag() + 10;
        }
        if (m.t <= GREAT_CLIMB) {
            ghostAt = m.start.lerp(top, (double) m.t / GREAT_CLIMB);
        } else if (m.t <= GREAT_CLIMB + GREAT_DROP) {
            if (m.t == GREAT_CLIMB + 1) {
                clip = "fall";
                BossSound.play(level, well, "boss.remembered_fall.great_fall", 6.0F, 1.0F);
            }
            double f = (double) (m.t - GREAT_CLIMB) / GREAT_DROP;
            ghostAt = top.lerp(well, f * f);
            level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), ghostAt.x, ghostAt.y + 2.0, ghostAt.z, 8, 1.5, 1.5, 1.5, 0.02);
        }
        if (m.t == GREAT_CLIMB + GREAT_DROP) marks.add(Kind.GREAT, well, 0.0, 0, marks.strike(), 0, new HashSet<>());
        return m.t >= GREAT_CLIMB + GREAT_DROP + lag() + 20; // it lies in its crater until the star has landed in it
    }

    /** The star has landed the great fall: the shard breaks along its fissures into seven pieces. */
    void broke(ServerLevel level) {
        star.shard().setStage(level, 2);
        rest = FIRST;
    }

    /** The Last Night: both climb out of reach and hang; the far bells, the faster wedges; then the first Crater Echo. */
    private boolean lastNight(ServerLevel level, Move m) {
        if (m.t == 1) {
            second = Resonance.dissonant(level.getServer());
            if (second && ghost != null) ghost.look(1);
            clip = "fall_climb";
            sceneUntil = tick + NIGHT_HANG + (lag() - LAG) + lag() + CRATER_CLIMB;
        }
        if (m.t <= NIGHT_CLIMB) ghostAt = m.start.lerp(m.start.add(0.0, NIGHT_UP, 0.0), (double) m.t / NIGHT_CLIMB);
        if (m.t == NIGHT_BELLS) {
            BossSound.play(level, star.shard().well(), "boss.remembered_fall.great_fall", 6.0F, 0.7F);
            star.shard().setStage(level, 3);
        }
        if (m.t < NIGHT_HANG + (lag() - LAG)) return false;
        nextCrater = 0; // its first act on coming down
        rest = 0;
        return true;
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

    /** Nobody is in the fight: what was planned and drawn is dropped, and the ghost waits over the well. */
    void standDown() {
        frames.clear();
        moves.clear();
        marks.clear();
        ghostAt = star.shard().well();
        sceneUntil = 0;
        rest = FIRST;
    }

    /** The ghosts gone with the star (death, a reset, an unload). */
    void clear() {
        if (ghost != null) ghost.discard();
        if (memory != null) memory.discard();
        ghost = null;
        memory = null;
        frames.clear();
        marks.clear();
        moves.clear();
    }
}
