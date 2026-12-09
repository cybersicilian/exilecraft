package com.cybersicilian.exile_core.compat.portals;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * See-through portals between dimensions, for a portal mod to provide. Every way into another dimension in the pack
 * asks here: the Descent (Exile Frontier), the Twilight Forest pool ({@code compat/twilight}) and the factory buildings'
 * doors. Callers ask {@link #get()} and keep their plain teleport when it is empty, so no portal mod is ever required.
 * The implementation is Exile Portals ({@code mods/exile-portals}, #1572), which {@link #register}s itself when it
 * loads; Immersive Portals left the pack on 2026-11-30 for its render and tick cost (#1228). Without it, {@link #get()}
 * is empty and every caller keeps its plain teleport.
 */
public interface SeeThroughPortals {
    /** How the far side is turned relative to this one. */
    enum Turn {
        /** Unturned: cross a floor going down and come out going down (the Descent's fall). */
        NONE,
        /**
         * A half turn about the east-west axis: cross a floor going down and come up out of the far floor going up.
         * Looking down into this side shows the sky above the far side. A cell {@code (dx, dz)} from this side's
         * centre lands at {@code (dx, -dz)} from the far centre.
         */
        FLIP,
        /**
         * Quarter turns about the vertical axis, counter-clockwise seen from above (+x goes to -z): a doorway in a
         * wall facing one way that opens onto a wall facing another (a factory building's door, which may face any
         * way, onto its room, which always faces south). See {@link #yaw}.
         */
        YAW_90, YAW_180, YAW_270;

        /** The yaw turn of {@code quarterTurns} counter-clockwise quarter turns (0 is {@link #NONE}). */
        public static Turn yaw(int quarterTurns) {
            return switch (Math.floorMod(quarterTurns, 4)) {
                case 1 -> YAW_90;
                case 2 -> YAW_180;
                case 3 -> YAW_270;
                default -> NONE;
            };
        }

        /** Degrees about +y for a yaw turn; 0 for {@link #NONE} and {@link #FLIP}. */
        public int yawDegrees() {
            return switch (this) {
                case YAW_90 -> 90;
                case YAW_180 -> 180;
                case YAW_270 -> 270;
                default -> 0;
            };
        }
    }

    /**
     * The portal's face. {@code axisW x axisH} is its front, the side you enter from. {@code cells}, when set, cuts a
     * floor face to the union of those block columns (an irregular pool); {@code width} and {@code height} are then
     * its bounding box.
     */
    record Face(Vec3 center, Vec3 axisW, Vec3 axisH, double width, double height, @Nullable Set<BlockPos> cells) {
        /** A rectangular hole in the floor at {@code center}, entered from above. */
        public static Face floor(Vec3 center, double width, double depth) {
            // W x H = (1,0,0) x (0,0,-1) = (0,1,0): the front faces up.
            return new Face(center, new Vec3(1, 0, 0), new Vec3(0, 0, -1), width, depth, null);
        }

        /** A doorway in a vertical plane at {@code center} (its middle), entered from the {@code facing} side. */
        public static Face wall(Vec3 center, Direction facing, double width, double height) {
            Vec3 f = new Vec3(facing.getStepX(), 0, facing.getStepZ());
            // W = up x facing, H = up, so W x H = facing: the front faces the way you enter from.
            return new Face(center, new Vec3(0, 1, 0).cross(f), new Vec3(0, 1, 0), width, height, null);
        }

        /** A floor face over these block columns, its plane at height {@code y}. */
        public static Face floorCells(Set<BlockPos> cells, double y) {
            Footprint box = Footprint.of(cells);
            return new Face(new Vec3(box.centerX(), y, box.centerZ()), new Vec3(1, 0, 0), new Vec3(0, 0, -1),
                    box.width(), box.depth(), Set.copyOf(cells));
        }
    }

    /**
     * A portal from {@code face} in {@code from} to {@code destination} in {@code to}.
     *
     * @param bothWays     also open the matching portal back from the far side
     * @param interactable whether blocks on the far side can be used or broken through the portal
     * @param tag          names the portal for {@link PortalGates} and for finding it again (namespaced id)
     * @param onArrive     commands run as each entity that comes through (either way), e.g. {@code exile hop}
     * @param backTeleports with {@code bothWays}, whether the way back carries entities; false makes it a window that
     *                     only shows this side (the Descent's look up the shaft, #294)
     */
    record Link(ServerLevel from, Face face, ResourceKey<Level> to, Vec3 destination, Turn turn, boolean bothWays,
                boolean interactable, String tag, List<String> onArrive, boolean backTeleports) {
        public Link {
            onArrive = List.copyOf(onArrive);
        }

        /** A link whose way back, if any, carries entities too. */
        public Link(ServerLevel from, Face face, ResourceKey<Level> to, Vec3 destination, Turn turn, boolean bothWays,
                    boolean interactable, String tag, List<String> onArrive) {
            this(from, face, to, destination, turn, bothWays, interactable, tag, onArrive, true);
        }
    }

    /** The block box of a set of columns; centres are on block edges or block centres. */
    record Footprint(int minX, int maxX, int minZ, int maxZ) {
        public static Footprint of(Set<BlockPos> cells) {
            if (cells.isEmpty()) throw new IllegalArgumentException("a portal face needs at least one cell");
            int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
            for (BlockPos c : cells) {
                minX = Math.min(minX, c.getX());
                maxX = Math.max(maxX, c.getX());
                minZ = Math.min(minZ, c.getZ());
                maxZ = Math.max(maxZ, c.getZ());
            }
            return new Footprint(minX, maxX, minZ, maxZ);
        }

        public double centerX() { return (minX + maxX + 1) / 2.0; }
        public double centerZ() { return (minZ + maxZ + 1) / 2.0; }
        public int width() { return maxX - minX + 1; }
        public int depth() { return maxZ - minZ + 1; }
    }

    /** Opens the portal (and its way back, if asked) and returns their ids, forward first. */
    List<UUID> open(Link link);

    /** Removes a portal this opened, and its way back. False when no such portal is loaded. */
    boolean close(ServerLevel level, UUID id);

    /** The installed portal mod's bridge, or empty when none is installed. */
    static Optional<SeeThroughPortals> get() {
        return Optional.ofNullable(Holder.INSTANCE.get());
    }

    /** Called once by the portal mod when it loads. */
    static void register(SeeThroughPortals portals) {
        Holder.INSTANCE.set(portals);
    }

    /** Holds the registered bridge (an interface cannot have a mutable field of its own). */
    final class Holder {
        private static final java.util.concurrent.atomic.AtomicReference<SeeThroughPortals> INSTANCE =
                new java.util.concurrent.atomic.AtomicReference<>();

        private Holder() {
        }
    }
}
