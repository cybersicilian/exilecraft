package com.cybersicilian.exile.compat.aether;

import com.cybersicilian.exile.rules.combat.ParryWindow;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One of the Queen's charges down a lane (#731): a lunge or a pass of the Tilt. The tell runs {@link #windup} ticks
 * with the lane drawn on the floor; the lane locks (a lunge 10 ticks out, the Tilt from the start); the lance-tip
 * flashes {@link ParryWindow#FLASH_LEAD} ticks before the reckoned contact; then she runs the lane at {@link #speed}
 * blocks a tick until she meets a player, a wall, the hall's end or her reach.
 */
final class QueenCharge {
    final boolean tilt;
    final UUID at;
    final int windup;
    final double width;
    final double speed;
    final int passes;
    double reach;
    Vec3 dir = new Vec3(0, 0, 1);
    double laneY;
    boolean locked;
    int flashAt = -1;
    private int t;
    private double run;
    private boolean done;

    private QueenCharge(boolean tilt, UUID at, int windup, double width, double speed, double reach, int passes) {
        this.tilt = tilt;
        this.at = at;
        this.windup = windup;
        this.width = width;
        this.speed = speed;
        this.reach = reach;
        this.passes = passes;
    }

    static QueenCharge lunge(ServerLevel level, Mob q, ServerPlayer target) {
        QueenCharge c = new QueenCharge(false, target.getUUID(), QueenFight.LUNGE_WINDUP, QueenFight.LUNGE_WIDTH,
                QueenFight.LUNGE_SPEED, QueenFight.LUNGE_REACH, 1);
        c.aim(q, target);
        QueenCues.windup(level, q, false);
        return c;
    }

    /** A pass of the Tilt at {@code target}; the first rises to the far end of the hall. */
    static QueenCharge tilt(ServerLevel level, Mob q, ServerPlayer target, AABB hall, int windup, boolean fromEnd, int passes) {
        if (fromEnd) blinkTo(level, q, farEnd(hall, target.position()));
        QueenCharge c = new QueenCharge(true, target.getUUID(), windup, QueenFight.TILT_WIDTH, QueenFight.TILT_SPEED, 0, passes);
        c.aim(q, target);
        c.reach = reachIn(hall, q.position(), c.dir);
        c.lock(q, target);
        QueenCues.windup(level, q, true);
        return c;
    }

    /** One tick: the player she meets this tick, if any. */
    ServerPlayer step(ServerLevel level, Mob q, AABB hall, ServerPlayer target, Predicate<ServerPlayer> fighter) {
        t++;
        if (t == flashAt) QueenCues.flash(level, q, dir);
        if (t <= windup) {
            if (!locked) {
                if (target == null) {
                    done = true;
                    return null;
                }
                aim(q, target);
                if (t >= windup - QueenFight.LUNGE_LOCK) {
                    lock(q, target);
                    QueenCues.locked(level, q);
                }
            }
            settle(level, q);
            face(q, dir);
            if (t % 3 == 0) QueenCues.lane(level, q.position(), dir, laneY, width, reach, locked);
            if (t == windup) QueenCues.dart(level, q);
            return null;
        }
        face(q, dir);
        Vec3 move = dir.scale(speed);
        double side = Math.max(0, width / 2 - q.getBbWidth() / 2);
        AABB sweep = q.getBoundingBox().expandTowards(move).inflate(side, 0.5, side);
        List<ServerPlayer> inLane = level.getEntitiesOfClass(ServerPlayer.class, sweep, fighter);
        if (!inLane.isEmpty()) return QueenFight.nearest(q, inLane);
        AABB next = q.getBoundingBox().move(move);
        if (run + speed > reach || !level.noCollision(q, next) || !hall.contains(next.getCenter())) {
            done = true;
            return null;
        }
        q.setPos(q.getX() + move.x, q.getY(), q.getZ() + move.z);
        run += speed;
        QueenCues.trail(level, q);
        return null;
    }

    boolean over() {
        return done;
    }

    private void aim(Mob q, ServerPlayer target) {
        Vec3 to = target.position().subtract(q.position());
        Vec3 flat = new Vec3(to.x, 0, to.z);
        dir = flat.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, q.getYRot()) : flat.normalize();
        laneY = target.getY();
    }

    /** The lane is fixed; the flash is set for the reckoned contact. */
    private void lock(Mob q, ServerPlayer target) {
        locked = true;
        double d = Math.sqrt(Mth.square(target.getX() - q.getX()) + Mth.square(target.getZ() - q.getZ()));
        int contact = windup + (int) Math.ceil(Math.max(0, d - 1) / speed);
        flashAt = Math.max(t + 1, contact - ParryWindow.FLASH_LEAD);
    }

    /** In the tell she sinks or rises to lance height over the lane. */
    private void settle(ServerLevel level, Mob q) {
        double dy = Mth.clamp(laneY - q.getY(), -0.25, 0.25);
        if (Math.abs(dy) > 1e-3 && level.noCollision(q, q.getBoundingBox().move(0, dy, 0))) {
            q.setPos(q.getX(), q.getY() + dy, q.getZ());
        }
    }

    static void face(Mob q, Vec3 dir) {
        float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90f;
        q.setYRot(yaw);
        q.setYHeadRot(yaw);
        q.yBodyRot = yaw;
    }

    /** The end of the hall's long axis away from {@code target}, level with it. */
    static Vec3 farEnd(AABB hall, Vec3 target) {
        Vec3 c = hall.getCenter();
        double inset = 3;
        if (hall.getXsize() >= hall.getZsize()) {
            double x = target.x < c.x ? hall.maxX - inset : hall.minX + inset;
            return new Vec3(x, target.y, Mth.clamp(target.z, hall.minZ + inset, hall.maxZ - inset));
        }
        double z = target.z < c.z ? hall.maxZ - inset : hall.minZ + inset;
        return new Vec3(Mth.clamp(target.x, hall.minX + inset, hall.maxX - inset), target.y, z);
    }

    /** How far the lane runs from {@code from} along {@code dir} before it leaves the hall. */
    static double reachIn(AABB hall, Vec3 from, Vec3 dir) {
        double r = 0;
        while (r < QueenFight.TILT_REACH && hall.contains(from.add(dir.scale(r + 1)))) r += 1;
        return Math.max(r, 4);
    }

    /** Her blink to {@code to}, when there is room for her there. */
    static void blinkTo(ServerLevel level, Mob q, Vec3 to) {
        if (!level.noCollision(q, q.getBoundingBox().move(to.subtract(q.position())))) return;
        QueenCues.blink(level, q.position());
        q.teleportTo(to.x, to.y, to.z);
        QueenCues.blink(level, to);
    }

    /** Off balance she drops to the floor. */
    static void ground(ServerLevel level, Mob q) {
        AABB box = q.getBoundingBox();
        double drop = 0;
        while (drop < 10 && level.noCollision(q, box.move(0, -(drop + 0.25), 0))) drop += 0.25;
        if (drop > 0) q.setPos(q.getX(), q.getY() - drop, q.getZ());
    }

    /** A parry throws her back off her lance and down. */
    static void thrownOff(ServerLevel level, Mob q, Vec3 dir) {
        Vec3 back = dir.scale(-1.5);
        if (level.noCollision(q, q.getBoundingBox().move(back))) q.setPos(q.position().add(back));
        ground(level, q);
    }
}
