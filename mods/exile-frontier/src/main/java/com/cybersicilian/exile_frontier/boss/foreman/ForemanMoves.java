package com.cybersicilian.exile_frontier.boss.foreman;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.foreman.CraneForemanEntity.Blow;
import com.cybersicilian.exile_frontier.boss.foreman.ForemanRig.Act;
import com.cybersicilian.exile_frontier.boss.foreman.ForemanRig.Head;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

/**
 * The Crane Foreman's blows (docs/bosses/14-crane-foreman.md § Attacks, #3000), every one a tell in its head's colour
 * first. Each working head strikes alone every {@link #LONE_MIN} to {@link #LONE_MAX} ticks at what it has chalked
 * (the nearest player if nothing), and the verb comes every {@link #HAND_EVERY}: Two-Hand in phase one, Three-Hand
 * standing, Four-Hand in Dissonant overtime. Paths that cross knot ({@link ForemanBooms#crosses}); the rest land.
 * <ul>
 *   <li><b>Bucket Scoop</b> (yellow): a circle of 2 under the gaping jaws (24); 25%, and a heap of sand dumped on a
 *   second circle (15%) that stands 300 ticks as cover.</li>
 *   <li><b>Torch Sweep</b> (red): a 10-block arc (24); 30% to whoever it sees, nothing behind a block; the sand scorches 100.</li>
 *   <li><b>Hook Cast</b> (blue): a lane to the target (20); snags the first on it, 20%, yanked 5 toward the chassis.
 *   A block across the lane catches it.</li>
 *   <li><b>Wrecking Swing</b> (white): a band 5 to 11 out (30); 35% and thrown out. Under the boom is safe.</li>
 *   <li>Standing: <b>Ram</b> (40%, circle 2.5, never on a drawn lane), <b>Stride</b> (25%, never within 3 of a
 *   crossing), <b>Girder Drop</b> (hook only, 30%, a 2 × 4 shadow). Overtime: <b>Slew</b> (35%, every boom out).</li>
 * </ul>
 */
final class ForemanMoves {
    static final float SCOOP = 0.625F, DUMP = 0.375F, TORCH = 0.75F, HOOK = 0.5F, BALL = 0.875F, RAM = 1.0F,
            STRIDE = 0.625F, GIRDER = 0.75F, SLEW = 0.875F;
    static final int LONE_MIN = 60, LONE_MAX = 80, HAND_EVERY = 160, HAND_CROWD = 120, HEAP_TICKS = 300,
            SCORCH_TICKS = 100;
    static final double SCOOP_R = 2.0, DUMP_AWAY = 4.0, TORCH_LONG = 10.0, TORCH_HALF = 25.0, LANE_HALF = 1.0,
            YANK = 5.0, BALL_IN = 5.0, BALL_OUT = 11.0, BALL_HALF = 40.0, RAM_R = 2.5, STRIDE_R = 2.0, CROSS_CLEAR = 3.0,
            SLEW_OUT = 14.0, REACH = 16.0;

    private final CraneForemanEntity crane;
    private final Map<Head, Integer> lone = new EnumMap<>(Head.class);
    private int hand = HAND_EVERY, which;
    /** Lanes drawn and not yet landed, and where the last knots crossed (the Ram and Stride keep off them). */
    private final List<Vec3[]> lanes = new ArrayList<>();
    private final List<Vec3> crossings = new ArrayList<>();

    ForemanMoves(CraneForemanEntity crane) {
        this.crane = crane;
        for (Head h : Head.values()) lone.put(h, 40 + h.ordinal() * 17);
    }

    void cancel() {
        lanes.clear();
        hand = Math.max(hand, 60);
    }

