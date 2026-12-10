package com.cybersicilian.exile_frontier.boss.thrummother;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Waxen Hollow's shape (#53, docs/bosses/04-thrummother.md § Summon and arena): a comb-lined cave round the Royal
 * Chamber, which is its deepest room. Everything is placed round the Hollow's middle {@code m} (its chunk's middle, at
 * the chamber's centre height) and stays inside the 3 x 3 chunks a feature may write (23 blocks out at most):
 * <ul>
 *   <li>the chamber, {@link #SINK} blocks under the lowest ground the Hollow stands on, built by {@link RoyalChamber};</li>
 *   <li>the galleries, {@link #GALLERY} blocks over the chamber's centre (over its dome): five flat-floored rooms
 *   ({@link #ROOMS}), a hub over the dome and four round it, joined to the hub by 3-wide passages;</li>
 *   <li>the stair: from the chamber's tunnel mouth west along z 21, a block up for every block across, to the west
 *   room's level, then on to the west room;</li>
 *   <li>the mouth: from the south room up to the ground at {@link #MOUTH_X}, {@link #MOUTH_Z}.</li>
 * </ul>
 * Carving clears a tube and lines it one block thick with the wall block, replacing ground and fluids (so no aquifer
 * floods it) but never air, leaves or logs. The chamber is built after the carving, so its shell wins where they meet.
 */
public final class WaxenHollow {
    /** The chamber's centre stands this far under the lowest ground the Hollow is sampled on. */
    public static final int SINK = 30;
    /** The galleries' standing level, over the chamber's centre: the dome's shell tops out at 16. */
    public static final int GALLERY = 19;
    /** Rooms are oblate: this half height, their floors cut flat at the gallery level. */
    static final int ROOM_RY = 3;
    /** Where the mouth comes up, from the Hollow's middle. */
    public static final int MOUTH_X = 12, MOUTH_Z = 20;
    /** The stair runs along this row, south of the chamber's shell and inside the writable chunks. */
    static final int STAIR_Z = 21, STAIR_TO = -20;
    private static final double TUBE = 1.5, LINING = 2.5;

    /** A gallery room: its centre's offset from the Hollow's middle and its radius. */
    public record Room(int dx, int dz, int r) {
        BlockPos centre(BlockPos m) {
            return m.offset(dx, GALLERY, dz);
        }
    }

    /** The hub over the dome, then north, west, east and south (the mouth's room). */
    public static final List<Room> ROOMS = List.of(new Room(0, 0, 6), new Room(0, -13, 5), new Room(-14, 3, 5),
            new Room(14, 3, 5), new Room(0, 13, 5));

    private WaxenHollow() {
    }

    /** The column offsets the Hollow's ground is sampled on: its middle, its rooms and its mouth. */
    public static List<int[]> samples() {
        List<int[]> out = new java.util.ArrayList<>();
        for (Room r : ROOMS) out.add(new int[] {r.dx(), r.dz()});
        out.add(new int[] {MOUTH_X, MOUTH_Z});
        return out;
    }

    /**
     * Carves the galleries, the stair and the mouth round the chamber centre {@code c}; {@code mouthTop} is the first
     * free block over the ground at the mouth. Then lays the chamber.
     */
    public static void build(LevelAccessor level, BlockPos c, int mouthTop, BlockState wall) {
        for (Room r : ROOMS) room(level, r.centre(c), r.r(), wall);
        Vec3 hub = tubeAt(ROOMS.get(0).centre(c));
        for (Room r : ROOMS.subList(1, ROOMS.size())) tube(level, hub, tubeAt(r.centre(c)), wall);
        Vec3 stairFoot = Vec3.atCenterOf(c.offset(-1, 1, STAIR_Z));
        Vec3 stairHead = Vec3.atCenterOf(c.offset(STAIR_TO, GALLERY + 1, STAIR_Z));
        tube(level, stairFoot, stairHead, wall);
        tube(level, stairHead, tubeAt(ROOMS.get(2).centre(c)), wall);
        Vec3 mouth = Vec3.atCenterOf(new BlockPos(c.getX() + MOUTH_X, mouthTop + 1, c.getZ() + MOUTH_Z));
        tube(level, tubeAt(ROOMS.get(4).centre(c)), mouth, wall);
        RoyalChamber.build(level, c);
    }

    /** A tube's line runs a block over the floor it is cut for, so it clears three blocks high. */
    private static Vec3 tubeAt(BlockPos floor) {
        return Vec3.atCenterOf(floor.above());
    }

    /** Whether {@code p} is a cell of a room round {@code centre} (its standing level), floor cut flat. */
    public static boolean inRoom(BlockPos centre, int r, BlockPos p) {
        if (p.getY() < centre.getY()) return false;
        return shape(centre, r, ROOM_RY, p, 0.0) < 1.0;
    }

    private static double shape(BlockPos centre, int r, int ry, BlockPos p, double grow) {
        double dx = (p.getX() - centre.getX()) / (r + grow), dz = (p.getZ() - centre.getZ()) / (r + grow);
        double dy = (p.getY() - (centre.getY() + ry - 1)) / (ry + grow);
        return dx * dx + dy * dy + dz * dz;
    }

    private static void room(LevelAccessor level, BlockPos centre, int r, BlockState wall) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -r - 1; dx <= r + 1; dx++) {
            for (int dz = -r - 1; dz <= r + 1; dz++) {
                for (int dy = -1; dy <= 2 * ROOM_RY; dy++) {
                    p.setWithOffset(centre, dx, dy, dz);
                    if (inRoom(centre, r, p)) clear(level, p);
                    else if (p.getY() >= centre.getY() - 1 && shape(centre, r, ROOM_RY, p, 1.0) < 1.0) line(level, p, wall);
                }
            }
        }
    }

    /** Clears every cell within {@link #TUBE} of the segment from {@code a} to {@code b} and lines the rest to {@link #LINING}. */
    private static void tube(LevelAccessor level, Vec3 a, Vec3 b, BlockState wall) {
        int x0 = (int) Math.floor(Math.min(a.x, b.x) - LINING), x1 = (int) Math.ceil(Math.max(a.x, b.x) + LINING);
        int y0 = (int) Math.floor(Math.min(a.y, b.y) - LINING), y1 = (int) Math.ceil(Math.max(a.y, b.y) + LINING);
        int z0 = (int) Math.floor(Math.min(a.z, b.z) - LINING), z1 = (int) Math.ceil(Math.max(a.z, b.z) + LINING);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    double d = distance(a, b, new Vec3(x + 0.5, y + 0.5, z + 0.5));
                    if (d >= LINING) continue;
                    p.set(x, y, z);
                    if (d < TUBE) clear(level, p);
                    else line(level, p, wall);
                }
            }
        }
    }

    private static double distance(Vec3 a, Vec3 b, Vec3 q) {
        Vec3 ab = b.subtract(a);
        double len = ab.lengthSqr();
        double t = len == 0.0 ? 0.0 : Math.max(0.0, Math.min(1.0, q.subtract(a).dot(ab) / len));
        return q.distanceTo(a.add(ab.scale(t)));
    }

    private static void clear(LevelAccessor level, BlockPos p) {
        if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Lines a cell with the wall: ground and fluid become wall; air, cleared cells, leaves and logs stay. */
    private static void line(LevelAccessor level, BlockPos p, BlockState wall) {
        BlockState s = level.getBlockState(p);
        if (s.isAir() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s == wall) return;
        level.setBlock(p, wall, Block.UPDATE_CLIENTS);
    }
}
