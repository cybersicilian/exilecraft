package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_frontier.boss.escapement.EscapementEntity.Blow;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What the Escapement lays down while time is stopped, to land all at once at release (docs/bosses/16-escapement.md
 * § Phase 2 and § Phase 3; #3144). It is the lock's own play, so a lock that lays nothing (phase 1) is a plain window.
 * <ul>
 *   <li><b>Set Strikes</b> (phase 2, the Walking Lock): players + 1 of them (2 to 6, § Scaling), one every
 *   {@link #SET_EVERY} ticks from tick {@link #SET_FROM}, each a 3 × 8 strip aimed at where a player stands then, along
 *   the line from the clock to them, outlined in amber. At release each strikes; a player takes one at most (30%).</li>
 *   <li><b>Tooth Rain</b> (phase 3): players + 2 teeth (3 to 8) thrown straight up, one every {@link #RAIN_EVERY}
 *   ticks from tick {@link #RAIN_EVERY}, each hanging over an amber circle of radius 2 at a player's feet. At release
 *   they fall in {@link #RAIN_FALL} ticks (20%).</li>
 * </ul>
 * A strike is never laid where it would land with fewer than {@link #LAST_GAP} ticks of the lock left, so the last is
 * always 30 (Set) or 25 (Rain) ticks before release and the walk out of it is in reach.
 */
final class EscapementSetPieces {
    static final int SET_FROM = 10, SET_EVERY = 15, SET_MIN = 2, SET_MAX = 6, RAIN_EVERY = 5, RAIN_MIN = 3, RAIN_MAX = 8, RAIN_FALL = 8, LAST_GAP = 25;
    static final double SET_HALF = 1.5, SET_LONG = 8.0, RAIN_R = 2.0, RAIN_UP = 8.0;
    static final float SET = 1.0F, RAIN = 0.67F;

    /** One laid piece: a strip (along {@code dir}) or a circle ({@code dir} zero), where. */
    private record Piece(Vec3 at, Vec3 dir) {
        boolean strip() {
            return dir.lengthSqr() > 0.0;
        }
    }

    private final EscapementEntity clock;
    private final List<Piece> laid = new ArrayList<>();
    private int tick, length, kind, falling = -1;
    private final List<Piece> rain = new ArrayList<>();

    EscapementSetPieces(EscapementEntity clock) {
        this.clock = clock;
    }

    /** A lock begins: phase 2 lays Set Strikes, phase 3 Tooth Rain, phase 1 nothing. */
    void begin(int lockTicks, int phase) {
        laid.clear();
        tick = 0;
        length = lockTicks;
        kind = phase;
    }

    /** One tick of the lock. */
    void tick(ServerLevel level) {
        tick++;
        List<Player> players = clock.players(EscapementEntity.LEASH);
        int left = length - tick;
        if (kind == 2 && tick >= SET_FROM && (tick - SET_FROM) % SET_EVERY == 0 && left >= LAST_GAP + 5
                && laid.size() < Mth.clamp(players.size() + 1, SET_MIN, SET_MAX) && !players.isEmpty()) {
            Player p = players.get(laid.size() % players.size());
            Vec3 dir = p.position().subtract(clock.position()).multiply(1.0, 0.0, 1.0);
            dir = dir.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, clock.getYRot()) : dir.normalize();
            laid.add(new Piece(p.position().subtract(dir.scale(SET_LONG / 2.0)), dir));
            clock.act(EscapementRig.Act.PALLET_STRIKE); // the silent arm swing
            EscapementRig.sound(level, p.position(), "set_chime", 2.0F, 1.2F);
        }
        if (kind == 3 && tick % RAIN_EVERY == 0 && left >= LAST_GAP && !players.isEmpty()
                && laid.size() < Mth.clamp(players.size() + 2, RAIN_MIN, RAIN_MAX)) {
            Player p = players.get(laid.size() % players.size());
            laid.add(new Piece(p.position(), Vec3.ZERO));
            EscapementRig.sound(level, p.position(), "set_chime", 2.0F, 1.5F);
        }
        if (tick % 4 == 0) for (Piece piece : laid) draw(level, piece);
    }

    /** The lock lets go: every Set Strike lands now, and the teeth start to fall. */
    void release(ServerLevel level) {
        Set<UUID> struck = new HashSet<>();
        for (Piece piece : laid) {
            if (!piece.strip()) continue;
            Vec3 mid = piece.at().add(piece.dir().scale(SET_LONG / 2.0));
            EscapementRig.sound(level, mid, EscapementRig.S_PALLET_SLAM, 3.0F, 1.1F);
            level.sendParticles(EscapementRig.fx(EscapementRig.P_DUST), mid.x, mid.y + 0.2, mid.z, 30, SET_LONG / 3.0, 0.1, 0.6, 0.1);
            for (Player p : clock.players(EscapementEntity.LEASH + 4.0)) {
                if (EscapementAttacks.inStrip(p.position(), piece.at(), piece.dir(), SET_LONG, SET_HALF) && struck.add(p.getUUID())) {
                    clock.strike(p, Blow.SET, SET, 0.0);
                }
            }
        }
        rain.clear();
        for (Piece piece : laid) if (!piece.strip()) rain.add(piece);
        falling = rain.isEmpty() ? -1 : 0;
        laid.clear();
        kind = 0;
    }

    /** Every tick, locked or not: the teeth falling after a release. */
    void tickFall(ServerLevel level) {
        if (falling < 0) return;
        falling++;
        double y = RAIN_UP * (1.0 - (double) falling / RAIN_FALL);
        for (Piece piece : rain) {
            level.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), piece.at().x, piece.at().y + y, piece.at().z, 2, 0.1, 0.1, 0.1, 0.0);
        }
        if (falling < RAIN_FALL) return;
        Set<UUID> struck = new HashSet<>();
        for (Piece piece : rain) {
            BossImpact.shake(level, piece.at(), 10.0, 0.2F, 6);
            for (Player p : clock.players(EscapementEntity.LEASH + 4.0)) {
                if (Math.hypot(p.getX() - piece.at().x, p.getZ() - piece.at().z) <= RAIN_R
                        && Math.abs(p.getY() - piece.at().y) < 3.0 && struck.add(p.getUUID())) {
                    clock.strike(p, Blow.RAIN, RAIN, 0.0);
                }
            }
        }
        rain.clear();
        falling = -1;
    }

    /** Amber outlines: a strip's rim, or a circle with its tooth hanging over it. */
    private void draw(ServerLevel level, Piece piece) {
        var trace = EscapementRig.fx(EscapementRig.P_TRACE);
        if (piece.strip()) {
            Vec3 side = new Vec3(-piece.dir().z, 0.0, piece.dir().x).scale(SET_HALF);
            for (double d = 0.0; d <= SET_LONG; d += 1.0) {
                for (int s = -1; s <= 1; s += 2) {
                    Vec3 p = piece.at().add(piece.dir().scale(d)).add(side.scale(s));
                    level.sendParticles(trace, p.x, p.y + 0.1, p.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            return;
        }
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2.0 * i / 12;
            level.sendParticles(trace, piece.at().x + Math.cos(a) * RAIN_R, piece.at().y + 0.1,
                    piece.at().z + Math.sin(a) * RAIN_R, 1, 0.0, 0.0, 0.0, 0.0);
        }
        level.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), piece.at().x, piece.at().y + RAIN_UP, piece.at().z,
                1, 0.0, 0.0, 0.0, 0.0);
    }

    void clear() {
        laid.clear();
        rain.clear();
        falling = -1;
        kind = 0;
    }
}
