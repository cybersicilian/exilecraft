package com.cybersicilian.exile_legends.roads;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Travellers cross open water by boat (#1968). A town link whose route crosses the sea is a sea lane that nobody paves
 * (Commons' {@code Transport.Link.sea}, #1950), and a walker who reaches water with more water ahead would otherwise
 * swim it. Instead it puts a boat in, rows it along the road, and steps out where the road reaches land again; the boat
 * goes with it. A ferry lives only as long as its walker: one saved with a chunk never joins the world again
 * ({@link RoadsManager#onJoin}), as walkers don't.
 */
final class Ferry {
    /** Marks a traveller's boat. */
    static final String TAG = "exile_legends.ferry";
    /** Blocks ahead along the road that must be water for a walker in water to put a boat in. */
    static final double BOARD_AHEAD = 8;
    /** Blocks ahead along the road that, once land, bring the boat in. */
    static final double LAND_AHEAD = 3;
    /** Blocks the boat makes a tick under oars, about a walker's pace and a half. */
    static final double SPEED = 0.25;

    /** What tops a column: water, land, or unknown while its chunk is not loaded (nothing is decided there). */
    enum Surface { WATER, LAND, UNLOADED }

    private Ferry() {
    }

    /** Is this entity a traveller's boat? */
    static boolean is(Entity e) {
        return e instanceof Boat && e.getTags().contains(TAG);
    }

    /** The traveller's boat, if it is in one. */
    static Boat boat(TravelerEntity w) {
        return w.getVehicle() instanceof Boat b && is(b) ? b : null;
    }

    /**
     * Every few ticks: a walker in water (or on it, just set down there) with water ahead along the road puts a boat in;
     * one afloat with land just ahead steps ashore there and the boat is gone. Columns not loaded are left alone.
     */
    static void tend(ServerLevel level, TravelerEntity w) {
        Boat boat = boat(w);
        if (boat == null) {
            if (w.isPassenger() || !w.isInWater() && surface(level, w.getX(), w.getZ()) != Surface.WATER) return;
            double[] ahead = w.ahead(BOARD_AHEAD);
            if (surface(level, ahead[0], ahead[1]) == Surface.WATER) board(level, w);
            return;
        }
        double[] ahead = w.ahead(LAND_AHEAD);
        if (surface(level, ahead[0], ahead[1]) == Surface.LAND || w.arrived()) land(level, w, boat, ahead);
    }

    /** Each tick afloat: turn the boat toward the road ahead and row. */
    static void steer(TravelerEntity w, Boat boat) {
        double[] to = w.ahead(BOARD_AHEAD);
        double dx = to[0] - boat.getX(), dz = to[1] - boat.getZ(), d = Math.hypot(dx, dz);
        if (d < 0.5) return;
        boat.setYRot((float) Math.toDegrees(Math.atan2(dz, dx)) - 90F);
        Vec3 v = boat.getDeltaMovement();
        boat.setDeltaMovement(dx / d * SPEED, v.y, dz / d * SPEED);
    }

    private static void board(ServerLevel level, TravelerEntity w) {
        Boat boat = EntityType.BOAT.create(level);
        if (boat == null) return;
        boat.setVariant(Boat.Type.SPRUCE);
        boat.moveTo(w.getX(), w.getY(), w.getZ(), w.getYRot(), 0F);
        if (!level.addFreshEntity(boat)) return;
        boat.addTag(TAG); // after it joins: a tagged boat joining from a chunk save is refused
        if (!w.startRiding(boat, true)) boat.discard();
    }

    private static void land(ServerLevel level, TravelerEntity w, Boat boat, double[] at) {
        w.stopRiding();
        boat.discard();
        int x = (int) Math.floor(at[0]), z = (int) Math.floor(at[1]);
        if (level.hasChunkAt(new BlockPos(x, 0, z))) {
            w.teleportTo(at[0], level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), at[1]);
        }
    }

    /** What tops the column at (x, z). */
    static Surface surface(ServerLevel level, double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (!level.hasChunkAt(new BlockPos(bx, 0, bz))) return Surface.UNLOADED;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz) - 1;
        return level.getFluidState(new BlockPos(bx, y, bz)).is(FluidTags.WATER) ? Surface.WATER : Surface.LAND;
    }
}
