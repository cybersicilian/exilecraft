package com.cybersicilian.exile_frontier.boss;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An aimed jet of flame from a boss's limb, as a flamethrower plays: it burns for a set time down a lane along its
 * facing, turns after its target at most {@code turnRate} degrees a tick (so a player who circles faster than that
 * outruns it), and stops at the first block in its way, so a block between you and it is cover. The Foundry Keeper's
 * Mould Torch is one (docs/bosses/06 § Attacks); any boss with a nozzle can hold one, drawn in its own particles
 * ({@link Look}). Server side: the boss lights it after its wind-up, ticks it, turns itself to {@link #yaw()} and hurts
 * whoever {@link #covers} says.
 */
public final class FlameJet {
    /** The boss's own particles a jet is drawn in: its flame, the smoke where it stops, and the spatter it throws. */
    public record Look(ParticleOptions flame, ParticleOptions smoke, ParticleOptions spatter) {
    }

    /** How far either side of its line, above its floor and below it, a body counts as in the jet. */
    private static final double ABOVE = 2.5;
    private static final double BELOW = 1.0;
    /** The height above its floor at which a block in the way stops it: a half-block ridge does. */
    private static final double STOP_HEIGHT = 0.45;
    /** Blocks between the jet's drawn points. */
    private static final double SPACING = 0.6;

    private final double length;
    private final double halfWidth;
    private final float turnRate;
    private final Look look;
    private float yaw;
    private int left;

    /**
     * @param length its longest reach, in blocks
     * @param halfWidth how far either side of its line it burns, in blocks
     * @param turnRate the most it turns after its target in a tick, in degrees
     * @param look the particles it is drawn in
     */
    public FlameJet(double length, double halfWidth, float turnRate, Look look) {
        this.length = length;
        this.halfWidth = halfWidth;
        this.turnRate = turnRate;
        this.look = look;
    }

    /** Lights it facing {@code yaw} (Minecraft's yRot, degrees) for {@code ticks}. */
    public void light(float yaw, int ticks) {
        this.yaw = yaw;
        this.left = ticks;
    }

    /** Puts it out at once. */
    public void douse() {
        left = 0;
    }

    public boolean burning() {
        return left > 0;
    }

    public float yaw() {
        return yaw;
    }

    /** Counts one tick of its burn down. */
    public void tick() {
        if (left > 0) left--;
    }

    /** Turns it after {@code target} from {@code from}, by no more than its turn rate. */
    public void turnToward(Vec3 from, @Nullable Vec3 target) {
        if (target == null) return;
        double dx = target.x - from.x;
        double dz = target.z - from.z;
        if (dx * dx + dz * dz < 1.0E-4) return;
        float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        yaw = Mth.approachDegrees(yaw, want, turnRate);
    }

    /** Its flat unit direction. */
    public Vec3 along() {
        return Vec3.directionFromRotation(0.0F, yaw);
    }

    /** How far it reaches from {@code floor} (the ground under its nozzle) before the first block in its way. */
    public double reach(Entity owner, Vec3 floor) {
        Vec3 start = floor.add(0.0, STOP_HEIGHT, 0.0);
        Vec3 end = start.add(along().scale(length));
        BlockHitResult hit = owner.level().clip(
                new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        return hit.getType() == HitResult.Type.MISS ? length : hit.getLocation().distanceTo(start);
    }

    /** Whether a body standing at {@code at} is in the jet running {@code reach} blocks from {@code floor}. */
    public boolean covers(Vec3 floor, double reach, Vec3 at) {
        double rise = at.y - floor.y;
        if (rise > ABOVE || rise < -BELOW) return false;
        Vec3 along = along();
        double dx = at.x - floor.x;
        double dz = at.z - floor.z;
        double t = dx * along.x + dz * along.z;
        if (t < 0.0 || t > reach) return false;
        return Mth.square(dx - along.x * t) + Mth.square(dz - along.z * t) <= halfWidth * halfWidth;
    }

    /**
     * Draws a tick of it: flame from {@code nozzle} sloping down to just above {@code floor}'s height at its full
     * length, widening as it goes, cut at {@code reach}, with smoke and spatter where it stops.
     */
    public void draw(ServerLevel level, Vec3 nozzle, Vec3 floor, double reach) {
        Vec3 along = along();
        double drop = Math.max(0.0, nozzle.y - floor.y - 0.6);
        for (double d = 0.3; d <= reach; d += SPACING) {
            double spread = 0.05 + d * 0.05;
            double y = nozzle.y - drop * d / length;
            level.sendParticles(look.flame(), nozzle.x + along.x * d, y, nozzle.z + along.z * d,
                    2, spread, spread * 0.6, spread, 0.01);
        }
        // A few fast tongues near the nozzle, thrown down the jet, so it reads as a stream and not a row.
        for (int i = 0; i < 3; i++) {
            level.sendParticles(look.flame(), nozzle.x, nozzle.y, nozzle.z, 0,
                    along.x, -drop / length, along.z, 0.45 + 0.1 * i);
        }
        if (level.getGameTime() % 4 == 0) {
            double y = nozzle.y - drop * reach / length;
            level.sendParticles(look.smoke(), nozzle.x + along.x * reach, y, nozzle.z + along.z * reach,
                    2, 0.3, 0.2, 0.3, 0.01);
            level.sendParticles(look.spatter(), nozzle.x + along.x * reach, y, nozzle.z + along.z * reach,
                    2, 0.3, 0.1, 0.3, 0.12);
        }
    }
}
