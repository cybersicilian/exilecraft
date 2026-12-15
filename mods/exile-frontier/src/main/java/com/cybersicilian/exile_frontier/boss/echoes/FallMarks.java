package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The marks the Remembered Fall's ghost leaves (docs/bosses/21-echoes.md § The Remembered Fall; #3111): every strike it
 * makes is drawn in gold where it will land and fills from the edge inward until the star lands it, {@link FallFight#LAG}
 * ticks later. A full mark is landing now.
 * <ul>
 *   <li>Starfall Dive: a ring of radius 4 (a sphere round an airborne target); 35%, knockback 3.</li>
 *   <li>Tail Sweep: radius 8, 0 to 3 up, with a dark 90° wedge behind it; 25%.</li>
 *   <li>Shell Shards: circles of radius 1.5; 15%, two at most on one player.</li>
 *   <li>Burning Trail: the ribbon, 3 wide; 30% from the star's body, then 5% every 10 ticks for 40 in the burn.</li>
 *   <li>Wedge Slam: one wedge of the broken shard; 20% to those on it, and it tilts.</li>
 *   <li>Crater Echo: lit rings at radius 0-3 and 6-9; 40%.</li>
 *   <li>The Fall Remembered: lit rings at 0-5, 9-13 and 17-21 and six fissures 2 wide; 50%, and the shard breaks.</li>
 * </ul>
 * Dissonant's Second Memory lands every mark twice: at half strength when the first ghost reaches it, and in full when
 * the star does. Hollow remembers the safe band each player waited in at the last two banded strikes (a Crater Echo's
 * unlit bands; a Tail Sweep's wedge, beyond it, or above it): twice the same, and the next strike of that kind is drawn
 * with that band lit too.
 */
final class FallMarks {
    enum Kind { DIVE, TAIL, SHARD, TRAIL, BURN, WEDGE, CRATER, GREAT }

    static final double DIVE_R = 4.0, TAIL_R = 8.0, TAIL_WIDE = 11.0, TAIL_SAFE = 45.0, TAIL_UP = 3.0, TAIL_HIGH = 6.0,
            SHARD_R = 1.5, BODY_R = 1.5, TRAIL_UP = 1.5, GROUND_UP = 3.0;
    static final double[] CRATER = {0.0, 3.0, 6.0, 9.0}, CRATER_WIDE = {9.0, 12.0}, GREAT = {0.0, 5.0, 9.0, 13.0, 17.0, 21.0};
    static final int BURN_TICKS = 40, BURN_EVERY = 10;
    static final float DIVE = 0.35F, TAIL = 0.25F, SHARD = 0.15F, TRAIL = 0.30F, BURN = 0.05F, WEDGE = 0.20F,
            CRATER_HIT = 0.40F, GREAT_HIT = 0.50F;
    /** Hollow's extra bands: a crater's inner unlit band, its outer one; a tail's wedge, beyond it, above it. */
    static final int LIT_INNER = 1, LIT_OUTER = 2, LIT_ABOVE = 4;

    /** One mark: what lands, where, its heading or piece, when it was drawn and when the star lands it. */
    static final class Mark {
        final Kind kind;
        final Vec3 at;
        final double heading;
        final int piece, drawn, lands, strike, lit;
        /** When the first ghost lands it at half strength (Dissonant), or -1. */
        final int half;
        final Set<UUID> struck, struckHalf = new HashSet<>();
        boolean halved;

        Mark(Kind kind, Vec3 at, double heading, int piece, int drawn, int lands, int half, int strike, int lit, Set<UUID> struck) {
            this.kind = kind;
            this.at = at;
            this.heading = heading;
            this.piece = piece;
            this.drawn = drawn;
            this.lands = lands;
            this.half = half;
            this.strike = strike;
            this.lit = lit;
            this.struck = struck;
        }
    }

    private final EchoEntity star;
    private final FallFight fight;
    private final List<Mark> marks = new ArrayList<>();
    private final Map<UUID, Integer> shardHits = new HashMap<>();
    /** Hollow: the band each player waited in at the last two craters, and the last two tail sweeps (-1 none). */
    private final Map<UUID, int[]> craterBands = new HashMap<>(), tailBands = new HashMap<>();
    private int strikes;

    FallMarks(EchoEntity star, FallFight fight) {
        this.star = star;
        this.fight = fight;
    }

    /** A new strike's number: the marks of one strike (a trail's steps, a volley's circles) share it. */
    int strike() {
        shardHits.clear();
        return ++strikes;
    }

    Mark add(Kind kind, Vec3 at, double heading, int piece, int strike, int lit, Set<UUID> struck) {
        int now = fight.clock();
        Mark m = new Mark(kind, at, heading, piece, now, now + fight.lag(), fight.second() ? now + FallFight.LAG : -1, strike, lit, struck);
        marks.add(m);
        return m;
    }

    /** The struck set the trail of strike {@code strike} shares, so its body hits each player once. */
    Set<UUID> trailStruck(int strike) {
        for (int i = marks.size() - 1; i >= 0; i--) {
            Mark m = marks.get(i);
            if (m.kind == Kind.TRAIL && m.strike == strike) return m.struck;
        }
        return new HashSet<>();
    }

    /** How many strikes are drawn and not yet landed (a burning ribbon is not one). */
    int pending() {
        Set<Integer> open = new HashSet<>();
        for (Mark m : marks) if (m.kind != Kind.BURN) open.add(m.strike);
        return open.size();
    }

    /** Whether a Crater Echo or the great fall is filling on the Fall's piece {@code piece}. */
    boolean craterOn(int piece) {
        for (Mark m : marks) if ((m.kind == Kind.CRATER || m.kind == Kind.GREAT) && star.shard().piece(m.at) == piece) return true;
        return false;
    }

    /** Every pending mark as ground a player must be clear of. */
    List<SafeCell.Hazard> hazards() {
        List<SafeCell.Hazard> out = new ArrayList<>();
        for (Mark m : marks) out.add(hazard(m.kind, m.at, m.heading, m.piece, m.lit));
        return out;
    }

    /** The ticks until the soonest pending mark over {@code x z} lands, or {@code none}. */
    int soonest(double x, double z, int none) {
        int best = none;
        for (Mark m : marks) {
            if (m.kind == Kind.BURN || !hazard(m.kind, m.at, m.heading, m.piece, m.lit).covers(x, z)) continue;
            best = Math.min(best, Math.max(0, m.lands - fight.clock()));
        }
        return best;
    }

    /** The ground a strike of {@code kind} covers, seen from above. */
    SafeCell.Hazard hazard(Kind kind, Vec3 at, double heading, int piece, int lit) {
        return switch (kind) {
            case DIVE -> SafeCell.disc(at.x, at.z, DIVE_R);
            case TAIL -> SafeCell.sweep(at.x, at.z, (lit & LIT_OUTER) != 0 ? TAIL_WIDE : TAIL_R, heading + Math.PI,
                    (lit & LIT_INNER) != 0 ? 0.0 : TAIL_SAFE);
            case SHARD -> SafeCell.disc(at.x, at.z, SHARD_R);
            case TRAIL, BURN -> SafeCell.disc(at.x, at.z, BODY_R);
            case WEDGE -> (x, z) -> star.shard().piece(new Vec3(x, at.y, z)) == piece;
            case CRATER -> (x, z) -> craterLit(Math.hypot(x - at.x, z - at.z), lit);
            case GREAT -> (x, z) -> greatLit(x - at.x, z - at.z);
        };
    }

    /** Whether a Crater Echo lights the ground {@code d} from its landing: 0-3 and 6-9, and Hollow's extra band. */
    static boolean craterLit(double d, int lit) {
        if (d <= CRATER[1] || (d >= CRATER[2] && d <= CRATER[3])) return true;
        if ((lit & LIT_INNER) != 0 && d <= CRATER[2]) return true;
        return (lit & LIT_OUTER) != 0 && d >= CRATER_WIDE[0] && d <= CRATER_WIDE[1];
    }

    /** Whether the great fall lights {@code x z} from the well: rings at 0-5, 9-13 and 17-21 and six fissures 2 wide. */
    static boolean greatLit(double x, double z) {
        double d = Math.hypot(x, z);
        if (d <= GREAT[1] || (d >= GREAT[2] && d <= GREAT[3]) || (d >= GREAT[4] && d <= GREAT[5])) return true;
        if (d > EchoShard.FALL_R + 0.5) return false;
        double off = Mth.positiveModulo(Math.toDegrees(Math.atan2(z, x)), 60.0);
        return d * Math.sin(Math.toRadians(Math.min(off, 60.0 - off))) <= 1.0;
    }

    // ---- Hollow's band record ----

    /** The band {@code p} must not wait in again: lit on the next strike of this kind, and their record starts over. */
    int lit(boolean crater, List<Player> players) {
        if (!Resonance.hollow(star.level().getServer())) return 0;
        Map<UUID, int[]> bands = crater ? craterBands : tailBands;
        for (Player p : players) {
            int[] last = bands.get(p.getUUID());
            if (last == null || last[0] < 0 || last[0] != last[1]) continue;
            bands.remove(p.getUUID());
            return 1 << last[0];
        }
        return 0;
    }

    private static void record(Map<UUID, int[]> bands, Player p, int band) {
        int[] last = bands.computeIfAbsent(p.getUUID(), id -> new int[]{-1, -1});
        last[1] = last[0];
        last[0] = band;
    }

    // ---- landing ----

    void tick(ServerLevel level, List<Player> players) {
        int now = fight.clock();
        Player held = star.finisher().held();
        for (int k = marks.size() - 1; k >= 0; k--) {
            Mark m = marks.get(k);
            if (m.kind == Kind.BURN) {
                burn(level, m, now, players);
                if (now >= m.lands) marks.remove(k);
                continue;
            }
            if (m.half >= 0 && !m.halved && now >= m.half) {
                m.halved = true;
                land(level, m, players, held, 0.5F, m.struckHalf);
            }
            if (now < m.lands) {
                if ((now - m.drawn) % 4 == 0) draw(level, m, now);
                int left = (m.half >= 0 && !m.halved ? m.half : m.lands) - now;
                if (m.kind != Kind.TRAIL && (left == 50 || left == 35 || left == 22 || left == 12 || left == 6 || left == 2)) {
                    BossSound.play(level, m.at, "boss.remembered_fall.mark_fill", 0.8F, 2.0F - left / 50.0F);
                }
                continue;
            }
            boolean hit = land(level, m, players, held, 1.0F, m.struck);
            if (m.kind == Kind.TRAIL) {
                marks.set(k, new Mark(Kind.BURN, m.at, 0.0, 0, now, now + BURN_TICKS, -1, m.strike, 0, new HashSet<>()));
            } else {
                marks.remove(k);
                // Foreseen's way out is the Fall's verb: a strike (not a shard) that lands on nobody lets its held player go.
                if (!hit && held != null && m.kind != Kind.SHARD) star.finisher().free();
            }
        }
    }

    /** Lands {@code m} at {@code scale} of its strength; true if it struck anyone. */
    private boolean land(ServerLevel level, Mark m, List<Player> players, Player held, float scale, Set<UUID> struck) {
        boolean any = false;
        boolean full = scale >= 1.0F;
        switch (m.kind) {
            case DIVE -> {
                BossSound.play(level, m.at, "boss.remembered_fall.impact", full ? 3.0F : 1.5F, full ? 0.8F : 1.2F);
                level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), m.at.x, m.at.y + 0.5, m.at.z, full ? 60 : 25, 2.0, 0.5, 2.0, 0.2);
                if (full) BossImpact.shake(level, m.at, 16.0, 0.4F, 10);
                for (Player p : players) {
                    if (p == held || p.position().distanceTo(m.at) > DIVE_R || !star.strike(p, "remembered_fall_dive", DIVE * scale)) continue;
                    Vec3 away = p.position().subtract(m.at);
                    p.knockback(3.0 * 0.4, -away.x, -away.z); // about 3 blocks
                    p.hurtMarked = true;
                    any = true;
                }
            }
            case TAIL -> {
                BossSound.play(level, m.at, "boss.remembered_fall.sweep", full ? 2.5F : 1.2F, 1.0F);
                double r = (m.lit & LIT_OUTER) != 0 ? TAIL_WIDE : TAIL_R, high = (m.lit & LIT_ABOVE) != 0 ? TAIL_HIGH : TAIL_UP;
                SafeCell.Hazard arc = hazard(Kind.TAIL, m.at, m.heading, 0, m.lit);
                for (Player p : players) {
                    double up = p.getY() - m.at.y, d = Math.hypot(p.getX() - m.at.x, p.getZ() - m.at.z);
                    if (full) record(tailBands, p, up > TAIL_UP ? 2 : d > TAIL_R ? 1 : arc.covers(p.getX(), p.getZ()) ? -1 : 0);
                    if (p == held || d > r || up > high || up < -1.5 || !arc.covers(p.getX(), p.getZ())) continue;
                    any |= star.strike(p, "remembered_fall_tail", TAIL * scale);
                }
            }
            case SHARD -> {
                level.sendParticles(EchoesRig.fx(EchoesRig.P_SHARD), m.at.x, m.at.y + 0.3, m.at.z, 12, 0.8, 0.3, 0.8, 0.1);
                for (Player p : players) {
                    if (p == held || flat(p.position(), m.at) > SHARD_R || Math.abs(p.getY() - m.at.y) > GROUND_UP) continue;
                    int n = shardHits.getOrDefault(p.getUUID(), 0);
                    if (n < 2 && star.strike(p, "remembered_fall_shard", SHARD * scale)) {
                        shardHits.put(p.getUUID(), n + 1);
                        any = true;
                    }
                }
            }
            case TRAIL -> {
                for (Player p : players) {
                    if (p != held && p.position().add(0.0, 1.0, 0.0).distanceTo(m.at) <= BODY_R + 0.5 && struck.add(p.getUUID())) {
                        any |= star.strike(p, "remembered_fall_trail", TRAIL * scale);
                    }
                }
            }
            case WEDGE -> {
                BossSound.play(level, m.at, "boss.remembered_fall.impact", full ? 3.0F : 1.5F, 0.6F);
                for (Player p : players) {
                    if (p == held || star.shard().piece(p.position()) != m.piece || Math.abs(p.getY() - m.at.y) > GROUND_UP) continue;
                    any |= star.strike(p, "remembered_fall_wedge", WEDGE * scale);
                }
                if (full) {
                    star.shard().tilt(m.piece);
                    BossImpact.shake(level, m.at, 24.0, 0.5F, 14);
                }
            }
            case CRATER, GREAT -> {
                boolean great = m.kind == Kind.GREAT;
                BossSound.play(level, m.at, "boss.remembered_fall.impact", full ? 4.0F : 2.0F, great ? 0.4F : 0.6F);
                level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), m.at.x, m.at.y + 0.5, m.at.z, great ? 200 : 90,
                        great ? 8.0 : 3.5, 0.6, great ? 8.0 : 3.5, 0.25);
                SafeCell.Hazard lit = hazard(m.kind, m.at, 0.0, 0, m.lit);
                for (Player p : players) {
                    double d = flat(p.position(), m.at);
                    if (full && !great) record(craterBands, p, d > CRATER[1] && d < CRATER[2] ? 0 : d > CRATER[3] ? 1 : -1);
                    if (p == held || Math.abs(p.getY() - m.at.y) > GROUND_UP || !lit.covers(p.getX(), p.getZ())) continue;
                    any |= star.strike(p, great ? "remembered_fall_great_fall" : "remembered_fall_crater", (great ? GREAT_HIT : CRATER_HIT) * scale);
                }
                if (full) BossImpact.shake(level, m.at, great ? 48.0 : 24.0, great ? 0.9F : 0.6F, great ? 30 : 16);
                if (full && great) fight.broke(level);
            }
            default -> {
            }
        }
        return any;
    }

    /** The ribbon burning behind the star. */
    private void burn(ServerLevel level, Mark m, int now, List<Player> players) {
        double y = m.at.y - TRAIL_UP;
        if ((now - m.drawn) % 3 == 0) level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), m.at.x, y + 0.2, m.at.z, 1, 0.6, 0.1, 0.6, 0.0);
        if ((now - m.drawn) % BURN_EVERY != 0) return;
        for (Player p : players) {
            if (flat(p.position(), m.at) <= BODY_R && Math.abs(p.getY() - y) <= 2.0) star.strike(p, "remembered_fall_burn", BURN);
        }
    }

    // ---- drawing ----

    /** The gold outline, filling from the edge in as it nears its next landing. */
    private void draw(ServerLevel level, Mark m, int now) {
        int next = m.half >= 0 && !m.halved ? m.half : m.lands, from = m.halved ? m.half : m.drawn;
        double fill = Mth.clamp((double) (now - from) / Math.max(1, next - from), 0.0, 1.0);
        ParticleOptions gold = EchoesRig.fx(EchoesRig.P_MOTE);
        switch (m.kind) {
            case DIVE -> {
                ring(level, gold, m.at, DIVE_R, 0.0, 0.0);
                ring(level, gold, m.at, Math.max(0.3, DIVE_R * (1.0 - fill)), 0.0, 0.0);
            }
            case SHARD -> ring(level, gold, m.at, Math.max(0.3, SHARD_R * (1.0 - fill * 0.8)), 0.0, 0.0);
            case TAIL -> {
                double r = (m.lit & LIT_OUTER) != 0 ? TAIL_WIDE : TAIL_R, safe = (m.lit & LIT_INNER) != 0 ? 0.0 : TAIL_SAFE;
                ring(level, gold, m.at, r, m.heading + Math.PI, safe);
                ring(level, gold, m.at, Math.max(0.5, r * (1.0 - fill)), m.heading + Math.PI, safe);
                if ((m.lit & LIT_ABOVE) != 0) ring(level, gold, m.at.add(0.0, TAIL_HIGH, 0.0), r * 0.6, m.heading + Math.PI, safe);
            }
            case TRAIL -> level.sendParticles(gold, m.at.x, m.at.y - TRAIL_UP + 0.1, m.at.z, 2, 0.7, 0.0, 0.7, 0.0);
            case WEDGE -> {
                EchoShard shard = star.shard();
                double a0 = Math.toRadians(shard.turn() + (m.piece - 1) * 60.0), a1 = a0 + Math.toRadians(60.0);
                Vec3 w = shard.well();
                double inner = EchoShard.DISC_R + EchoShard.FISSURE, edge = inner + (EchoShard.FALL_R - inner) * (1.0 - fill);
                for (double r = inner; r <= EchoShard.FALL_R; r += 1.5) {
                    for (double a : new double[]{a0 + 1.6 / r, a1 - 1.6 / r}) {
                        level.sendParticles(gold, w.x + Math.cos(a) * r, w.y + 0.1, w.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
                    }
                }
                for (double a = a0 + 0.06; a < a1; a += 0.06) {
                    for (double r : new double[]{EchoShard.FALL_R, edge}) {
                        level.sendParticles(gold, w.x + Math.cos(a) * r, w.y + 0.1, w.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
                    }
                }
            }
            case CRATER -> {
                ring(level, gold, m.at, CRATER[1], 0.0, 0.0);
                ring(level, gold, m.at, CRATER[2], 0.0, 0.0);
                ring(level, gold, m.at, CRATER[3], 0.0, 0.0);
                ring(level, gold, m.at, Math.max(0.3, CRATER[1] * (1.0 - fill)), 0.0, 0.0);
                ring(level, gold, m.at, CRATER[3] - (CRATER[3] - CRATER[2]) * fill, 0.0, 0.0);
                if ((m.lit & LIT_INNER) != 0) ring(level, gold, m.at, CRATER[2] - (CRATER[2] - CRATER[1]) * fill, 0.0, 0.0);
                if ((m.lit & LIT_OUTER) != 0) {
                    ring(level, gold, m.at, CRATER_WIDE[1], 0.0, 0.0);
                    ring(level, gold, m.at, CRATER_WIDE[1] - (CRATER_WIDE[1] - CRATER_WIDE[0]) * fill, 0.0, 0.0);
                }
            }
            case GREAT -> {
                for (int i = 1; i < GREAT.length; i++) ring(level, gold, m.at, GREAT[i], 0.0, 0.0);
                for (int i = 0; i < GREAT.length; i += 2) {
                    ring(level, gold, m.at, GREAT[i + 1] - (GREAT[i + 1] - GREAT[i]) * fill, 0.0, 0.0);
                }
                for (int f = 0; f < 6; f++) {
                    double a = Math.toRadians(f * 60.0);
                    for (double r = GREAT[1]; r <= EchoShard.FALL_R * (0.2 + 0.8 * fill); r += 1.5) {
                        level.sendParticles(gold, m.at.x + Math.cos(a) * r, m.at.y + 0.1, m.at.z + Math.sin(a) * r, 2, 0.5, 0.0, 0.5, 0.0);
                    }
                }
            }
            default -> {
            }
        }
    }

    /** A ring of gold round {@code at}, leaving out {@code half} degrees either side of the bearing {@code away}. */
    private static void ring(ServerLevel level, ParticleOptions fx, Vec3 at, double r, double away, double half) {
        int n = Math.max(6, Mth.ceil(r * 5.0));
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2.0 * i / n;
            if (half > 0.0 && Math.abs(Mth.wrapDegrees(Math.toDegrees(a - away))) <= half) continue;
            level.sendParticles(fx, at.x + Math.cos(a) * r, at.y + 0.1, at.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    void clear() {
        marks.clear();
        shardHits.clear();
    }
}
