package com.cybersicilian.exile_frontier.boss.matriarch;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * How a large climber gets about (#2040): on the floor she walks by vanilla's navigation; meeting a wall on her way
 * to somewhere higher she turns onto it; a wall that meets the ceiling carries her onto the ceiling, and one that
 * meets another wall round the corner; over a wall's top she steps onto it; where the surface under her ends she lets
 * go and falls. On a wall or ceiling she crawls straight across its plane toward her goal, pressed onto it, heading
 * the way she goes. Any wall or ceiling of solid blocks will do, so a dug-out arena is still hers to climb.
 *
 * <p>Her surface is synced ({@link Climber#setSurface}); the client turns her model to it and plants her feet on it.
 */
public final class SurfaceCrawl {
    /** Pressed into the surface each tick, so she feels it under her and moves round any small lip. */
    static final double GRIP = 0.08;
    /** How near her middle must come to its goal to have arrived. */
    static final double ARRIVED = 1.25;
    /** How far a perch may be looked for, in blocks from her middle. */
    static final double PERCH_RANGE = 22.0;

    /** What a climber must offer its crawl. */
    public interface Climber {
        Direction surface();

        void setSurface(Direction face);

        /** Turns her to head along world direction {@code dir} on her surface. */
        void head(Vec3 dir);

        /** Blocks a tick she crawls on a wall or ceiling. */
        double crawlSpeed();
    }

    /** A place to cling: where her middle will be, and the surface it is on. */
    public record Perch(Vec3 centre, Direction face) {
    }

    private final Mob mob;
    private final Climber climber;
    private @Nullable Vec3 goal;
    private @Nullable Direction goalFace;
    /** Ticks since she last came nearer her goal, so a crawl that cannot get there gives up. */
    private int stalled;
    private double best = Double.MAX_VALUE;

    public SurfaceCrawl(Mob mob, Climber climber) {
        this.mob = mob;
        this.climber = climber;
    }

    public boolean clinging() {
        return climber.surface() != Direction.UP;
    }

    /** Sets off for {@code perch} (null: stops where she is, still clinging). */
    public void crawlTo(@Nullable Perch perch) {
        goal = perch == null ? null : perch.centre();
        goalFace = perch == null ? null : perch.face();
        stalled = 0;
        best = Double.MAX_VALUE;
    }

    public @Nullable Vec3 goal() {
        return goal;
    }

    /** At her goal and on its surface. */
    public boolean arrived() {
        return goal != null && Surface.centre(mob).distanceToSqr(goal) < ARRIVED * ARRIVED
                && (goalFace == null || goalFace == climber.surface());
    }

    /** Whether the crawl has stopped coming nearer its goal for a while (blocked, or the goal is unreachable). */
    public boolean stuck() {
        return stalled > 120;
    }

    /** Clings to {@code face} (UP: stands, and falls if there is nothing under her). */
    public void attach(Direction face) {
        climber.setSurface(face);
        mob.setNoGravity(face != Direction.UP);
        mob.getNavigation().stop();
        mob.setDeltaMovement(Vec3.ZERO);
    }

    /** Lets go: she stands upright again, and gravity has her. */
    public void letGo() {
        attach(Direction.UP);
    }

    /** Whether solid footing lies just beyond her box on {@code face}'s side. */
    public boolean touching(Direction face) {
        Vec3 into = Surface.normal(face).scale(-0.25);
        return !mob.level().noCollision(mob, mob.getBoundingBox().move(into));
    }

    /** Server, every tick, before her move: notes how near she has come. */
    public void tick() {
        if (goal == null) return;
        double d = Surface.centre(mob).distanceToSqr(goal);
        if (d < best - 0.25) {
            best = d;
            stalled = 0;
        } else {
            stalled++;
        }
    }

    /**
     * On the floor, making for a goal: walks to it, or under it, and turns onto the first wall she meets on the way
     * up. A goal overhead with no wall near sends her to the nearest wall.
     */
    public void tickFloor() {
        if (goal == null || clinging() || !mob.onGround()) return;
        Vec3 centre = Surface.centre(mob);
        Vec3 to = goal.subtract(centre);
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        if (to.y < 2.0) {
            if (flat > 1.0) mob.getNavigation().moveTo(goal.x, mob.getY(), goal.z, 1.0);
            return;
        }
        Vec3 toward = flat > 0.5 ? new Vec3(to.x, 0, to.z).normalize() : nearestWall(centre);
        if (toward == null) return;
        Direction wall = Direction.getNearest(-toward.x, 0.0, -toward.z);
        if (touching(wall)) {
            attach(wall);
            return;
        }
        if (flat > 4.0) {
            mob.getNavigation().moveTo(goal.x, mob.getY(), goal.z, 1.0);
        } else { // the last stretch straight at the wall, so she walks into it rather than stopping short
            Vec3 at = centre.add(toward.scale(3.0));
            mob.getMoveControl().setWantedPosition(at.x, mob.getY(), at.z, 1.0);
        }
    }

    /**
     * Server, each tick she clings: crawls across the surface's plane toward the goal ({@code hold}: stays put, only
     * pressed to it, through a tell), then takes whatever surface the move ran her into or off.
     */
    public void travel(boolean hold) {
        Direction face = climber.surface();
        Vec3 n = Surface.normal(face);
        Vec3 want = Vec3.ZERO;
        if (!hold && goal != null && !arrived()) {
            Vec3 along = Surface.flatten(goal.subtract(Surface.centre(mob)), n);
            if (along.lengthSqr() > 0.04) want = along.normalize().scale(climber.crawlSpeed());
        }
        Vec3 motion = want.add(n.scale(-GRIP));
        Vec3 before = mob.position();
        mob.setDeltaMovement(motion);
        mob.move(MoverType.SELF, motion);
        Vec3 moved = mob.position().subtract(before);
        if (want.lengthSqr() > 0) climber.head(want);
        settle(face, want, motion, moved);
        mob.setDeltaMovement(Vec3.ZERO);
    }

    /** After a crawl step: onto the surface she ran into, over a wall's top, or off a surface that ended. */
    private void settle(Direction face, Vec3 want, Vec3 motion, Vec3 moved) {
        Direction.Axis normalAxis = face.getAxis();
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis == normalAxis || !blocked(axis, motion, moved)) continue;
            double way = want.get(axis);
            if (Math.abs(way) < 1.0E-3) continue;
            // Running into something across her plane: a ceiling above a wall, a floor below it, a wall round a corner.
            attach(Direction.fromAxisAndDirection(axis, way > 0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE));
            return;
        }
        if (blocked(normalAxis, motion, moved) || touching(face)) return;
        if (face.getAxis().isHorizontal() && want.y > 0) {
            // Over the top of the wall: she steps onto it and stands.
            mob.move(MoverType.SELF, Surface.normal(face).scale(-1.4).add(0.0, 0.3, 0.0));
            attach(Direction.UP);
        } else {
            letGo();
        }
    }

    private static boolean blocked(Direction.Axis axis, Vec3 motion, Vec3 moved) {
        double asked = motion.get(axis);
        return Math.abs(asked) > 1.0E-4 && Math.abs(moved.get(axis)) < Math.abs(asked) * 0.5;
    }

    /** The way to the nearest wall from {@code centre}, level, within 16 blocks; null if none. */
    private @Nullable Vec3 nearestWall(Vec3 centre) {
        Vec3 best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0;
            Vec3 dir = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            BlockHitResult hit = clip(mob.level(), centre, centre.add(dir.scale(16.0)));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getDirection().getAxis().isHorizontal()) {
                double d = hit.getLocation().distanceToSqr(centre);
                if (d < bestDistance) {
                    bestDistance = d;
                    best = dir;
                }
            }
        }
        return best;
    }

    /**
     * A wall or ceiling to cling to near {@code anchor}: rays cast up and out from her middle, each wall or ceiling
     * they strike with room for her body, at least four blocks over the floor; the one about ten blocks from her
     * {@code target} with a clear view of it wins. With a target, only a surface {@code minReach} to {@code maxReach}
     * blocks from its eyes counts (her pounce's reach, #2085), so on open ground a far corner post is no perch and she
     * fights from the floor. Null when the place has no such surface (an open field).
     */
    public @Nullable Perch findPerch(@Nullable LivingEntity target, Vec3 anchor, RandomSource random, double minReach,
            double maxReach) {
        Level level = mob.level();
        Vec3 from = Surface.centre(mob);
        Perch best = null;
        double bestScore = -Double.MAX_VALUE;
        for (int i = 0; i < 28; i++) {
            double yaw = random.nextDouble() * Math.PI * 2.0;
            double pitch = Mth.lerp(random.nextDouble(), 0.15, Math.PI / 2.0);
            Vec3 dir = new Vec3(Math.cos(pitch) * Math.cos(yaw), Math.sin(pitch), Math.cos(pitch) * Math.sin(yaw));
            BlockHitResult hit = clip(level, from, from.add(dir.scale(PERCH_RANGE)));
            if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() == Direction.UP) continue;
            Direction face = hit.getDirection();
            Vec3 centre = hit.getLocation().add(Surface.normal(face).scale(Surface.reach(mob, face) + 0.05));
            AABB body = AABB.ofSize(centre, mob.getBbWidth(), mob.getBbHeight(), mob.getBbWidth()).deflate(0.1);
            if (!level.noCollision(mob, body)) continue;
            BlockHitResult floor = clip(level, centre, centre.subtract(0.0, 24.0, 0.0));
            double height = floor.getType() == HitResult.Type.BLOCK ? centre.y - floor.getLocation().y : 24.0;
            if (height < 4.0) continue;
            double score = -centre.distanceTo(anchor) * 0.25 + (face == Direction.DOWN ? 1.0 : 0.0);
            if (target != null) {
                Vec3 eye = target.getEyePosition();
                double reach = centre.distanceTo(eye);
                if (reach < minReach || reach > maxReach) continue;
                score -= Math.abs(reach - 10.0);
                if (clip(level, centre, eye).getType() == HitResult.Type.MISS) score += 6.0;
            }
            if (score > bestScore) {
                bestScore = score;
                best = new Perch(centre, face);
            }
        }
        return best;
    }

    static BlockHitResult clip(Level level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty()));
    }
}
