package com.cybersicilian.exile_frontier.boss.selenarch;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchEntity.Blow;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchRig.Act;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Selenarch's charges (docs/bosses/26-selenarch.md § Attacks): a lane drawn in dust from its feet to the far
 * edge, a gallop down it, and a {@link #SKID_LENGTH}-block skid at its end, its hooves splayed and throwing glassy
 * sparks. The skid is the verb's window: the ram is light for {@code Heft.SKID} ticks ({@code Heft.SKID_SOLO} alone),
 * and a push from beside the skid's end, toward the Lip, sends it over.
 *
 * <p>A charge is a run of legs drawn all at once: one for the Charge, two hinged for the Double Charge (the skid at
 * the hinge is light too), three or four fanned for the Stampede. Each leg after the first starts from wherever the
 * last skid stopped, aimed at its drawn end, after a {@link #TURN}-tick turn. A gallop that meets a wall skids early.
 *
 * <p>Fight blocks (blocks set in the fight, {@link SelenarchGuard}) neither end a lane nor stop a gallop: it runs
 * through them, and they crumble.
 */
final class SelenarchCharge {
    static final int TELL = 30, STAMPEDE_TELL = 36, TURN = 10;
    /** Gallop speed, blocks a tick; the skid's length; the longest lane; the shortest worth running. */
    static final double SPEED = 0.85, SKID_LENGTH = 6.0, REACH = 30.0, SHORTEST = 9.0;
    /** The lane's half width (the ram is broad), and how far below its feet a lane still has ground. */
    static final double HALF = 2.5, FOOTING = 3.0;
    /** A trampled player: the Charge's whole blow, thrown hard along the lane and off to the side. */
    static final float WEIGHT = 1.0F;
    static final double THROW = 2.2;

    /** One leg of a run: from, to, on the ground. */
    record Leg(Vec3 from, Vec3 to) {
        Vec3 dir() {
            Vec3 flat = new Vec3(to.x - from.x, 0.0, to.z - from.z);
            return flat.lengthSqr() < 1.0E-6 ? Vec3.ZERO : flat.normalize();
        }

        double length() {
            return new Vec3(to.x - from.x, 0.0, to.z - from.z).length();
        }

        GroundLane lane() {
            return new GroundLane(from, to, HALF, SelenarchRig.DUST);
        }
    }

    /** Every leg of a run drawn at once, so a player reads the whole path and the gaps between. */
    record Lanes(List<GroundLane> lanes) implements GroundTell {
        @Override
        public void draw(ServerLevel level, double progress) {
            for (GroundLane lane : lanes) lane.draw(level, progress);
        }
    }

    private final SelenarchEntity ram;
    private final Deque<Leg> legs = new ArrayDeque<>();
    private @Nullable Leg leg;
    private double run;
    private boolean skidding;
    private Vec3 skidDir = Vec3.ZERO;
    private double skidSpeed;
    private int turn;
    private final Set<UUID> trampled = new HashSet<>();

    SelenarchCharge(SelenarchEntity ram) {
        this.ram = ram;
    }

    /** A run in hand: a leg galloping or skidding, or legs still to run. */
    boolean running() {
        return leg != null || turn > 0 || !legs.isEmpty();
    }

    boolean galloping() {
        return leg != null && !skidding;
    }

    /** Cut off (a fall, a phase, death): the run ends where it is. */
    void stop() {
        legs.clear();
        leg = null;
        skidding = false;
        turn = 0;
    }

    // ---- planning ----

    /**
     * A leg from {@code from} along {@code dir}: to the last step that still has ground within {@link #FOOTING} below
     * (the Lip) and no wall at its shoulder, at most {@link #REACH}. Null when that is shorter than {@link #SHORTEST}.
     */
    @Nullable Leg leg(ServerLevel level, Vec3 from, Vec3 dir, double reach) {
        Vec3 flat = new Vec3(dir.x, 0.0, dir.z);
        if (flat.lengthSqr() < 1.0E-6) return null;
        flat = flat.normalize();
        double ok = 0.0;
        for (double d = 1.0; d <= reach; d += 1.0) {
            Vec3 at = from.add(flat.scale(d));
            BlockPos feet = BlockPos.containing(at.x, from.y + 0.5, at.z);
            BlockPos shoulder = feet.above();
            if (!level.getBlockState(shoulder).getCollisionShape(level, shoulder).isEmpty() && !ram.guard().placed(shoulder)) {
                break; // a wall; a fight block is no wall
            }
            if (!hasFooting(level, feet)) break; // the Lip
            ok = d;
        }
        return ok < SHORTEST ? null : new Leg(from, from.add(flat.scale(ok)));
    }

    private static boolean hasFooting(ServerLevel level, BlockPos feet) {
        for (int down = 1; down <= FOOTING; down++) {
            BlockPos p = feet.below(down);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return true;
        }
        return false;
    }

    /**
     * Starts a run of {@code plan}'s legs after a {@code tell}-tick windup that draws every lane, if the director
     * admits it (aimed at {@code aim}, or the whole Shelf).
     */
    boolean start(List<Leg> plan, int tell, @Nullable UUID aim) {
        if (plan.isEmpty() || !ram.director().admit(aim, ram.level().getGameTime(), tell)) return false;
        List<GroundLane> lanes = new ArrayList<>();
        for (Leg l : plan) lanes.add(l.lane());
        ram.face(plan.get(0).to());
        ram.act(Act.CHARGE_WINDUP);
        ram.windUp(tell, new Lanes(lanes), () -> {
            legs.clear();
            legs.addAll(plan);
            trampled.clear();
            next();
        });
        return true;
    }

    /** The next leg: from where it stands now to its drawn end. */
    private void next() {
        Leg planned = legs.poll();
        if (planned == null) {
            leg = null;
            return;
        }
        leg = new Leg(ram.position(), planned.to());
        run = 0.0;
        skidding = false;
        ram.face(leg.to());
        SelenarchRig.sound(ram.level(), ram.position(), SelenarchRig.S_CHARGE, 4.0F, 0.9F);
    }

    // ---- the run ----

    /** Server, every tick: gallops, skids, turns to the next leg. */
    void tick(ServerLevel level) {
        if (turn > 0) {
            if (--turn == 0) next();
            return;
        }
        if (leg == null) return;
        if (skidding) {
            skid(level);
            return;
        }
        Vec3 dir = leg.dir();
        double gallop = Math.max(0.0, leg.length() - SKID_LENGTH);
        double step = Math.min(SPEED, gallop - run);
        if (step > 1.0E-3) {
            ram.guard().smash(level, ram.getBoundingBox().move(dir.x * step, 0.0, dir.z * step).inflate(0.3, 0.0, 0.3));
            ram.move(MoverType.SELF, new Vec3(dir.x * step, -0.08, dir.z * step));
            run += step;
            trample(level, dir);
        }
        if (run >= gallop - 1.0E-3 || ram.horizontalCollision) startSkid(level, dir);
    }

    /** Its hooves splay and it slews: light for the window, its skid turned along the edge where Hollow braced it. */
    private void startSkid(ServerLevel level, Vec3 dir) {
        skidding = true;
        skidSpeed = SPEED;
        skidDir = ram.fall().bracedAt(ram.position()) ? alongEdge(dir) : dir;
        ram.heft().skid(ram.solo());
        ram.act(Act.SKID);
        SelenarchRig.sound(level, ram.position(), SelenarchRig.S_SKID, 3.0F, 1.0F);
    }

    /** The skid: it decelerates evenly over {@link #SKID_LENGTH} blocks, throwing sparks, and then the next leg. */
    private void skid(ServerLevel level) {
        ram.guard().smash(level, ram.getBoundingBox().move(skidDir.x * skidSpeed, 0.0, skidDir.z * skidSpeed).inflate(0.3, 0.0, 0.3));
        ram.move(MoverType.SELF, new Vec3(skidDir.x * skidSpeed, -0.08, skidDir.z * skidSpeed));
        level.sendParticles(SelenarchRig.fx(SelenarchRig.P_SPARK), ram.getX(), ram.getY() + 0.2, ram.getZ(),
                6, 1.6, 0.1, 1.6, 0.1);
        skidSpeed -= SPEED * SPEED / (2.0 * SKID_LENGTH);
        if (skidSpeed > 0.0 && !ram.horizontalCollision) return;
        skidding = false;
        leg = null;
        if (!legs.isEmpty()) turn = TURN;
    }

    /** The skid's way along the edge it braces against: square to its bearing from the centre, its own way round. */
    private Vec3 alongEdge(Vec3 dir) {
        Vec3 out = ram.position().subtract(ram.centre());
        Vec3 along = new Vec3(-out.z, 0.0, out.x);
        if (along.lengthSqr() < 1.0E-6) return dir;
        along = along.normalize();
        return along.dot(dir) < 0.0 ? along.scale(-1.0) : along;
    }

    /** Whoever its body runs down is struck once a run and thrown along the lane and off to the side they stood. */
    private void trample(ServerLevel level, Vec3 dir) {
        for (Player p : level.getEntitiesOfClass(Player.class, ram.getBoundingBox().inflate(0.6),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            if (!trampled.add(p.getUUID())) continue;
            Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
            Vec3 rel = p.position().subtract(ram.position());
            if (side.dot(rel) < 0.0) side = side.scale(-1.0);
            if (ram.strike(p, Blow.CHARGE, WEIGHT, dir.scale(1.2).add(side).normalize(), THROW)) BossImpact.hitStop(ram, p, 3);
        }
    }
}