    /** Server: one blow at a time, when nothing winds up and no knot holds it. */
    void tick(ServerLevel level) {
        for (Head h : Head.values()) lone.merge(h, -crane.crowdRate(), Integer::sum);
        hand--;
        if (crane.windingUp() || crane.knotted() != 0 || crane.players().isEmpty()) return;
        List<Head> working = crane.booms().working();
        int verb = crane.phase() >= 3 ? 4 : crane.phase() == 2 ? 3 : 2;
        if (hand <= 0 && working.size() >= 2) {
            if (hands(level, Math.min(verb, working.size()))) {
                hand = crane.crowd() >= 8 ? HAND_CROWD : HAND_EVERY;
                return;
            }
        }
        if (crane.phase() >= 2 && which++ % 3 == 2 && tall(level)) return;
        Head next = null;
        for (Head h : working) if (lone.get(h) <= 0 && (next == null || lone.get(h) < lone.get(next))) next = h;
        if (next == null) return;
        Vec3 aim = aim(level, next);
        if (aim == null || !crane.director().admit(null, level.getGameTime(), tell(next))) return;
        crane.face(aim);
        crane.act(next);
        ForemanRig.sound(level, crane.position(), ForemanRig.S_WHISTLE, 3.0F, 1.2F);
        strike(level, next, aim, tell(next));
        lone.put(next, LONE_MIN + crane.getRandom().nextInt(LONE_MAX - LONE_MIN + 1));
    }

    static int tell(Head h) {
        return switch (h) {
            case HOOK -> ForemanRig.HOOK_TELL;
            case BALL -> ForemanRig.BALL_TELL;
            default -> ForemanRig.STRIKE_TELL;
        };
    }

    /** What {@code head} hunts now: its chalk, else the nearest player. */
    @Nullable Vec3 aim(ServerLevel level, Head head) {
        Vec3 at = crane.booms().aim(level, head);
        if (at != null) return at;
        Player near = null;
        for (Player p : crane.players()) if (near == null || p.distanceToSqr(crane) < near.distanceToSqr(crane)) near = p;
        return near == null ? null : near.position();
    }

    Vec3 shoulder(Head head) {
        return ForemanBooms.shoulder(crane.position(), crane.getYRot(), head);
    }

    // ---- a head's own strike ----

    /** {@code head}'s strike at {@code aim}: its tell for {@code ticks}, then its blow. */
    void strike(ServerLevel level, Head head, Vec3 aim, int ticks) {
        Vec3 from = shoulder(head);
        Vec3[] lane = {from, aim};
        lanes.add(lane);
        crane.aimAt(head, aim);
        crane.windUp(ticks, tellOf(head, from, aim), () -> {
            lanes.remove(lane);
            crane.aimAt(head, null);
            land(level, head, from, aim);
        });
    }

    private GroundTell tellOf(Head head, Vec3 from, Vec3 aim) {
        float yaw = yawTo(from, aim);
        return switch (head) {
            case BUCKET -> new GroundMark(aim, SCOOP_R, head.colour);
            case TORCH -> new GroundArc(from, yaw, 1.0, TORCH_LONG, TORCH_HALF, head.colour);
            case HOOK -> new GroundLane(from, aim, LANE_HALF, head.colour);
            case BALL -> new GroundArc(from, yaw, BALL_IN, BALL_OUT, BALL_HALF, head.colour);
        };
    }

