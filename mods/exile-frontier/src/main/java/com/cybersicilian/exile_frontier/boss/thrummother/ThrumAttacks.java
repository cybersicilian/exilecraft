package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.thrummother.ThrumRig.Act;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Her sequencer (docs/bosses/04-thrummother.md § Attacks, "The sequencer rule"): one telegraphed attack at a time, and
 * no new tell until the last has landed and {@link #GAP} ticks have passed.
 * <ul>
 *   <li><b>Phase one</b> loops dance, charge, dance, then the Thrum if someone has hugged her, else another dance. A
 *   Pipe slots in between attacks every {@link #PIPE_EVERY} ticks while her guards are under the cap.</li>
 *   <li><b>Phase two</b> loops dance, double charge, dance, Fan, then the Thrum if triggered; a Pipe every
 *   {@link #PIPE_EVERY_TWO}.</li>
 * </ul>
 * Under phase two the curtain ({@link ThrumCurtains}) runs at all times: a pipe stalls and reverses it, and the Fan
 * only blows toward the spokes it has just left (#2581). The Fan's wind puts out the chamber's lit smoke pots in its
 * cone, and honeyed wax holds anyone on it against the wind (#2580).
 */
final class ThrumAttacks {
    static final int GAP = 20, PIPE_EVERY = 400, PIPE_EVERY_TWO = 480, PIPE_TICKS = 20;
    static final int THRUM_TELL = 30, THRUM_HUG = 40, THRUM_COOLDOWN = 160;
    static final int FAN_TELL = 40, FAN_BLOW = 60;
    static final double FAN_REACH = 14.0, FAN_PUSH = 0.15, FAN_HALF = 45.0;
    /** How far behind the curtain (spokes) the Fan may aim: 3 first, so a tie keeps the middle. */
    private static final double[] FAN_BACK = {3.0, 2.5, 3.5};
    /** Weights of a charge's damage: the Thrum 15% (18% in phase two). */
    static final float THRUM = 0.5F, THRUM_TWO = 0.6F;

    private enum Move { DANCE, CHARGE, THRUM_OR_DANCE, FAN }

    private static final List<Move> ONE = List.of(Move.DANCE, Move.CHARGE, Move.DANCE, Move.THRUM_OR_DANCE);
    private static final List<Move> TWO = List.of(Move.DANCE, Move.CHARGE, Move.DANCE, Move.FAN, Move.THRUM_OR_DANCE);

    private final ThrummotherEntity queen;
    private final Map<UUID, Integer> hugging = new HashMap<>();
    private int step, rest, sincePipe, sinceThrum = THRUM_COOLDOWN;
    /** The Thrum's or the Fan's clock while one runs (-1 none). */
    private int thrumT = -1, fanT = -1, pipeT = -1;
    private double fanYaw;

    ThrumAttacks(ThrummotherEntity queen) {
        this.queen = queen;
    }

    boolean busy() {
        return thrumT >= 0 || fanT >= 0 || pipeT >= 0 || queen.dance().running() || queen.charge().running();
    }

    void restart() {
        step = 0;
        rest = GAP;
        thrumT = fanT = pipeT = -1;
    }

    void tick(ServerLevel level) {
        sincePipe++;
        sinceThrum++;
        trackHugs();
        tickThrum(level);
        tickFan(level);
        tickPipe(level);
        if (busy()) {
            rest = GAP;
            return;
        }
        if (--rest > 0) return;
        Player target = queen.target();
        if (target == null) return;
        if (!queen.onDanceFloor()) {
            queen.flyHome();
            return;
        }
        boolean two = queen.phase() >= 2;
        if (sincePipe >= (two ? PIPE_EVERY_TWO : PIPE_EVERY) && queen.guards() < queen.guardCap()) {
            pipe(level);
            return;
        }
        List<Move> loop = two ? TWO : ONE;
        Move move = loop.get(step % loop.size());
        step++;
        switch (move) {
            case DANCE -> queen.dance().at(level, target);
            case CHARGE -> queen.charge().start(level, target, two ? 2 : 1);
            case THRUM_OR_DANCE -> {
                // Lame (three legs or more gone, ThrumRig.lame) she can't drum the comb: whoever camps her stays.
                if (hugged() && sinceThrum >= THRUM_COOLDOWN && !ThrumRig.lame(queen.parts())) thrum(level);
                else queen.dance().at(level, target);
            }
            case FAN -> { // never while a heat ball is up (#2651): a dance instead
                if (queen.heat().up()) queen.dance().at(level, target);
                else fan(level, target.position());
            }
        }
    }

    // ---- the Thrum: don't camp her ----

    private double thrumRadius() {
        return queen.phase() >= 2 ? 7.0 : 6.0;
    }

    private void trackHugs() {
        for (Player p : queen.players(ThrummotherEntity.PRESENT)) {
            if (p.distanceTo(queen) <= thrumRadius()) hugging.merge(p.getUUID(), 1, Integer::sum);
            else hugging.remove(p.getUUID());
        }
    }

    private boolean hugged() {
        return hugging.values().stream().anyMatch(n -> n >= THRUM_HUG);
    }

    private void thrum(ServerLevel level) {
        thrumT = 0;
        sinceThrum = 0;
        queen.act(Act.THRUM);
        ThrumRig.sound(level, queen.position(), "thrum_charge", 2.0F, 0.6F);
    }

    private void tickThrum(ServerLevel level) {
        if (thrumT < 0) return;
        double r = thrumRadius();
        queen.chargeGlow(thrumT / (float) THRUM_TELL);
        new GroundMark(queen.position(), r, ThrumRig.WAX_DUST).draw(level, thrumT / (double) THRUM_TELL);
        if (++thrumT < THRUM_TELL) return;
        thrumT = -1;
        for (Player p : queen.players(r)) {
            Vec3 off = p.position().subtract(queen.position());
            double d = Math.hypot(off.x, off.z);
            if (d > r || Math.abs(off.y) > 3.0) continue;
            // out to two blocks past the ring
            if (queen.strike(p, queen.phase() >= 2 ? THRUM_TWO : THRUM, off, 0.0)) {
                Vec3 out = d < 1.0E-3 ? ThrumDance.along(queen.getRandom().nextInt(12)) : new Vec3(off.x / d, 0.0, off.z / d);
                p.setDeltaMovement(out.scale(0.25 * (r + 2.0 - d) + 0.4).add(0.0, 0.35, 0.0));
                p.hurtMarked = true;
            }
        }
        hugging.clear();
        ThrumRig.sound(level, queen.position(), "thrum", 2.5F, 0.5F);
        level.sendParticles(ThrumRig.fx(ThrumRig.P_WAX), queen.getX(), queen.getY() + 0.3, queen.getZ(), 40, r * 0.5, 0.2, r * 0.5, 0.1);
    }

    // ---- the Pipe: her guards ----

    private void pipe(ServerLevel level) {
        sincePipe = 0;
        pipeT = 0;
        queen.curtains().reverse(); // stalls 20 ticks, then turns the other way: re-plan at the toot
        if (queen.curtains().up()) ThrumRig.sound(level, queen.centre(), "curtain_reverse", 3.0F, 0.7F);
        queen.act(Act.PIPE);
        ThrumRig.sound(level, queen.position(), "pipe", 3.0F, 1.6F);
    }

    private void tickPipe(ServerLevel level) {
        if (pipeT < 0) return;
        if (++pipeT < PIPE_TICKS) return;
        pipeT = -1;
        Player far = queen.players(ThrummotherEntity.PRESENT).stream()
                .max((a, b) -> Double.compare(a.distanceToSqr(queen), b.distanceToSqr(queen))).orElse(null);
        Vec3 c = queen.centre();
        int spoke = far != null ? ThrumDance.spokeOf(c, far.position()) : queen.getRandom().nextInt(ThrumDance.SPOKES);
        int room = queen.guardCap() - queen.guards();
        int n = Math.min(queen.phase() >= 2 ? 1 : 2, room);
        for (int i = 0; i < n; i++) {
            int s = spoke + (i == 0 ? -1 : 1);
            Vec3 at = c.add(ThrumDance.along(s).scale(ThrummotherEntity.WALL - 2.0)).add(0.0, 1.5, 0.0);
            GuardDroneEntity drone = FrontierRegistries.GUARD_DRONE.get().create(level);
            if (drone == null) continue;
            drone.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            drone.serve(queen);
            level.addFreshEntity(drone);
            level.sendParticles(ThrumRig.fx(ThrumRig.P_WAX), at.x, at.y, at.z, 16, 0.5, 0.5, 0.5, 0.1);
            ThrumRig.sound(level, at, "wall_crack", 1.5F, 0.8F);
        }
    }

    // ---- the Fan (phase two) ----

    /**
     * She plants and spreads her wings flat; dust blows out in a 90-degree cone at {@code target}'s side, or, under the
     * curtain, at the spokes it has just left, so nothing can blow you into it. Among those (2.5, 3 or 3.5 spokes
     * behind the curtain, all clear of it) she prefers the cone with the most lit pots in it (#2657), so a group puts
     * its pots where she won't fan.
     */
    void fan(ServerLevel level, Vec3 aim) {
        fanT = 0;
        Vec3 at = queen.curtains().up() ? behindCurtain() : aim;
        fanYaw = yawTo(at);
        queen.face(at);
        queen.act(Act.FAN);
        ThrumRig.sound(level, queen.position(), "fan", 2.0F, 0.6F);
    }

    private double yawTo(Vec3 at) {
        return Math.toDegrees(Math.atan2(at.z - queen.getZ(), at.x - queen.getX())) - 90.0;
    }

    /** Where she fans under the curtain: three spokes behind it, or half a spoke either way for more lit pots. */
    private Vec3 behindCurtain() {
        ThrumCurtains.Curtain first = queen.curtains().all().get(0);
        Vec3 best = null;
        int most = -1;
        for (double back : FAN_BACK) {
            Vec3 at = queen.centre().add(ThrumDance.alongDegrees(first.angle - first.dir * 30.0 * back).scale(8.0));
            int lit = queen.chamber().litIn(new GroundArc(queen.position(), (float) yawTo(at), 1.0, FAN_REACH, FAN_HALF,
                    ThrumRig.WAX_DUST));
            if (lit > most) {
                most = lit;
                best = at;
            }
        }
        return best;
    }

    /** The Fan's cone while it runs, else null. */
    @Nullable GroundArc fanCone() {
        return fanT < 0 ? null : new GroundArc(queen.position(), (float) fanYaw, 1.0, FAN_REACH, FAN_HALF, ThrumRig.WAX_DUST);
    }

    private void tickFan(ServerLevel level) {
        GroundArc cone = fanCone();
        if (cone == null) return;
        if (fanT < FAN_TELL) {
            cone.draw(level, fanT / (double) FAN_TELL);
        } else {
            if (fanT == FAN_TELL) queen.chamber().fan(level, cone); // the wind puts out lit pots in its cone
            for (Player p : queen.players(FAN_REACH)) {
                if (!cone.contains(p.position()) || shielded(level, p) || p.getBlockStateOn().is(Blocks.HONEY_BLOCK)
                        || queen.flood().holds(p.position())) { // honeyed wax too
                    continue; // honey holds you: the wind stops moving anyone standing in it
                }
                Vec3 out = p.position().subtract(queen.position());
                out = new Vec3(out.x, 0.0, out.z);
                if (out.lengthSqr() < 1.0E-4) continue;
                out = out.normalize().scale(FAN_PUSH);
                p.push(out.x, 0.0, out.z); // walking against it beats the push
                p.hurtMarked = true;
            }
            if (fanT % 3 == 0) {
                Vec3 dir = new Vec3(-Math.sin(Math.toRadians(fanYaw)), 0.0, Math.cos(Math.toRadians(fanYaw)));
                for (int i = 0; i < 4; i++) {
                    double spread = Math.toRadians((queen.getRandom().nextDouble() * 2 - 1) * FAN_HALF);
                    Vec3 d = dir.yRot((float) spread);
                    level.sendParticles(ThrumRig.fx(ThrumRig.P_WAX), queen.getX(), queen.getY() + 0.4, queen.getZ(), 0,
                            d.x, 0.02, d.z, 0.8);
                }
            }
        }
        if (++fanT >= FAN_TELL + FAN_BLOW) fanT = -1;
    }

    /** Behind a solid block the wind doesn't reach. */
    private boolean shielded(ServerLevel level, Player p) {
        Vec3 from = queen.position().add(0.0, 0.6, 0.0), to = p.position().add(0.0, 0.6, 0.0);
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, queen))
                .getType() == HitResult.Type.BLOCK;
    }

    void save(CompoundTag tag) {
        tag.putInt("ThrumStep", step);
        tag.putInt("SincePipe", sincePipe);
    }

    void load(CompoundTag tag) {
        step = tag.getInt("ThrumStep");
        sincePipe = Mth.clamp(tag.getInt("SincePipe"), 0, PIPE_EVERY_TWO);
    }
}
