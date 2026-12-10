package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackEngineEntity.Stance;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackRig.Act;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Gyre, Dissonant's "Thrown gear" (docs/bosses/05-mossback-engine.md § Resonance modes): the heart overspins, the
 * Engine curls against the wall and spins in place, drill out, throwing sparks ({@code gyre_spin}, {@link #SPIN} ticks)
 * while a ring of dust marks its track at radius {@link #RADIUS}. Then it digs in and tunnels {@link #LAPS} laps of the
 * arena along that ring, untouchable under the floor, setting the vines over its track alight, and erupts where it
 * started. Inside radius 12 (the piers' ring and the plinth) or on a pier top is safe.
 * <p>A player in the track as it passes takes the burrow's blow (40%) and is thrown inward, once a lap.
 */
final class MossbackGyre {
    static final int SPIN = 30, LAPS = 3, EVERY = 400, FIRST = 80;
    static final double RADIUS = 15.0, HALF_WIDTH = MossbackBurrow.HALF_WIDTH, SPEED = 1.5;

    private enum Step { NONE, SPIN, TUNNEL }

    private final MossbackEngineEntity engine;
    private Step step = Step.NONE;
    private int ticks, gyreIn = FIRST;
    private double start, angle, travelled;
    private int lap;
    private final Set<UUID> hit = new HashSet<>();

    MossbackGyre(MossbackEngineEntity engine) {
        this.engine = engine;
    }

    boolean running() {
        return step != Step.NONE;
    }

    /** True while it tunnels its laps: nothing reaches it. */
    boolean buried() {
        return step == Step.TUNNEL;
    }

    @Nullable Stance stance() {
        return switch (step) {
            case SPIN -> Stance.GYRE;
            case TUNNEL -> Stance.TUNNELLING;
            case NONE -> null;
        };
    }

    /** One tick of its clock while the Engine starts attacks (phase 3 only); true when it began a gyre. */
    boolean due(ServerLevel level) {
        if (--gyreIn > 0) return false;
        if (!engine.director().admit(null, level.getGameTime(), SPIN)) return false;
        start(level);
        return true;
    }

    /** Curls at the wall on its side of the arena and spins: the ring of dust is its tell. */
    void start(ServerLevel level) {
        gyreIn = EVERY;
        Vec3 c = engine.centre(), off = engine.position().subtract(c);
        start = off.x * off.x + off.z * off.z < 1.0E-4 ? 0.0 : Math.atan2(off.z, off.x);
        angle = start;
        Vec3 at = onRing(start);
        engine.getNavigation().stop();
        engine.setPos(at.x, c.y, at.z);
        engine.face(c);
        step = Step.SPIN;
        ticks = SPIN;
        MossbackRig.sound(level, at, "gyre_spin", 3.0F, 0.8F);
    }

    void tick(ServerLevel level) {
        if (step == Step.NONE) return;
        ticks--;
        if (step == Step.SPIN) {
            if (ticks % 2 == 0) ring().draw(level, 1.0 - ticks / (double) SPIN);
            Vec3 at = engine.position();
            level.sendParticles(MossbackRig.fx(MossbackRig.P_SPARK), at.x, at.y + 1.8, at.z, 6, 1.2, 0.6, 1.2, 0.25);
            if (ticks % 8 == 0) MossbackRig.sound(level, at, "gyre_spin", 2.0F, 0.8F + 0.4F * (1.0F - ticks / (float) SPIN));
            if (ticks <= 0) dig(level);
            return;
        }
        tunnel(level);
    }

    private void dig(ServerLevel level) {
        step = Step.TUNNEL;
        travelled = 0.0;
        lap = 0;
        hit.clear();
        engine.setNoGravity(true);
        engine.noPhysics = true;
        MossbackRig.sound(level, engine.position(), "dig", 2.0F, 1.1F);
    }

    private void tunnel(ServerLevel level) {
        Vec3 before = onRing(angle);
        travelled += SPEED;
        angle = start + travelled / RADIUS;
        Vec3 at = onRing(angle);
        engine.setPos(at.x, engine.centre().y, at.z);
        engine.face(at.add(at.subtract(before)));
        engine.vines().burn(level, before, at, HALF_WIDTH);
        level.sendParticles(MossbackRig.fx(MossbackRig.P_HEAVE), at.x, at.y + 0.2, at.z, 6, 1.0, 0.1, 1.0, 0.05);
        level.sendParticles(MossbackRig.fx(MossbackRig.P_STEAM), at.x, at.y + 1.2, at.z, 2, 0.3, 0.2, 0.3, 0.02);
        if (engine.tickCount % 4 == 0) MossbackRig.sound(level, at, "tunnel", 1.5F, 0.8F);
        int nowLap = (int) (travelled / (2.0 * Math.PI * RADIUS));
        if (nowLap != lap) {
            lap = nowLap;
            hit.clear();
        }
        strike(at);
        if (travelled >= LAPS * 2.0 * Math.PI * RADIUS) surface(level);
    }

    /** Anyone in the track by its whistles: the burrow's blow, thrown in toward the plinth. */
    private void strike(Vec3 at) {
        Vec3 c = engine.centre();
        for (Player p : engine.players(MossbackEngineEntity.PRESENT)) {
            Vec3 off = p.position().subtract(at);
            double r = Math.hypot(p.getX() - c.x, p.getZ() - c.z);
            if (hit.contains(p.getUUID()) || Math.abs(r - RADIUS) > HALF_WIDTH || off.x * off.x + off.z * off.z > 2.25 * 2.25
                    || Math.abs(off.y) > 2.0) continue;
            if (engine.strike(p, "mossback_engine_burrow", MossbackBurrow.HIT, c.subtract(p.position()), MossbackBurrow.THROW)) hit.add(p.getUUID());
        }
    }

    /** It comes up where it started, dazed for a moment. */
    private void surface(ServerLevel level) {
        step = Step.NONE;
        engine.setNoGravity(false);
        engine.noPhysics = false;
        Vec3 at = onRing(start);
        engine.setPos(at.x, engine.centre().y, at.z);
        engine.face(engine.centre());
        level.sendParticles(MossbackRig.fx(MossbackRig.P_CLOD), at.x, at.y + 0.5, at.z, 30, 1.5, 0.5, 1.5, 0.2);
        BossImpact.shake(level, at, 24.0, 0.6F, 12);
        MossbackRig.sound(level, at, "erupt", 3.0F, 0.9F);
        engine.act(Act.ERUPT);
        engine.reel(MossbackBurrow.DAZE);
    }

    /** Stops a gyre (a reset, a death): it comes up where it is. */
    void stop() {
        if (step == Step.NONE) return;
        step = Step.NONE;
        engine.setNoGravity(false);
        engine.noPhysics = false;
    }

    private GroundArc ring() {
        return new GroundArc(engine.centre(), 0.0F, RADIUS - HALF_WIDTH, RADIUS + HALF_WIDTH, 180.0, MossbackRig.MOSS_DUST);
    }

    private Vec3 onRing(double a) {
        Vec3 c = engine.centre();
        return new Vec3(c.x + Math.cos(a) * RADIUS, c.y, c.z + Math.sin(a) * RADIUS);
    }
}