    static float yawTo(Vec3 from, Vec3 to) {
        return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private void land(ServerLevel level, Head head, Vec3 from, Vec3 aim) {
        ForemanRig.sound(level, aim, ForemanRig.sound(head), 4.0F, 0.9F);
        level.sendParticles(ForemanRig.fx(ForemanRig.P_STEAM), from.x, from.y + 4.0, from.z, 12, 0.6, 0.4, 0.6, 0.05);
        boolean hit = false;
        switch (head) {
            case BUCKET -> {
                for (Player p : crane.players()) hit |= flat(p.position(), aim) <= SCOOP_R && hit(head, p, Blow.SCOOP, SCOOP, 0.4, null);
                double a = crane.getRandom().nextDouble() * Math.PI * 2;
                Vec3 dump = aim.add(Math.cos(a) * DUMP_AWAY, 0.0, Math.sin(a) * DUMP_AWAY);
                for (Player p : crane.players()) if (flat(p.position(), dump) <= SCOOP_R) crane.strike(p, Blow.SCOOP, DUMP, 0.0, null);
                heap(level, dump);
                level.sendParticles(ForemanRig.fx(ForemanRig.P_SAND), aim.x, aim.y + 0.3, aim.z, 40, 1.2, 0.4, 1.2, 0.15);
            }
            case TORCH -> {
                GroundArc arc = new GroundArc(from, yawTo(from, aim), 1.0, TORCH_LONG, TORCH_HALF, head.colour);
                Vec3 nozzle = from.add(0.0, 2.0, 0.0);
                for (Player p : crane.players()) {
                    if (arc.contains(p.position()) && sees(level, nozzle, p.getEyePosition())) hit |= hit(head, p, Blow.TORCH, TORCH, 0.0, null);
                }
                crane.scorch(aim, SCORCH_TICKS);
                level.sendParticles(ForemanRig.fx(ForemanRig.P_FLAME), aim.x, aim.y + 0.5, aim.z, 60, 3.0, 0.5, 3.0, 0.05);
            }
            case HOOK -> {
                Vec3 end = from.add(aim.subtract(from).normalize().scale(from.distanceTo(aim) + 2.0));
                Vec3 stop = caught(level, from, end);
                Player first = null;
                for (Player p : crane.players()) {
                    if (ForemanBooms.gap(p.position(), p.position(), from, stop) <= LANE_HALF
                            && (first == null || flat(p.position(), from) < flat(first.position(), from))) first = p;
                }
                if (first != null && hit(head, first, Blow.HOOK, HOOK, 0.0, null)) {
                    hit = true;
                    Vec3 pull = flat(from, first.position()) < 1.0E-3 ? Vec3.ZERO
                            : from.subtract(first.position()).multiply(1, 0, 1).normalize().scale(YANK * 0.3);
                    first.setDeltaMovement(pull.x, 0.4, pull.z);
                    first.hurtMarked = true;
                }
                level.sendParticles(ForemanRig.fx(ForemanRig.P_SPARK), stop.x, stop.y + 0.5, stop.z, 16, 0.3, 0.3, 0.3, 0.2);
            }
            case BALL -> {
                GroundArc band = new GroundArc(from, yawTo(from, aim), BALL_IN, BALL_OUT, BALL_HALF, head.colour);
                for (Player p : crane.players()) {
                    if (band.contains(p.position()) && Math.abs(p.getY() - from.y) < 4.0) hit |= hit(head, p, Blow.BALL, BALL, 0.6, from);
                }
                BossImpact.shake(level, aim, 20.0, 0.4F, 10);
            }
        }
        crane.tally(aim);
        if (!hit) crane.booms().miss(head, aim, level.getGameTime());
    }

    /** A head's blow on {@code p}; on a hit it chalks them with that head's mark. */
    private boolean hit(Head head, Player p, Blow blow, float weight, double up, @Nullable Vec3 from) {
        if (!crane.strike(p, blow, weight, up, from)) return false;
        crane.chalk(head, p);
        return true;
    }

    /** Where a hook flying {@code from} to {@code to} stops: the first block across its lane (a girder stack, a heap). */
    static Vec3 caught(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 a = from.add(0.0, 1.0, 0.0), b = to.add(0.0, 1.0, 0.0);
        HitResult hit = level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation().subtract(0.0, 1.0, 0.0);
    }

    /** Whether nothing solid stands between {@code eye} and {@code to}: a girder stack or a heap stops the torch. */
    static boolean sees(ServerLevel level, Vec3 eye, Vec3 to) {
        return level.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
                .getType() == HitResult.Type.MISS;
    }

    /** The bucket's dump: a low heap of sand, three wide, for {@link #HEAP_TICKS}. */
    private void heap(ServerLevel level, Vec3 at) {
        BlockPos c = BlockPos.containing(at);
        long until = level.getGameTime() + HEAP_TICKS;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = c.offset(dx, 0, dz);
                if (level.getBlockState(p).isAir() && !level.getBlockState(p.below()).isAir()) {
                    crane.laid().place(level, p, Blocks.SAND.defaultBlockState(), until);
                }
            }
        }
        BlockPos top = c.above();
        if (level.getBlockState(top).isAir()) crane.laid().place(level, top, Blocks.SAND.defaultBlockState(), until);
    }

    static double flat(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ---- the verb: Two-, Three-, Four-Hand ----

    /** {@code n} heads drawn back together at their chalks, all landing on one beat; crossing paths knot. */
    private boolean hands(ServerLevel level, int n) {
        List<Head> pick = new ArrayList<>();
        for (Head h : crane.booms().working()) {
            if (pick.size() >= n) break;
            boolean ok = true;
            for (Head q : pick) ok &= !crane.booms().barred(h, q);
            if (ok) pick.add(h);
        }
        if (pick.size() < 2 || !crane.director().admit(null, level.getGameTime(), ForemanRig.HAND_TELL)) return false;
        Map<Head, Vec3> aims = new EnumMap<>(Head.class);
        for (Head h : pick) {
            Vec3 at = aim(level, h);
            if (at != null) aims.put(h, at);
        }
        if (aims.size() < 2) return false;
        crane.act(Act.TWO_HAND);
        for (int i = 0; i < aims.size(); i++) {
            final int blast = i;
            crane.windUp(blast * 6, null, () -> ForemanRig.sound(level, crane.position(), ForemanRig.S_WHISTLE, 4.0F, 1.0F));
        }
        ForemanRig.sound(level, crane.position(), ForemanRig.S_LAMP, 3.0F, 1.0F);
        Map<Head, Vec3[]> paths = new EnumMap<>(Head.class);
        for (Map.Entry<Head, Vec3> e : aims.entrySet()) {
            Vec3[] lane = {shoulder(e.getKey()), e.getValue()};
            paths.put(e.getKey(), lane);
            lanes.add(lane);
            crane.aimAt(e.getKey(), e.getValue());
            crane.windUp(ForemanRig.HAND_TELL, new GroundLane(lane[0], lane[1], LANE_HALF, e.getKey().colour), () -> {});
        }
        crane.windUp(ForemanRig.HAND_TELL, null, () -> {
            for (Vec3[] lane : paths.values()) lanes.remove(lane);
            for (Head h : paths.keySet()) crane.aimAt(h, null);
            List<Head> left = new ArrayList<>(paths.keySet());
            for (int i = 0; i < left.size(); i++) {
                for (int j = i + 1; j < left.size(); j++) {
                    Head a = left.get(i), b = left.get(j);
                    Vec3[] pa = paths.get(a), pb = paths.get(b);
                    if (crane.knotted() == 0 && ForemanBooms.crosses(pa[0], pa[1], pb[0], pb[1])) {
                        Vec3 at = pa[0].add(pa[1]).add(pb[0]).add(pb[1]).scale(0.25);
                        crossings.add(at);
                        if (crossings.size() > 4) crossings.removeFirst();
                        crane.knot(a, b, at);
                        left.remove(b);
                        left.remove(a);
                        i = -1;
                        break;
                    }
                }
            }
            for (Head h : left) land(level, h, paths.get(h)[0], paths.get(h)[1]);
        });
        return true;
    }

    // ---- standing: Ram, Stride, Girder Drop; overtime: Slew ----

    private boolean tall(ServerLevel level) {
        int roll = crane.getRandom().nextInt(crane.phase() >= 3 ? 5 : 3);
        if (roll == 4) return crane.yard().grab(level, crane.centre());
        if (roll == 3) return slew(level);
        if (roll == 2 && !crane.booms().limp(Head.HOOK)) return girder(level);
        return roll == 1 ? stride(level) : ram(level);
    }

    private @Nullable Player someone() {
        List<Player> ps = crane.players();
        return ps.isEmpty() ? null : ps.get(crane.getRandom().nextInt(ps.size()));
    }

    /** True when {@code at} lies within {@code clear} of a lane still drawn. */
    boolean onLane(Vec3 at, double clear) {
        for (Vec3[] l : lanes) if (ForemanBooms.gap(at, at, l[0], l[1]) <= clear) return true;
        return false;
    }

    boolean nearCrossing(Vec3 at) {
        for (Vec3 c : crossings) if (flat(c, at) <= CROSS_CLEAR) return true;
        return false;
    }

    private boolean ram(ServerLevel level) {
        Player p = someone();
        if (p == null || onLane(p.position(), RAM_R) || !crane.director().admit(p.getUUID(), level.getGameTime(), ForemanRig.RAM_TELL)) return false;
        Vec3 at = p.position();
        crane.act(Act.RAM);
        ForemanRig.sound(level, at, ForemanRig.S_RAM, 4.0F, 0.8F);
        crane.windUp(ForemanRig.RAM_TELL, new GroundMark(at, RAM_R, ForemanRig.AMBER), () -> {
            for (Player q : crane.players()) if (flat(q.position(), at) <= RAM_R) crane.strike(q, Blow.RAM, RAM, 0.5, at);
            BossImpact.shake(level, at, 24.0, 0.8F, 14);
            crane.helmLow(ForemanRig.RAM_LOW);
            crane.tally(at);
        });
        return true;
    }

    private boolean stride(ServerLevel level) {
        Player p = someone();
        if (p == null) return false;
        Vec3 at = crane.position().add(p.position().subtract(crane.position()).multiply(1, 0, 1).normalize().scale(5.0));
        if (nearCrossing(at) || !crane.director().admit(null, level.getGameTime(), ForemanRig.STRIDE_TELL)) return false;
        ForemanRig.sound(level, at, ForemanRig.S_CRAWL, 3.0F, 0.7F);
        crane.windUp(ForemanRig.STRIDE_TELL, new GroundMark(at, STRIDE_R, ForemanRig.AMBER), () -> {
            for (Player q : crane.players()) if (flat(q.position(), at) <= STRIDE_R) crane.strike(q, Blow.STRIDE, STRIDE, 0.3, at);
            crane.place(crane.position().add(at.subtract(crane.position()).scale(0.4)));
            level.sendParticles(ForemanRig.fx(ForemanRig.P_SAND), at.x, at.y + 0.2, at.z, 30, 1.0, 0.2, 1.0, 0.1);
            crane.tally(at);
        });
        return true;
    }

    private boolean girder(ServerLevel level) {
        Player p = someone();
        if (p == null) return false;
        Vec3 at = p.position();
        // the hook lifts a girder off the nearest stack with one left; with no stacks raised (no yard) it brings its own
        int stack = crane.yard().nearestStack(at);
        if (crane.yard().stackCount() > 0 && stack < 0) return false;
        if (!crane.director().admit(p.getUUID(), level.getGameTime(), ForemanRig.GIRDER_TELL)) return false;
        if (stack >= 0) crane.yard().lift(level, stack);
        float yaw = yawTo(crane.position(), at);
        Vec3 along = Vec3.directionFromRotation(0.0F, yaw).scale(2.0);
        crane.act(Act.GIRDER_DROP);
        ForemanRig.sound(level, at, ForemanRig.sound(Head.HOOK), 4.0F, 0.6F);
        crane.windUp(ForemanRig.GIRDER_TELL, new GroundLane(at.subtract(along), at.add(along), 1.0, Head.HOOK.colour),
                () -> GirderShot.drop(level, crane, at.add(0.0, 10.0, 0.0), yaw));
        return true;
    }

    private boolean slew(ServerLevel level) {
        if (!crane.director().admit(null, level.getGameTime(), ForemanRig.SLEW_TELL)) return false;
        crane.act(Act.SLEW);
        ForemanRig.sound(level, crane.position(), ForemanRig.S_SLEW, 5.0F, 0.8F);
        for (Head h : crane.booms().working()) {
            Vec3 tip = crane.position().add(Vec3.directionFromRotation(0.0F, crane.getYRot() + h.ordinal() * 90.0F).scale(SLEW_OUT));
            crane.windUp(ForemanRig.SLEW_TELL, new GroundLane(crane.position(), tip, 0.6, h.colour), () -> {});
        }
        crane.windUp(ForemanRig.SLEW_TELL, null, () -> {
            for (int t = 0; t < ForemanRig.SLEW_TICKS; t += 5) {
                final float turn = 360.0F * t / ForemanRig.SLEW_TICKS;
                crane.windUp(t, null, () -> sweepAt(level, turn));
            }
        });
        return true;
    }

    /** One beat of the Slew: every working boom out at chest height, {@code turn} degrees round. */
    private void sweepAt(ServerLevel level, float turn) {
        for (Head h : crane.booms().working()) {
            Vec3 fwd = Vec3.directionFromRotation(0.0F, crane.getYRot() + h.ordinal() * 90.0F + turn);
            Vec3 from = crane.position().add(fwd.scale(4.0)), to = crane.position().add(fwd.scale(SLEW_OUT));
            for (Player p : crane.players()) {
                if (ForemanBooms.gap(p.position(), p.position(), from, to) <= 1.0 && p.getY() - crane.getY() < 3.0) {
                    crane.strike(p, Blow.SLEW, SLEW, 0.5, crane.position());
                }
            }
        }
    }
}
