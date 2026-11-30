package com.cybersicilian.exile_core.compat.portals;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /exile hop}: throws the executing entity up and onto the nearest ground it can stand on. A floor portal
 * turned over ({@link SeeThroughPortals.Turn#FLIP}) brings you up out of a hole on the far side, still rising; this
 * is the push that lands you on the rim instead of letting you sink back through. Portals run it as each arrival
 * ({@link SeeThroughPortals.Link#onArrive}). Works on players too: the motion is sent to the client.
 */
public final class PortalHop {
    /** How far from the arrival point the rim may be, in blocks. */
    static final int REACH = 6;
    private static final double GRAVITY = 0.08;
    private static final double AIR_DRAG_Y = 0.98;
    /** Ground mobs' and players' horizontal air drag per tick. */
    private static final double AIR_DRAG_XZ = 0.91;

    private PortalHop() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("hop").requires(s -> s.hasPermission(2)).executes(ctx -> {
            Entity entity = ctx.getSource().getEntity();
            return entity == null ? 0 : hop(entity) ? 1 : 0;
        });
    }

    /** Pushes {@code entity} onto the nearest rim; false when there is none in reach (it is still pushed up). */
    public static boolean hop(Entity entity) {
        Level level = entity.level();
        BlockPos rim = nearestRim(level, entity.position());
        double rise = (rim == null ? entity.getY() + 2 : rim.getY() + 1.0) - entity.getY() + 0.4;
        double vy = launchSpeedFor(Math.max(rise, 0.5));
        Vec3 push = new Vec3(0, vy, 0);
        if (rim != null) {
            Vec3 flat = new Vec3(rim.getX() + 0.5 - entity.getX(), 0, rim.getZ() + 0.5 - entity.getZ());
            double ticks = 2 * vy / GRAVITY;
            double reachPerSpeed = (1 - Math.pow(AIR_DRAG_XZ, ticks)) / (1 - AIR_DRAG_XZ);
            double speed = Math.min(0.6, (flat.length() + 0.3) / reachPerSpeed);
            push = push.add(flat.lengthSqr() < 1.0E-6 ? Vec3.ZERO : flat.normalize().scale(speed));
        }
        entity.setDeltaMovement(push);
        entity.hurtMarked = true;
        entity.resetFallDistance();
        return rim != null;
    }

    /** The vertical launch speed that peaks {@code rise} blocks up, under vanilla gravity and drag. */
    static double launchSpeedFor(double rise) {
        double v = 0.42;
        while (v < 1.5 && apex(v) < rise) v += 0.02;
        return v;
    }

    static double apex(double v) {
        double height = 0;
        while (v > 0) {
            height += v;
            v = (v - GRAVITY) * AIR_DRAG_Y;
        }
        return height;
    }

    /** The closest block, at or up to three above the feet, with a full top face and two clear blocks over it. */
    @Nullable
    static BlockPos nearestRim(Level level, Vec3 at) {
        BlockPos feet = BlockPos.containing(at);
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                for (int dy = 0; dy <= 3; dy++) {
                    BlockPos p = feet.offset(dx, dy, dz);
                    if (!standable(level, p)) continue;
                    double d = Vec3.atBottomCenterOf(p).subtract(at).horizontalDistanceSqr();
                    if (d < bestDist) {
                        bestDist = d;
                        best = p;
                    }
                    break;
                }
            }
        }
        return best;
    }

    private static boolean standable(Level level, BlockPos p) {
        BlockState ground = level.getBlockState(p);
        if (!Block.isFaceFull(ground.getCollisionShape(level, p), Direction.UP)) return false;
        for (int up = 1; up <= 2; up++) {
            BlockPos q = p.above(up);
            BlockState s = level.getBlockState(q);
            if (!s.getCollisionShape(level, q).isEmpty() || !s.getFluidState().isEmpty()) return false;
        }
        return true;
    }
}
